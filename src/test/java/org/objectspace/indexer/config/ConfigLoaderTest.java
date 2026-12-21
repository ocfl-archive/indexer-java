package org.objectspace.indexer.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.core.ActionDispatcher;

import java.io.InputStream;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigLoaderTest {

    @Test
    @DisplayName("Should load and parse real Go indexer.toml configuration with 100% compatibility")
    void testLoadRealGoIndexerToml() throws Exception {
        IndexerConfig config;
        try (InputStream in = getClass().getResourceAsStream("/indexer.toml")) {
            assertThat(in).isNotNull();
            config = ConfigLoader.loadToml(in);
        }

        assertThat(config.getHeaderSize()).isEqualTo(100000L);
        assertThat(config.getHeaderTimeout()).isEqualTo(Duration.ofSeconds(100));
        assertThat(config.getForceDownload()).isEqualTo("^image/.*$");
        assertThat(config.getMaxDownloadSize()).isEqualTo(4294967295L);

        // Check Indexer section
        IndexerConfig.IndexerSection indexer = config.getIndexer();
        assertThat(indexer).isNotNull();

        // MimeRelevance
        assertThat(indexer.getMimeRelevance()).isNotEmpty();
        assertThat(indexer.getMimeRelevance().get("1").getRegexp()).isEqualTo("^application/octet-stream$");
        assertThat(indexer.getMimeRelevance().get("1").getWeight()).isEqualTo(1);

        // XML Formats (FineReader10, mets, mei)
        assertThat(indexer.getXml().isEnabled()).isTrue();
        assertThat(indexer.getXml().getFormat()).containsKey("mets");
        assertThat(indexer.getXml().getFormat().get("mets").getType()).isEqualTo("metadata");
        assertThat(indexer.getXml().getFormat().get("mets").getSubtype()).isEqualTo("METS");

        // Siegfried / DROID
        assertThat(indexer.getSiegfried().isEnabled()).isTrue();
        assertThat(indexer.getSiegfried().getMimeMap()).containsEntry("x-fmt/92", "image/psd");
        assertThat(indexer.getSiegfried().getTypeMap()).containsKey("fmt/483");
        assertThat(indexer.getSiegfried().getTypeMap().get("fmt/483").type()).isEqualTo("text");

        // Tika
        assertThat(indexer.getTika().isEnabled()).isTrue();
        assertThat(indexer.getTika().getTimeout()).isEqualTo(Duration.ofSeconds(10));
        assertThat(indexer.getTika().getRegexpMime()).isEqualTo("^.");

        // External actions
        assertThat(indexer.getExternal()).hasSize(4);
        assertThat(indexer.getExternal().getFirst().getName()).isEqualTo("validateav");

        // Build ActionDispatcher from config
        ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);
        assertThat(dispatcher).isNotNull();
        assertThat(dispatcher.getActionNames()).contains("checksum", "xml", "siegfried", "tika", "ffprobe", "identify", "clamav", "validateav");
    }
}
