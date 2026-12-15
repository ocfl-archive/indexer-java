package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChecksumActionTest {

    @Test
    @DisplayName("Should compute accurate message digests for known input")
    void testChecksumCalculations() throws Exception {
        byte[] data = "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream input = new ByteArrayInputStream(data);

        ChecksumAction action = new ChecksumAction("checksum", List.of("md5", "sha1", "sha256", "sha512", "blake2b-256"));
        ResultV2 result = action.stream(input, "fox.txt", "text/plain");

        assertThat(result.getChecksum())
                .containsEntry("md5", "9e107d9d372bb6826bd81d3542a419d6")
                .containsEntry("sha1", "2fd4e1c67a2d28fced849ee1bb76e7391b93eb12")
                .containsEntry("sha256", "d7a8fbb307d7809469ca9abcb0082e4f8d5651e46d3cdb762d02d0bf37c9e592")
                .containsKey("sha512")
                .containsKey("blake2b-256");

        assertThat(result.getMetadata("checksum", Object.class)).isPresent();
    }
}
