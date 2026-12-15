package org.objectspace.indexer.core;

import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/**
 * ActionDispatcher coordinates registered identification and metadata extraction actions,
 * manages streaming fan-out across multiple actions using Virtual Threads, and aggregates results.
 */
public class ActionDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ActionDispatcher.class);

    private final List<MimeWeight> mimeRelevance = new ArrayList<>();
    private final Map<String, Action> actions = new ConcurrentHashMap<>();

    public ActionDispatcher(Collection<MimeWeight> mimeRelevanceRules) {
        if (mimeRelevanceRules != null) {
            this.mimeRelevance.addAll(mimeRelevanceRules);
        }
        sortMimeRelevance();
    }

    public ActionDispatcher(Map<Integer, MimeWeight> mimeRelevanceMap) {
        if (mimeRelevanceMap != null) {
            this.mimeRelevance.addAll(mimeRelevanceMap.values());
        }
        sortMimeRelevance();
    }

    private void sortMimeRelevance() {
        this.mimeRelevance.sort((a, b) -> {
            if (a.weight() == b.weight()) {
                return Integer.compare(b.pattern().pattern().length(), a.pattern().pattern().length());
            }
            return Integer.compare(b.weight(), a.weight());
        });
    }

    public void registerAction(Action action) {
        if (action != null) {
            actions.put(action.getName(), action);
        }
    }

    public Action getAction(String name) {
        return actions.get(name);
    }

    public Map<String, Action> getActions() {
        return Collections.unmodifiableMap(actions);
    }

    public List<String> getActionNames() {
        return new ArrayList<>(actions.keySet());
    }

    public List<String> getActionNamesByCaps(ActionCapability cap) {
        List<String> list = new ArrayList<>();
        for (Map.Entry<String, Action> entry : actions.entrySet()) {
            if (entry.getValue().getCaps() != null && entry.getValue().getCaps().contains(cap)) {
                list.add(entry.getKey());
            }
        }
        return list;
    }

    public void sort(List<String> actionNames) {
        if (actionNames == null) return;
        actionNames.sort(Comparator.comparingInt(name -> {
            Action a = actions.get(name);
            return a != null ? a.getWeight() : Integer.MAX_VALUE;
        }));
    }

    /**
     * Executes actions on an InputStream data stream concurrently using Virtual Threads.
     *
     * @param sourceStream source data stream
     * @param stateFiles   optional list of filenames (first is primary filename)
     * @param actionNames  list of action names to execute
     * @return unified ResultV2
     * @throws Exception on critical streaming failure
     */
    public ResultV2 stream(InputStream sourceStream, List<String> stateFiles, List<String> actionNames) throws Exception {
        String filename = (stateFiles != null && !stateFiles.isEmpty()) ? stateFiles.getFirst() : "";
        List<Action> targetActions = new ArrayList<>();

        if (actionNames == null || actionNames.isEmpty()) {
            actionNames = getActionNamesByCaps(ActionCapability.ACTSTREAM);
        }

        for (String name : actionNames) {
            Action action = actions.get(name);
            if (action == null) {
                throw new IllegalArgumentException("Action '" + name + "' not configured");
            }
            if (action.getCaps() != null && action.getCaps().contains(ActionCapability.ACTSTREAM)) {
                targetActions.add(action);
            }
        }

        if (targetActions.isEmpty()) {
            return ResultV2.empty();
        }

        // Detect initial mime type if possible using buffered stream
        BufferedInputStream bufferedSource = new BufferedInputStream(sourceStream, 64 * 1024);
        bufferedSource.mark(8192);
        byte[] probe = new byte[8192];
        int probeRead = bufferedSource.read(probe);
        bufferedSource.reset();

        String initialMime = "application/octet-stream";
        if (probeRead > 0) {
            try (InputStream probeIn = new ByteArrayInputStream(probe, 0, probeRead)) {
                initialMime = java.net.URLConnection.guessContentTypeFromStream(probeIn);
                if (initialMime == null) {
                    initialMime = "application/octet-stream";
                }
            } catch (Exception ignored) {
            }
        }

        final String finalContentType = initialMime;
        ResultV2 mergedResult = ResultV2.empty();

        try (StreamMultiplexer multiplexer = new StreamMultiplexer();
             ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            List<InputStream> subscribers = multiplexer.createSubscribers(targetActions.size());
            List<CompletableFuture<ResultV2>> futures = new ArrayList<>();

            for (int i = 0; i < targetActions.size(); i++) {
                Action action = targetActions.get(i);
                InputStream subscriberInput = subscribers.get(i);

                CompletableFuture<ResultV2> future = CompletableFuture.supplyAsync(() -> {
                    try {
                        return action.stream(subscriberInput, filename, finalContentType);
                    } catch (Exception e) {
                        log.debug("Action {} failed during stream: {}", action.getName(), e.getMessage());
                        ResultV2 errRes = ResultV2.empty();
                        errRes.addError(action.getName(), e.getMessage() != null ? e.getMessage() : e.toString());
                        return errRes;
                    } finally {
                        try {
                            subscriberInput.close();
                        } catch (IOException ignored) {
                        }
                    }
                }, executor);

                futures.add(future);
            }

            // Pump the master stream to all subscribers
            long writtenBytes = multiplexer.pump(bufferedSource);

            for (int i = 0; i < futures.size(); i++) {
                try {
                    ResultV2 res = futures.get(i).join();
                    if (res != null) {
                        mergedResult.merge(res);
                    }
                } catch (Exception e) {
                    Action action = targetActions.get(i);
                    mergedResult.addError(action.getName(), e.getMessage());
                }
            }

            mergedResult.setSize(writtenBytes);
        }

        resolveMimeAndPronom(mergedResult, finalContentType);
        return mergedResult;
    }

    /**
     * Executes actions on a local file on disk using Java NIO.2.
     *
     * @param path        local NIO.2 Path
     * @param stateFiles  optional list of filenames
     * @param actionNames list of action names to execute
     * @return unified ResultV2
     * @throws Exception on error
     */
    public ResultV2 doV2(Path path, List<String> stateFiles, List<String> actionNames) throws Exception {
        if (!Files.exists(path)) {
            throw new FileNotFoundException("File not found: " + path);
        }

        String filename = (stateFiles != null && !stateFiles.isEmpty()) ? stateFiles.getFirst() : path.getFileName().toString();
        long fileSize = Files.size(path);

        if (actionNames == null || actionNames.isEmpty()) {
            actionNames = new ArrayList<>(actions.keySet());
        }

        ResultV2 mergedResult = ResultV2.empty();
        mergedResult.setSize(fileSize);

        String initialMime = Files.probeContentType(path);
        if (initialMime == null) {
            initialMime = "application/octet-stream";
        }
        final String finalInitialMime = initialMime;

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<ResultV2>> futures = new ArrayList<>();

            for (String actionName : actionNames) {
                Action action = actions.get(actionName);
                if (action == null) {
                    throw new IllegalArgumentException("Action '" + actionName + "' not configured");
                }

                CompletableFuture<ResultV2> future = CompletableFuture.supplyAsync(() -> {
                    try {
                        if (action.getCaps() != null && action.getCaps().contains(ActionCapability.ACTSTREAM)) {
                            try (InputStream in = Files.newInputStream(path)) {
                                return action.stream(in, filename, finalInitialMime);
                            }
                        } else {
                            return action.doV2(path);
                        }
                    } catch (Exception e) {
                        log.debug("Action {} failed on path {}: {}", action.getName(), path, e.getMessage());
                        ResultV2 errRes = ResultV2.empty();
                        errRes.addError(action.getName(), e.getMessage() != null ? e.getMessage() : e.toString());
                        return errRes;
                    }
                }, executor);

                futures.add(future);
            }

            for (CompletableFuture<ResultV2> future : futures) {
                ResultV2 res = future.join();
                if (res != null) {
                    mergedResult.merge(res);
                }
            }
        }

        resolveMimeAndPronom(mergedResult, initialMime);
        return mergedResult;
    }

    private void resolveMimeAndPronom(ResultV2 result, String defaultMime) {
        if (result.getMimetypes().isEmpty() && defaultMime != null && !defaultMime.isBlank()) {
            result.addMimetype(defaultMime);
        }

        // Sort candidate mimetypes by MimeWeight priority
        List<String> mimetypes = new ArrayList<>(new LinkedHashSet<>(result.getMimetypes()));
        mimetypes.sort((a, b) -> {
            int weightA = getMimeWeight(a);
            int weightB = getMimeWeight(b);
            return Integer.compare(weightB, weightA); // descending
        });
        result.setMimetypes(mimetypes);

        if (!mimetypes.isEmpty()) {
            result.setMimetype(mimetypes.getFirst());
        }

        if (!result.getPronoms().isEmpty()) {
            result.setPronom(result.getPronoms().getFirst());
        }

        if (result.getType() == null || result.getType().isBlank()) {
            String mime = result.getMimetype();
            if (mime != null) {
                int colonIdx = mime.indexOf(':');
                if (colonIdx >= 0) {
                    result.setType(mime.substring(0, colonIdx));
                } else {
                    String[] parts = mime.split("/", 2);
                    if (parts.length >= 2) {
                        result.setType(parts[0]);
                        result.setSubtype(parts[1]);
                    } else if (parts.length == 1) {
                        result.setType(parts[0]);
                    }
                }
            }
        }
    }

    private int getMimeWeight(String mime) {
        for (MimeWeight mr : mimeRelevance) {
            if (mr.matches(mime)) {
                return mr.weight();
            }
        }
        return 50; // default weight
    }
}
