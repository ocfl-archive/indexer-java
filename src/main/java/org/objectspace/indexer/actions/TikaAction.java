package org.objectspace.indexer.actions;

import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Embeds Apache Tika natively in-process to extract rich metadata and full-text
 * directly without any external Tika server process or HTTP overhead.
 * <p>
 * Extracts document properties, author, title, page counts, image dimensions, audio/video duration,
 * and text contents up to a configurable length threshold.
 * </p>
 */
public class TikaAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(TikaAction.class);

    private final String name;
    private final Duration timeout;
    private final Pattern regexpMime;
    private final Pattern regexpMimeNot;
    private final String field;
    private final int maxStringLength;
    private final int weight;
    private final Parser parser;

    /**
     * Constructs a TikaAction with default max text length (100,000 characters) and default weight (50).
     *
     * @param name          action identifier name (e.g. "tika")
     * @param timeout       execution timeout duration
     * @param regexpMime    optional regular expression matching allowed MIME types
     * @param regexpMimeNot optional regular expression matching excluded MIME types
     * @param field         metadata field name to store extracted text content (e.g. "content")
     */
    public TikaAction(String name, Duration timeout, String regexpMime, String regexpMimeNot, String field) {
        this(name, timeout, regexpMime, regexpMimeNot, field, 100_000, 50);
    }

    /**
     * Constructs a TikaAction with custom max text length and priority weight.
     *
     * @param name            action identifier name
     * @param timeout         execution timeout duration
     * @param regexpMime      optional regular expression matching allowed MIME types
     * @param regexpMimeNot   optional regular expression matching excluded MIME types
     * @param field           metadata field name to store extracted text content
     * @param maxStringLength maximum characters of text to extract before truncation
     * @param weight          execution priority weight
     */
    public TikaAction(String name, Duration timeout, String regexpMime, String regexpMimeNot, String field, int maxStringLength, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "tika";
        this.timeout = timeout != null ? timeout : Duration.ofSeconds(10);
        this.regexpMime = (regexpMime != null && !regexpMime.isBlank()) ? Pattern.compile(regexpMime) : null;
        this.regexpMimeNot = (regexpMimeNot != null && !regexpMimeNot.isBlank()) ? Pattern.compile(regexpMimeNot) : null;
        this.field = (field != null && !field.isBlank()) ? field : "content";
        this.maxStringLength = maxStringLength;
        this.weight = weight;
        this.parser = new AutoDetectParser();
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        if (!canHandle(contentType, filename)) {
            return ResultV2.empty();
        }

        Metadata metadata = new Metadata();
        if (filename != null && !filename.isBlank()) {
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
        }
        if (contentType != null && !contentType.isBlank()) {
            metadata.set(Metadata.CONTENT_TYPE, contentType);
        }

        BodyContentHandler handler = new BodyContentHandler(maxStringLength);
        ParseContext context = new ParseContext();

        try {
            parser.parse(input, handler, metadata, context);
        } catch (org.apache.tika.exception.ZeroByteFileException e) {
            log.debug("Tika zero byte file: {}", filename);
        } catch (Exception e) {
            log.debug("Tika parsing note for {}: {}", filename, e.getMessage());
        }

        ResultV2 result = ResultV2.empty();

        String detectedMime = metadata.get(Metadata.CONTENT_TYPE);
        if (detectedMime != null && !detectedMime.isBlank()) {
            String cleanMime = detectedMime.split(";")[0].trim();
            result.setMimetype(cleanMime);
            result.addMimetype(cleanMime);
        }

        // Image dimensions if available
        String imageWidth = metadata.get("tiff:ImageWidth");
        if (imageWidth == null) imageWidth = metadata.get("Image Width");
        if (imageWidth != null) {
            try {
                result.setWidth(Long.parseLong(imageWidth.replaceAll("[^0-9]", "")));
            } catch (Exception ignored) {
            }
        }

        String imageHeight = metadata.get("tiff:ImageLength");
        if (imageHeight == null) imageHeight = metadata.get("Image Height");
        if (imageHeight != null) {
            try {
                result.setHeight(Long.parseLong(imageHeight.replaceAll("[^0-9]", "")));
            } catch (Exception ignored) {
            }
        }

        // Audio/Video duration if available
        String durationStr = metadata.get("xmpDM:duration");
        if (durationStr != null) {
            try {
                result.setDuration((long) Double.parseDouble(durationStr));
            } catch (Exception ignored) {
            }
        }

        Map<String, Object> metaMap = new LinkedHashMap<>();
        for (String key : metadata.names()) {
            String[] vals = metadata.getValues(key);
            if (vals.length == 1) {
                metaMap.put(key, vals[0]);
            } else if (vals.length > 1) {
                metaMap.put(key, Arrays.asList(vals));
            }
        }
        if (field != null && !field.isBlank()) {
            String extractedText = handler.toString();
            if (!extractedText.isBlank()) {
                metaMap.put(field, extractedText);
            }
        }

        result.setMetadata(getName(), metaMap);
        return result;
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            return stream(in, path.getFileName().toString(), Files.probeContentType(path));
        }
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (contentType != null) {
            if (regexpMime != null && !regexpMime.matcher(contentType).find()) {
                return false;
            }
            if (regexpMimeNot != null && regexpMimeNot.matcher(contentType).find()) {
                return false;
            }
        }
        return true;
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
