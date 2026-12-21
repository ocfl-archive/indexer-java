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
 * Coordinates registered identification and metadata extraction {@link Action} components,
 * manages streaming fan-out across multiple actions using Java Virtual Threads, and unifies results.
 * <p>
 * The dispatcher acts as the central execution engine of the indexer. It supports two primary execution modes:
 * <ul>
 *   <li><b>Streaming Mode ({@link #stream}):</b> Distributes a single {@link InputStream} concurrently to multiple
 *       subscriber actions using {@link StreamMultiplexer} and an unbonded Virtual Thread executor.</li>
 *   <li><b>File Mode ({@link #doV2}):</b> Dispatches a local file path (or per-action input streams) concurrently
 *       across registered actions.</li>
 * </ul>
 * </p>
 * <p>
 * After executing all actions, {@code ActionDispatcher} resolves competing MIME types using prioritized
 * {@link MimeWeight} rules, selects authoritative PRONOM PUIDs, extracts type/subtype pairs, and handles error tracking.
 * </p>
 */
public class ActionDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ActionDispatcher.class);

    private final List<MimeWeight> mimeRelevance = new ArrayList<>();
    private final Map<String, Action> actions = new ConcurrentHashMap<>();

    /**
     * Constructs an ActionDispatcher with a collection of MIME relevance scoring rules.
     *
     * @param mimeRelevanceRules collection of prioritized {@link MimeWeight} rules (may be null)
     */
    public ActionDispatcher(Collection<MimeWeight> mimeRelevanceRules) {
        if (mimeRelevanceRules != null) {
            this.mimeRelevance.addAll(mimeRelevanceRules);
        }
        sortMimeRelevance();
    }

    /**
     * Constructs an ActionDispatcher with a map of MIME relevance scoring rules.
     *
     * @param mimeRelevanceMap map of integer index to {@link MimeWeight} rules (may be null)
     */
    public ActionDispatcher(Map<Integer, MimeWeight> mimeRelevanceMap) {
        if (mimeRelevanceMap != null) {
            this.mimeRelevance.addAll(mimeRelevanceMap.values());
        }
        sortMimeRelevance();
    }

    /**
     * Sorts MIME relevance rules in descending order of weight, with pattern length as tie-breaker.
     */
    private void sortMimeRelevance() {
        this.mimeRelevance.sort((a, b) -> {
            if (a.weight() == b.weight()) {
                return Integer.compare(b.pattern().pattern().length(), a.pattern().pattern().length());
            }
            return Integer.compare(b.weight(), a.weight());
        });
    }

    /**
     * Registers an {@link Action} into the dispatcher registry.
     *
     * @param action the action to register; ignored if null
     */
    public void registerAction(Action action) {
        if (action != null) {
            actions.put(action.getName(), action);
        }
    }

    /**
     * Retrieves a registered action by name.
     *
     * @param name action identifier name
     * @return the {@link Action} instance, or {@code null} if not registered
     */
    public Action getAction(String name) {
        return actions.get(name);
    }

    /**
     * Returns an unmodifiable map of all registered actions keyed by name.
     *
     * @return unmodifiable map of registered actions
     */
    public Map<String, Action> getActions() {
        return Collections.unmodifiableMap(actions);
    }

    /**
     * Returns a list of all registered action names.
     *
     * @return list of action names
     */
    public List<String> getActionNames() {
        return new ArrayList<>(actions.keySet());
    }

    /**
     * Returns a list of registered action names that support the specified {@link ActionCapability}.
     *
     * @param cap capability requirement flag
     * @return list of matching action names
     */
    public List<String> getActionNamesByCaps(ActionCapability cap) {
        List<String> list = new ArrayList<>();
        for (Map.Entry<String, Action> entry : actions.entrySet()) {
            if (entry.getValue().getCaps() != null && entry.getValue().getCaps().contains(cap)) {
                list.add(entry.getKey());
            }
        }
        return list;
    }

    /**
     * Sorts a list of action names in ascending order of their priority weights.
     *
     * @param actionNames list of action names to sort in-place
     */
    public void sort(List<String> actionNames) {
        if (actionNames == null) return;
        actionNames.sort(Comparator.comparingInt(name -> {
            Action a = actions.get(name);
            return a != null ? a.getWeight() : Integer.MAX_VALUE;
        }));
    }

    /**
     * Executes actions on an {@link InputStream} data stream concurrently using Virtual Threads.
     * <p>
     * Creates subscriber pipes via {@link StreamMultiplexer}, spawns asynchronous tasks for each target
     * action, pumps the master stream chunks to all subscribers simultaneously, and merges the resulting
     * {@link ResultV2} metadata.
     * </p>
     *
     * @param sourceStream the master source data stream; must not be null
     * @param stateFiles   optional list of file names/paths (the first element is treated as primary filename)
     * @param actionNames  optional list of action names to execute (defaults to all streaming-capable actions)
     * @return a unified {@link ResultV2} containing aggregated metadata, identifications, checksums, and size
     * @throws Exception if an unrecoverable streaming or multiplexer error occurs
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
     * <p>
     * Concurrently launches Virtual Threads for each requested action. Actions supporting streaming
     * are supplied with fresh file {@link InputStream} instances, while file-based actions receive the direct {@link Path}.
     * Merged results are enriched with primary MIME type and PRONOM PUID determination.
     * </p>
     *
     * @param path        the local file system {@link Path} to analyze; must exist and be readable
     * @param stateFiles  optional list of file names/paths (the first element is treated as primary filename)
     * @param actionNames optional list of action names to execute (defaults to all registered actions)
     * @return a unified {@link ResultV2} containing aggregated metadata, identifications, checksums, and size
     * @throws FileNotFoundException if the specified file path does not exist
     * @throws Exception             if an unrecoverable file reading or dispatching error occurs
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

    /**
     * Resolves the primary MIME type and PRONOM PUID from candidate lists using configured MIME relevance rules.
     * Also splits compound MIME types into primary type and subtype fields.
     *
     * @param result      the {@link ResultV2} being populated
     * @param defaultMime fallback MIME type if no specific MIME was detected
     */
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
