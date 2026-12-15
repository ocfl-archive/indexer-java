package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;
import org.objectspace.indexer.model.TypeSubtype;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DroidActionTest {

    @Test
    @DisplayName("Should detect file formats and apply PUID mappings natively in-memory")
    void testDroidFormatIdentificationAndMapping() throws Exception {
        Map<String, String> mimeMap = Map.of(
                "fmt/40", "application/msword",
                "x-fmt/111", "text/plain"
        );
        Map<String, TypeSubtype> typeMap = Map.of(
                "fmt/40", new TypeSubtype("document", "word"),
                "x-fmt/111", new TypeSubtype("text", "plain")
        );

        DroidAction action = new DroidAction("droid", null, mimeMap, typeMap);

        byte[] textData = "Plain text document content for PRONOM testing".getBytes(StandardCharsets.UTF_8);
        ResultV2 result = action.stream(new ByteArrayInputStream(textData), "sample.txt", "text/plain");

        assertThat(result.getMimetype()).contains("text/plain");
        assertThat(result.getMetadata()).containsKey("droid");
    }
}
