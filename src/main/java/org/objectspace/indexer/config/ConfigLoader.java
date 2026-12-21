package org.objectspace.indexer.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.toml.TomlFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.objectspace.indexer.actions.*;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.core.ActionDispatcher;
import org.objectspace.indexer.core.MimeWeight;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Factory and loader utility for parsing indexer configuration files (TOML, YAML, JSON)
 * and assembling ready-to-run {@link ActionDispatcher} instances with all registered actions.
 */
public class ConfigLoader {

    private static final ObjectMapper TOML_MAPPER = new ObjectMapper(new TomlFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .registerModule(new JavaTimeModule());

    /**
     * Loads an {@link IndexerConfig} from a TOML configuration file on disk.
     *
     * @param path NIO.2 path to the TOML configuration file
     * @return deserialized {@link IndexerConfig}
     * @throws Exception if reading or parsing the file fails
     */
    public static IndexerConfig loadToml(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            return loadToml(in);
        }
    }

    /**
     * Loads an {@link IndexerConfig} from a TOML input stream.
     *
     * @param in input stream containing TOML configuration content
     * @return deserialized {@link IndexerConfig}
     * @throws Exception if parsing the stream fails
     */
    public static IndexerConfig loadToml(InputStream in) throws Exception {
        return TOML_MAPPER.readValue(in, IndexerConfig.class);
    }

    /**
     * Loads an {@link IndexerConfig} from a TOML text string.
     *
     * @param tomlContent raw TOML configuration string
     * @return deserialized {@link IndexerConfig}
     * @throws Exception if parsing the TOML text fails
     */
    public static IndexerConfig loadToml(String tomlContent) throws Exception {
        return TOML_MAPPER.readValue(tomlContent, IndexerConfig.class);
    }

    /**
     * Creates and configures an {@link ActionDispatcher} based on the supplied {@link IndexerConfig}.
     * <p>
     * Initializes and registers MIME relevance rules, multi-digest checksum calculation, XML/JSON format
     * extractors, DROID/Siegfried PRONOM identifier, Apache Tika, FFprobe media metadata, ImageMagick identify,
     * ClamAV daemon antivirus scanner, NSRL hash lookup, YARA rules engine, and external webhook/CLI integrations.
     * </p>
     *
     * @param config the populated {@link IndexerConfig}
     * @return configured and ready-to-use {@link ActionDispatcher}
     */
    public static ActionDispatcher createDispatcher(IndexerConfig config) {
        IndexerConfig.IndexerSection sec = config.getIndexer() != null ? config.getIndexer() : new IndexerConfig.IndexerSection();

        // 1. MIME relevance rules
        List<MimeWeight> weights = new ArrayList<>();
        if (sec.getMimeRelevance() != null) {
            for (IndexerConfig.MimeRelevanceItem item : sec.getMimeRelevance().values()) {
                if (item.getRegexp() != null && !item.getRegexp().isBlank()) {
                    weights.add(new MimeWeight(item.getRegexp(), item.getWeight()));
                }
            }
        }
        ActionDispatcher dispatcher = new ActionDispatcher(weights);

        // 2. Multi-Digest Checksum Action (Standard)
        ChecksumAction checksumAction = new ChecksumAction("checksum", List.of("md5", "sha1", "sha256", "sha512"));
        dispatcher.registerAction(checksumAction);

        // 3. XML Action
        if (sec.getXml() != null && sec.getXml().isEnabled()) {
            XmlAction xmlAction = new XmlAction("xml", sec.getXml().getFormat());
            dispatcher.registerAction(xmlAction);
        }

        // 4. JSON Action
        if (sec.getJson() != null && sec.getJson().isEnabled()) {
            JsonAction jsonAction = new JsonAction("json", sec.getJson().getFormat());
            dispatcher.registerAction(jsonAction);
        }

        // 5. Siegfried / DROID Action
        if (sec.getSiegfried() != null && sec.getSiegfried().isEnabled()) {
            DroidAction droidAction = new DroidAction(
                    "siegfried",
                    sec.getSiegfried().getSignatureFile(),
                    sec.getSiegfried().getMimeMap(),
                    sec.getSiegfried().getTypeMap()
            );
            dispatcher.registerAction(droidAction);
        }

        // 6. Apache Tika Native Action
        if (sec.getTika() != null && sec.getTika().isEnabled()) {
            TikaAction tikaAction = new TikaAction(
                    "tika",
                    sec.getTika().getTimeout(),
                    sec.getTika().getRegexpMime(),
                    sec.getTika().getRegexpMimeNot(),
                    "content"
            );
            dispatcher.registerAction(tikaAction);
        }

        // 7. FFMPEG / FFprobe Action
        if (sec.getFfmpeg() != null && sec.getFfmpeg().isEnabled()) {
            FfprobeAction ffprobeAction = new FfprobeAction(
                    "ffprobe",
                    sec.getFfmpeg().getFfprobe(),
                    sec.getFfmpeg().getTimeout(),
                    sec.getFfmpeg().isWsl()
            );
            dispatcher.registerAction(ffprobeAction);
        }

        // 8. ImageMagick Identify Action
        if (sec.getImageMagick() != null && sec.getImageMagick().isEnabled()) {
            IdentifyAction identifyAction = new IdentifyAction(
                    "identify",
                    sec.getImageMagick().getIdentify(),
                    sec.getImageMagick().getConvert(),
                    sec.getImageMagick().isWsl(),
                    sec.getImageMagick().getTimeout()
            );
            dispatcher.registerAction(identifyAction);
        }

        // 9. ClamAV Action
        if (sec.getClamav() != null && sec.getClamav().isEnabled()) {
            ClamavAction clamavAction = new ClamavAction(
                    "clamav",
                    sec.getClamav().getHost(),
                    sec.getClamav().getPort(),
                    sec.getClamav().getTimeout()
            );
            dispatcher.registerAction(clamavAction);
        }

        // 10. NSRL Action
        if (sec.getNsrl() != null && sec.getNsrl().isEnabled()) {
            NsrlAction nsrlAction = new NsrlAction("nsrl");
            dispatcher.registerAction(nsrlAction);
        }

        // 11. External Actions
        if (sec.getExternal() != null) {
            for (IndexerConfig.ExternalItem ext : sec.getExternal()) {
                Set<ActionCapability> caps = new HashSet<>();
                if (ext.getActionCapabilities() != null) {
                    for (String c : ext.getActionCapabilities()) {
                        ActionCapability cap = ActionCapability.fromString(c);
                        if (cap != null) caps.add(cap);
                    }
                }
                if (caps.isEmpty()) {
                    caps.add(ActionCapability.ACTFILE);
                }

                ExternalAction.CallType callType = ExternalAction.CallType.fromString(ext.getCallType());
                ExternalAction externalAction = new ExternalAction(
                        ext.getName(),
                        ext.getAddress(),
                        callType,
                        ext.getMimeType(),
                        caps
                );
                dispatcher.registerAction(externalAction);
            }
        }

        // 12. YARA-X Action
        if (sec.getYaraX() != null && sec.getYaraX().isEnabled()) {
            String rulesPath = (!sec.getYaraX().getRulesFiles().isEmpty()) ? sec.getYaraX().getRulesFiles().getFirst() : "";
            YaraAction yaraAction = new YaraAction("yarax", "yr", rulesPath, sec.getYaraX().getTimeout(), 50);
            dispatcher.registerAction(yaraAction);
        }

        return dispatcher;
    }
}
