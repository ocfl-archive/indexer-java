package org.objectspace.indexer.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ProgramCheckerTest {

    @Test
    @DisplayName("Should find standard executables via Java NIO.2")
    void testFindExecutable() {
        // 'java' should always be present on system
        Path javaPath = ProgramChecker.findExecutable("java");
        assertThat(javaPath).isNotNull();
        assertThat(javaPath.getFileName().toString().toLowerCase()).contains("java");

        // Non-existent binary
        Path nonExistent = ProgramChecker.findExecutable("definitely_non_existent_binary_xyz_123");
        assertThat(nonExistent).isNull();
    }
}
