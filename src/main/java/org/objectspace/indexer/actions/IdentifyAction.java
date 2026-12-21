package org.objectspace.indexer.actions;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.FullMagickResult;
import org.objectspace.indexer.model.MagickImage;
import org.objectspace.indexer.model.MagickResult;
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
 * Extracts image geometry, color depth, format profiles, and multi-frame details using ImageMagick identify.
 * <p>
 * Invokes {@code magick identify -format "%[json:]"} to capture complete image metadata
 * including width, height, resolution, colorspace, compression, and EXIF/IPTC properties.
 * </p>
 */
public class IdentifyAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(IdentifyAction.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final Pattern IMAGE_MIME_PATTERN = Pattern.compile("^image/.*", Pattern.CASE_INSENSITIVE);

    private final String name;
    private final String identifyPath;
    private final String convertPath;
    private final boolean wsl;
    private final Duration timeout;
    private final int weight;

    /**
     * Constructs an IdentifyAction with default priority weight (50).
     *
     * @param name         action identifier name (e.g. "identify")
     * @param identifyPath path or command string for identify (e.g. "magick identify")
     * @param convertPath  optional path for convert tool
     * @param wsl          true to run inside Windows Subsystem for Linux (WSL)
     * @param timeout      process execution timeout duration
     */
    public IdentifyAction(String name, String identifyPath, String convertPath, boolean wsl, Duration timeout) {
        this(name, identifyPath, convertPath, wsl, timeout, 50);
    }

    /**
     * Constructs an IdentifyAction with custom priority weight.
     *
     * @param name         action identifier name
     * @param identifyPath path or command string for identify
     * @param convertPath  optional path for convert tool
     * @param wsl          true to run inside WSL
     * @param timeout      process execution timeout duration
     * @param weight       execution priority weight
     */
    public IdentifyAction(String name, String identifyPath, String convertPath, boolean wsl, Duration timeout, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "identify";
        this.identifyPath = (identifyPath != null && !identifyPath.isBlank()) ? identifyPath : "magick identify";
        this.convertPath = convertPath;
        this.wsl = wsl;
        this.timeout = timeout != null ? timeout : Duration.ofSeconds(15);
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        if (!canHandle(contentType, filename)) {
            return ResultV2.empty();
        }

        List<String> command = buildCommand("-");
        ProcessBuilder pb = new ProcessBuilder(command);
        Process process = pb.start();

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
            errRes.addError(getName(), "identify timed out after " + timeout);
            return errRes;
        }

        byte[] outputBytes = process.getInputStream().readAllBytes();
        if (outputBytes.length == 0) {
            return ResultV2.empty();
        }

        return parseMagickOutput(outputBytes);
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        List<String> command = buildCommand(path.toAbsolutePath().toString());
        ProcessBuilder pb = new ProcessBuilder(command);
        Process process = pb.start();

        boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            ResultV2 errRes = ResultV2.empty();
            errRes.addError(getName(), "identify timed out after " + timeout);
            return errRes;
        }

        byte[] outputBytes = process.getInputStream().readAllBytes();
        if (outputBytes.length == 0) {
            return ResultV2.empty();
        }

        return parseMagickOutput(outputBytes);
    }

    private List<String> buildCommand(String inputArg) {
        List<String> command = new ArrayList<>();
        if (wsl) {
            command.add("wsl");
        }
        for (String part : identifyPath.split("\\s+")) {
            if (!part.isBlank()) command.add(part);
        }
        command.addAll(List.of("-format", "%[json:]", inputArg));
        return command;
    }

    private ResultV2 parseMagickOutput(byte[] jsonBytes) {
        ResultV2 result = ResultV2.empty();
        try {
            List<MagickResult> magickResults;
            try {
                magickResults = OBJECT_MAPPER.readValue(jsonBytes, new TypeReference<>() {});
            } catch (Exception e) {
                MagickResult single = OBJECT_MAPPER.readValue(jsonBytes, MagickResult.class);
                magickResults = List.of(single);
            }

            if (!magickResults.isEmpty() && magickResults.getFirst().getImage() != null) {
                MagickImage img = magickResults.getFirst().getImage();
                if (img.getGeometry() != null) {
                    if (img.getGeometry().getWidth() != null) result.setWidth(img.getGeometry().getWidth().longValue());
                    if (img.getGeometry().getHeight() != null) result.setHeight(img.getGeometry().getHeight().longValue());
                }
                if (img.getMimeType() != null && !img.getMimeType().isBlank()) {
                    result.setMimetype(img.getMimeType());
                    result.addMimetype(img.getMimeType());
                }
            }

            result.setMetadata(getName(), magickResults);
        } catch (Exception e) {
            log.debug("Failed parsing identify output: {}", e.getMessage());
            result.addError(getName(), "Failed parsing ImageMagick output: " + e.getMessage());
        }
        return result;
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (contentType != null && IMAGE_MIME_PATTERN.matcher(contentType).find()) {
            return true;
        }
        if (filename != null) {
            String lower = filename.toLowerCase(Locale.ROOT);
            return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
                    || lower.endsWith(".tif") || lower.endsWith(".tiff") || lower.endsWith(".gif")
                    || lower.endsWith(".bmp") || lower.endsWith(".webp") || lower.endsWith(".psd")
                    || lower.endsWith(".svg") || lower.endsWith(".jp2") || lower.endsWith(".heic");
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
