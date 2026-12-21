package org.objectspace.indexer.actions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Extracts technical audio/video container, stream, and codec metadata using FFprobe.
 * <p>
 * Invokes {@code ffprobe} in JSON output mode, extracting dimensions (width, height),
 * duration, bitrates, audio channels, and format tags. Supports streaming directly to
 * stdin via Virtual Threads as well as local file inspection.
 * </p>
 */
public class FfprobeAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(FfprobeAction.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Pattern MIME_PATTERN = Pattern.compile("^((audio|video)/.*)|(application/mp4)|(application/mpeg)$", Pattern.CASE_INSENSITIVE);

    private final String name;
    private final String ffprobePath;
    private final Duration timeout;
    private final boolean wsl;
    private final int weight;

    /**
     * Constructs an FfprobeAction with default priority weight (50).
     *
     * @param name        action identifier name (e.g. "ffprobe")
     * @param ffprobePath path or executable name for ffprobe
     * @param timeout     maximum process execution timeout
     * @param wsl         true to execute ffprobe inside Windows Subsystem for Linux (WSL)
     */
    public FfprobeAction(String name, String ffprobePath, Duration timeout, boolean wsl) {
        this(name, ffprobePath, timeout, wsl, 50);
    }

    /**
     * Constructs an FfprobeAction with custom priority weight.
     *
     * @param name        action identifier name
     * @param ffprobePath path or executable name for ffprobe
     * @param timeout     maximum process execution timeout
     * @param wsl         true to execute ffprobe inside WSL
     * @param weight      execution priority weight
     */
    public FfprobeAction(String name, String ffprobePath, Duration timeout, boolean wsl, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "ffprobe";
        this.ffprobePath = (ffprobePath != null && !ffprobePath.isBlank()) ? ffprobePath : "ffprobe";
        this.timeout = timeout != null ? timeout : Duration.ofSeconds(15);
        this.wsl = wsl;
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        if (!canHandle(contentType, filename)) {
            return ResultV2.empty();
        }

        List<String> command = new ArrayList<>();
        if (wsl) {
            command.addAll(List.of("wsl", ffprobePath));
        } else {
            command.add(ffprobePath);
        }
        command.addAll(List.of("-i", "-", "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", "-show_error"));

        ProcessBuilder pb = new ProcessBuilder(command);
        Process process = pb.start();

        // Feed input in a virtual thread
        Thread.startVirtualThread(() -> {
            try (OutputStream out = process.getOutputStream()) {
                input.transferTo(out);
            } catch (Exception ignored) {
            }
        });

        boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            ResultV2 errRes = ResultV2.empty();
            errRes.addError(getName(), "ffprobe timed out after " + timeout);
            return errRes;
        }

        byte[] outputBytes = process.getInputStream().readAllBytes();
        if (outputBytes.length == 0) {
            return ResultV2.empty();
        }

        return parseFfprobeJson(outputBytes);
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        List<String> command = new ArrayList<>();
        if (wsl) {
            command.addAll(List.of("wsl", ffprobePath));
        } else {
            command.add(ffprobePath);
        }
        command.addAll(List.of("-i", path.toAbsolutePath().toString(), "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", "-show_error"));

        ProcessBuilder pb = new ProcessBuilder(command);
        Process process = pb.start();

        boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            ResultV2 errRes = ResultV2.empty();
            errRes.addError(getName(), "ffprobe timed out after " + timeout);
            return errRes;
        }

        byte[] outputBytes = process.getInputStream().readAllBytes();
        if (outputBytes.length == 0) {
            return ResultV2.empty();
        }

        return parseFfprobeJson(outputBytes);
    }

    private ResultV2 parseFfprobeJson(byte[] jsonBytes) {
        ResultV2 result = ResultV2.empty();
        try {
            JsonNode root = OBJECT_MAPPER.readTree(jsonBytes);
            if (root.has("streams")) {
                for (JsonNode stream : root.get("streams")) {
                    String codecType = stream.path("codec_type").asText();
                    if ("video".equalsIgnoreCase(codecType)) {
                        long width = stream.path("width").asLong(0);
                        long height = stream.path("height").asLong(0);
                        if (width > result.getWidth()) result.setWidth(width);
                        if (height > result.getHeight()) result.setHeight(height);
                    }
                    if (result.getDuration() == 0 && stream.has("duration")) {
                        try {
                            result.setDuration((long) stream.get("duration").asDouble(0));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            if (root.has("format")) {
                JsonNode format = root.get("format");
                if (result.getDuration() == 0 && format.has("duration")) {
                    try {
                        result.setDuration((long) format.get("duration").asDouble(0));
                    } catch (Exception ignored) {
                    }
                }
                String formatName = format.path("format_name").asText();
                if (formatName != null && !formatName.isBlank()) {
                    if (formatName.contains("mp4") || formatName.contains("mov")) {
                        result.setMimetype("video/mp4");
                        result.addMimetype("video/mp4");
                    } else if (formatName.contains("mp3")) {
                        result.setMimetype("audio/mpeg");
                        result.addMimetype("audio/mpeg");
                    }
                }
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> metaMap = OBJECT_MAPPER.convertValue(root, Map.class);
            result.setMetadata(getName(), metaMap);
        } catch (Exception e) {
            log.debug("Failed parsing ffprobe output: {}", e.getMessage());
            result.addError(getName(), "Failed parsing ffprobe output: " + e.getMessage());
        }
        return result;
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (contentType != null && MIME_PATTERN.matcher(contentType).find()) {
            return true;
        }
        if (filename != null) {
            String lower = filename.toLowerCase(Locale.ROOT);
            return lower.endsWith(".mp4") || lower.endsWith(".mp3") || lower.endsWith(".mov")
                    || lower.endsWith(".wav") || lower.endsWith(".mkv") || lower.endsWith(".avi")
                    || lower.endsWith(".flac") || lower.endsWith(".ogg") || lower.endsWith(".webm");
        }
        return false;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ActionCapability> getCaps() {
        return Collections.unmodifiableSet(EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE, ActionCapability.ACTHEAD));
    }

    @Override
    public int getWeight() {
        return weight;
    }
}
