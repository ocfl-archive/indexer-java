package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NsrlActionTest {

    @Test
    @DisplayName("Should lookup hash in NSRL database and attach metadata")
    void testNsrlLookup() throws Exception {
        byte[] payload = "Hello NSRL Database".getBytes(StandardCharsets.UTF_8);
        NsrlAction action = new NsrlAction("nsrl");

        // Compute SHA-1 for "Hello NSRL Database" -> 16bf24a56c4217dd95dc6c2c8f85b677053e1a0b
        // Let's test with streaming
        ResultV2 initial = action.stream(new ByteArrayInputStream(payload), "test.dll", null);
        String sha1 = initial.getChecksum().get("sha1");
        assertThat(sha1).isNotNull();

        action.addEntry(sha1, Map.of(
                "FileName", "test.dll",
                "ProductCode", "1234",
                "ProductName", "Sample OS Component",
                "MfgName", "Microsoft",
                "mime", "application/x-dosexec"
        ));

        ResultV2 matched = action.stream(new ByteArrayInputStream(payload), "test.dll", null);
        assertThat(matched.getMetadata()).containsKey("nsrl");
        assertThat(matched.getMimetype()).isEqualTo("application/x-dosexec");

        @SuppressWarnings("unchecked")
        Map<String, Object> meta = (Map<String, Object>) matched.getMetadata().get("nsrl");
        assertThat(meta).containsEntry("ProductName", "Sample OS Component")
                .containsEntry("MfgName", "Microsoft");
    }
}
