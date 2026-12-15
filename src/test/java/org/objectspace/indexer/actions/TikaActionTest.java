package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class TikaActionTest {

    @Test
    @DisplayName("Should extract text and metadata natively in-process from document stream")
    void testTikaMetadataAndTextExtraction() throws Exception {
        String html = """
                <!DOCTYPE html>
                <html>
                <head>
                    <title>Sample Document Title</title>
                    <meta name="author" content="Indexer Team"/>
                </head>
                <body>
                    <h1>Welcome to ObjectSpace Indexer</h1>
                    <p>This is a native Apache Tika test stream.</p>
                </body>
                </html>
                """;

        TikaAction action = new TikaAction("tika", Duration.ofSeconds(5), null, null, "fulltext");
        ResultV2 result = action.stream(
                new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                "index.html",
                "text/html"
        );

        assertThat(result.getMimetype()).contains("text/html");
        assertThat(result.getMetadata()).containsKey("tika");

        @SuppressWarnings("unchecked")
        var tikaMeta = (java.util.Map<String, Object>) result.getMetadata().get("tika");
        assertThat(tikaMeta).containsKey("dc:title");
        assertThat(tikaMeta.get("dc:title")).isEqualTo("Sample Document Title");
        assertThat(tikaMeta).containsKey("fulltext");
        assertThat(tikaMeta.get("fulltext").toString()).contains("Welcome to ObjectSpace Indexer");
    }
}
