package org.objectspace.indexer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectspace.indexer.config.ConfigLoader;
import org.objectspace.indexer.config.IndexerConfig;
import org.objectspace.indexer.core.ActionDispatcher;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IndexerEndToEndIntegrationTest {

    private IndexerConfig loadTestConfig() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/indexer.toml")) {
            assertThat(in).isNotNull();
            return ConfigLoader.loadToml(in);
        }
    }

    @Test
    @DisplayName("End-to-End analysis of XML METS file through configured ActionDispatcher")
    void testEndToEndMetsXml(@TempDir Path tempDir) throws Exception {
        IndexerConfig config = loadTestConfig();
        ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);

        String metsContent = """
                <?xml version="1.0" encoding="UTF-8"?>
                <mets:mets xmlns:mets="http://www.loc.gov/METS/" OBJID="ark:/12345/67890">
                    <mets:metsHdr CREATEDATE="2026-12-15T12:00:00"/>
                </mets:mets>
                """;

        Path sampleFile = tempDir.resolve("sample_mets.xml");
        Files.writeString(sampleFile, metsContent);

        // Stream analysis
        ResultV2 streamResult = dispatcher.stream(
                new ByteArrayInputStream(metsContent.getBytes(StandardCharsets.UTF_8)),
                List.of("sample_mets.xml"),
                List.of("checksum", "xml", "tika")
        );

        assertThat(streamResult.getType()).isEqualTo("metadata");
        assertThat(streamResult.getSubtype()).isEqualTo("METS");
        assertThat(streamResult.getMimetype()).isEqualTo("application/xml");
        assertThat(streamResult.getChecksum()).containsKey("sha256").containsKey("md5");
        assertThat(streamResult.getSize()).isEqualTo(metsContent.getBytes(StandardCharsets.UTF_8).length);

        // Path analysis via Java NIO.2
        ResultV2 pathResult = dispatcher.doV2(sampleFile, List.of("sample_mets.xml"), List.of("checksum", "xml", "tika"));
        assertThat(pathResult.getType()).isEqualTo("metadata");
        assertThat(pathResult.getSubtype()).isEqualTo("METS");
        assertThat(pathResult.getChecksum()).isEqualTo(streamResult.getChecksum());
    }

    @Test
    @DisplayName("End-to-End analysis of plain text file with Checksum and Tika")
    void testEndToEndPlainText() throws Exception {
        IndexerConfig config = loadTestConfig();
        ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);

        String textContent = "Hello from ObjectSpace Java 25 Indexer Engine!\n";
        byte[] bytes = textContent.getBytes(StandardCharsets.UTF_8);

        ResultV2 result = dispatcher.stream(
                new ByteArrayInputStream(bytes),
                List.of("readme.txt"),
                List.of("checksum", "tika")
        );

        assertThat(result.getMimetype()).contains("text/plain");
        assertThat(result.getChecksum()).containsKey("sha256").containsKey("md5");
        assertThat(result.getSize()).isEqualTo(bytes.length);
    }
}
