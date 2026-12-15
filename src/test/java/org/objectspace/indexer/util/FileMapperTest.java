package org.objectspace.indexer.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileMapperTest {

    @Test
    @DisplayName("Should resolve file URIs to local NIO.2 Path correctly")
    void testFileMapping() {
        FileMapper mapper = new FileMapper(Map.of(
                "archive", "/mnt/storage/archive",
                "temp", "C:/temp"
        ));

        Path path = mapper.mapUriToPath(URI.create("file://archive/2026/report.pdf"));
        assertThat(path.toString().replace("\\", "/")).contains("/mnt/storage/archive/2026/report.pdf");

        assertThatThrownBy(() -> mapper.mapUriToPath(URI.create("http://example.com/test.txt")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> mapper.mapUriToPath(URI.create("file://unknown_alias/test.txt")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
