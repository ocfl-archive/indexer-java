package org.objectspace.indexer.actions;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Identifies specific JSON document formats and schemas by streaming field tokens using the Jackson Streaming API.
 * <p>
 * Matches top-level and nested JSON property names against configured mandatory and optional field sets
 * defined in {@link JsonFormatConfig}, without needing to deserialize arbitrary JSON trees into memory.
 * </p>
 */
public class JsonAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(JsonAction.class);
    private static final JsonFactory JSON_FACTORY = new JsonFactory();

    private final String name;
    private final Map<String, JsonFormatConfig> formats = new LinkedHashMap<>();
    private final int weight;

    /**
     * Constructs a JsonAction with standard priority weight (10).
     *
     * @param name    action identifier name (e.g. "json")
     * @param formats map of format identifier name to {@link JsonFormatConfig} rules
     */
    public JsonAction(String name, Map<String, JsonFormatConfig> formats) {
        this(name, formats, 10);
    }

    /**
     * Constructs a JsonAction with custom priority weight.
     *
     * @param name    action identifier name
     * @param formats map of format identifier name to {@link JsonFormatConfig} rules
     * @param weight  execution priority weight
     */
    public JsonAction(String name, Map<String, JsonFormatConfig> formats, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "json";
        this.weight = weight;
        if (formats != null) {
            this.formats.putAll(formats);
        }
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        ResultV2 result = ResultV2.empty();
        result.setMimetype("application/json");
        result.addMimetype("application/json");

        Set<String> fieldSet = new HashSet<>();
        try (JsonParser parser = JSON_FACTORY.createParser(input)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() == JsonToken.FIELD_NAME) {
                    fieldSet.add(parser.currentName().toLowerCase(Locale.ROOT));
                }
            }
        } catch (Exception e) {
            log.debug("JSON parsing finished or reached non-JSON content: {}", e.getMessage());
        }

        for (Map.Entry<String, JsonFormatConfig> entry : formats.entrySet()) {
            JsonFormatConfig format = entry.getValue();

            boolean mandatoryMatch = true;
            if (format.getMandatoryFields() != null) {
                for (String req : format.getMandatoryFields()) {
                    if (!fieldSet.contains(req.toLowerCase(Locale.ROOT))) {
                        mandatoryMatch = false;
                        break;
                    }
                }
            }
            if (!mandatoryMatch) {
                continue;
            }

            int optionalCount = 0;
            if (format.getOptionalFields() != null) {
                for (String opt : format.getOptionalFields()) {
                    if (fieldSet.contains(opt.toLowerCase(Locale.ROOT))) {
                        optionalCount++;
                    }
                }
            }
            if (optionalCount < format.getNumOptionals()) {
                continue;
            }

            // Match found!
            if (format.getType() != null) result.setType(format.getType());
            if (format.getSubtype() != null) result.setSubtype(format.getSubtype());
            if (format.getMime() != null && !format.getMime().isBlank()) {
                result.addMimetype(format.getMime());
                result.setMimetype(format.getMime());
            }
            if (format.getPronom() != null && !format.getPronom().isBlank()) {
                result.addPronom(format.getPronom());
                result.setPronom(format.getPronom());
            }
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("format", entry.getKey());
            meta.put("matchedFields", new ArrayList<>(fieldSet));
            result.setMetadata(getName(), meta);
            break;
        }

        return result;
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            return stream(in, path.getFileName().toString(), "application/json");
        }
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return true;
        }
        if (contentType != null) {
            String lower = contentType.toLowerCase(Locale.ROOT);
            return lower.contains("json") || lower.contains("text/plain");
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
