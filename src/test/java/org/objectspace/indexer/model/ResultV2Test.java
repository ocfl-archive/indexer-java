package org.objectspace.indexer.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ResultV2Test {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Should merge multiple ResultV2 instances correctly")
    void testMerge() {
        ResultV2 r1 = ResultV2.builder()
                .mimetype("text/plain")
                .mimetypes(List.of("text/plain"))
                .pronom("x-fmt/111")
                .pronoms(List.of("x-fmt/111"))
                .checksum(Map.of("md5", "abc", "sha256", "def"))
                .width(100)
                .height(200)
                .duration(10)
                .size(1024)
                .type("text")
                .subtype("plain")
                .build();
        r1.setMetadata("author", "Alice");
        r1.addError("tika", "timeout");

        ResultV2 r2 = ResultV2.builder()
                .mimetype("application/pdf")
                .mimetypes(List.of("application/pdf", "text/plain"))
                .pronom("fmt/18")
                .pronoms(List.of("fmt/18"))
                .checksum(Map.of("sha512", "ghi"))
                .width(500)
                .height(150)
                .duration(20)
                .size(2048)
                .type("document")
                .subtype("pdf")
                .build();
        r2.setMetadata("pageCount", 5);
        r2.addError("siegfried", "not found");

        r1.merge(r2);

        assertThat(r1.getMimetype()).isEqualTo("application/pdf");
        assertThat(r1.getMimetypes()).containsExactly("application/pdf", "text/plain");
        assertThat(r1.getPronom()).isEqualTo("fmt/18");
        assertThat(r1.getPronoms()).containsExactly("fmt/18", "x-fmt/111");
        assertThat(r1.getChecksum()).containsEntry("md5", "abc")
                .containsEntry("sha256", "def")
                .containsEntry("sha512", "ghi");
        assertThat(r1.getWidth()).isEqualTo(500);
        assertThat(r1.getHeight()).isEqualTo(200);
        assertThat(r1.getDuration()).isEqualTo(20);
        assertThat(r1.getSize()).isEqualTo(2048);
        assertThat(r1.getType()).isEqualTo("document");
        assertThat(r1.getSubtype()).isEqualTo("pdf");

        assertThat(r1.getMetadata("author", String.class)).contains("Alice");
        assertThat(r1.getMetadata("pageCount", Integer.class)).contains(5);
        assertThat(r1.getErrors()).containsEntry("tika", "timeout")
                .containsEntry("siegfried", "not found");
    }

    @Test
    @DisplayName("Should serialize and deserialize JSON correctly")
    void testJsonSerialization() throws Exception {
        ResultV2 result = ResultV2.builder()
                .mimetype("image/png")
                .mimetypes(List.of("image/png"))
                .pronom("fmt/11")
                .pronoms(List.of("fmt/11"))
                .checksum(Map.of("sha256", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"))
                .width(1920)
                .height(1080)
                .size(654321)
                .type("image")
                .subtype("png")
                .build();
        result.setMetadata("colorspace", "sRGB");

        String json = objectMapper.writeValueAsString(result);
        assertThat(json).contains("\"mimetype\":\"image/png\"")
                .contains("\"pronom\":\"fmt/11\"")
                .contains("\"width\":1920")
                .contains("\"height\":1080")
                .contains("\"colorspace\":\"sRGB\"");

        ResultV2 deserialized = objectMapper.readValue(json, ResultV2.class);
        assertThat(deserialized.getMimetype()).isEqualTo("image/png");
        assertThat(deserialized.getPronom()).isEqualTo("fmt/11");
        assertThat(deserialized.getWidth()).isEqualTo(1920);
        assertThat(deserialized.getHeight()).isEqualTo(1080);
        assertThat(deserialized.getMetadata("colorspace", String.class)).contains("sRGB");
    }
}
