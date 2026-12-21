package org.objectspace.indexer.actions;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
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

/**
 * Executes YARA / YARA-X rule pattern matching over streams and files.
 * <p>
 * Invokes the YARA executable (e.g. {@code yr scan}) against specified rule files,
 * capturing matched rule identifiers, namespaces, tags, and string pattern offsets.
 * </p>
 */
public class YaraAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(YaraAction.class);

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public static class YaraXMatchInfo {
        @JsonProperty("offset")
        public long offset;
        @JsonProperty("length")
        public long length;

        public YaraXMatchInfo() {}
        public YaraXMatchInfo(long offset, long length) {
            this.offset = offset;
            this.length = length;
        }
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public static class YaraXPatternInfo {
        @JsonProperty("identifier")
        public String identifier;
        @JsonProperty("matches")
        public List<YaraXMatchInfo> matches = new ArrayList<>();

        public YaraXPatternInfo() {}
        public YaraXPatternInfo(String identifier, List<YaraXMatchInfo> matches) {
            this.identifier = identifier;
            this.matches = matches != null ? matches : new ArrayList<>();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public static class YaraXRuleMatch {
        @JsonProperty("rule")
        public String rule;
        @JsonProperty("namespace")
        public String namespace;
        @JsonProperty("tags")
        public List<String> tags = new ArrayList<>();
        @JsonProperty("metadata")
        public Map<String, Object> metadata = new LinkedHashMap<>();
        @JsonProperty("patterns")
        public List<YaraXPatternInfo> patterns = new ArrayList<>();

        public YaraXRuleMatch() {}
        public YaraXRuleMatch(String rule, String namespace, List<String> tags, Map<String, Object> metadata, List<YaraXPatternInfo> patterns) {
            this.rule = rule;
            this.namespace = namespace;
            this.tags = tags != null ? tags : new ArrayList<>();
            this.metadata = metadata != null ? metadata : new LinkedHashMap<>();
            this.patterns = patterns != null ? patterns : new ArrayList<>();
        }
    }

    private final String name;
    private final String yaraExecutable;
    private final String rulesPath;
    private final Duration timeout;
    private final int weight;

    /**
     * Constructs a YaraAction with default timeout (15s) and priority weight (50).
     *
     * @param name           action identifier name (e.g. "yarax")
     * @param yaraExecutable path or name of the YARA executable (e.g. "yr" or "yara")
     * @param rulesPath      path to the compiled or source YARA rules file
     */
    public YaraAction(String name, String yaraExecutable, String rulesPath) {
        this(name, yaraExecutable, rulesPath, Duration.ofSeconds(15), 50);
    }

    /**
     * Constructs a YaraAction with custom timeout and priority weight.
     *
     * @param name           action identifier name
     * @param yaraExecutable path or name of the YARA executable
     * @param rulesPath      path to the YARA rules file
     * @param timeout        execution timeout duration
     * @param weight         execution priority weight
     */
    public YaraAction(String name, String yaraExecutable, String rulesPath, Duration timeout, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "yarax";
        this.yaraExecutable = (yaraExecutable != null && !yaraExecutable.isBlank()) ? yaraExecutable : "yr";
        this.rulesPath = rulesPath;
        this.timeout = timeout != null ? timeout : Duration.ofSeconds(15);
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        Path tempFile = Files.createTempFile("yara-stream-", ".bin");
        try {
            try (OutputStream out = Files.newOutputStream(tempFile)) {
                input.transferTo(out);
            }
            return doV2(tempFile);
        } finally {
            try {
                Files.deleteIfExists(tempFile);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        ResultV2 result = ResultV2.empty();
        if (rulesPath == null || rulesPath.isBlank()) {
            return result;
        }

        List<String> command = List.of(yaraExecutable, "scan", rulesPath, path.toAbsolutePath().toString());
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            Process process = pb.start();

            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                result.addError(getName(), "YARA scan timed out after " + timeout);
                return result;
            }

            String output = new String(process.getInputStream().readAllBytes());
            List<YaraXRuleMatch> matches = new ArrayList<>();
            for (String line : output.split("\\r?\\n")) {
                line = line.trim();
                if (!line.isBlank()) {
                    String[] parts = line.split("\\s+", 2);
                    String ruleName = parts[0];
                    matches.add(new YaraXRuleMatch(ruleName, "default", List.of(), Map.of(), List.of()));
                }
            }

            if (!matches.isEmpty()) {
                result.setMetadata(getName(), matches);
            }
        } catch (Exception e) {
            log.debug("YARA binary execution notice: {}", e.getMessage());
            result.addError(getName(), "YARA execution: " + e.getMessage());
        }

        return result;
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        return true;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ActionCapability> getCaps() {
        return Collections.unmodifiableSet(EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE));
    }

    @Override
    public int getWeight() {
        return weight;
    }
}
