package org.objectspace.indexer.util;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Cross-platform executable discovery and validation utility using Java NIO.2.
 * <p>
 * Locates external command-line binaries on the host system, searching direct paths,
 * system {@code PATH} environment directories, and applying platform-specific executable
 * file extensions (e.g. {@code .exe}, {@code .cmd}, {@code .bat}) on Windows.
 * </p>
 */
public class ProgramChecker {

    private static final boolean IS_WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    private static final List<String> WINDOWS_EXTENSIONS = List.of(".exe", ".cmd", ".bat", ".com");

    /**
     * Checks if the given program name or path is available and executable on the host system.
     *
     * @param programName name of the program (e.g. "ffprobe", "magick") or absolute/relative path
     * @return Path to the executable if found, null otherwise
     */
    public static Path findExecutable(String programName) {
        if (programName == null || programName.isBlank()) {
            return null;
        }

        // Direct path check
        Path directPath = Path.of(programName);
        if (isExecutableFile(directPath)) {
            return directPath.toAbsolutePath().normalize();
        }

        if (IS_WINDOWS) {
            for (String ext : WINDOWS_EXTENSIONS) {
                Path withExt = Path.of(programName + ext);
                if (isExecutableFile(withExt)) {
                    return withExt.toAbsolutePath().normalize();
                }
            }
        }

        // Check PATH environment variable
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(PatternQuote(File.pathSeparator))) {
                if (dir.isBlank()) continue;
                Path candidateDir = Path.of(dir);
                if (Files.isDirectory(candidateDir)) {
                    Path candidate = candidateDir.resolve(programName);
                    if (isExecutableFile(candidate)) {
                        return candidate.toAbsolutePath().normalize();
                    }
                    if (IS_WINDOWS) {
                        for (String ext : WINDOWS_EXTENSIONS) {
                            Path candidateWithExt = candidateDir.resolve(programName + ext);
                            if (isExecutableFile(candidateWithExt)) {
                                return candidateWithExt.toAbsolutePath().normalize();
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    private static boolean isExecutableFile(Path path) {
        try {
            return Files.isRegularFile(path) && (IS_WINDOWS ? Files.isReadable(path) : Files.isExecutable(path));
        } catch (Exception e) {
            return false;
        }
    }

    private static String PatternQuote(String s) {
        return java.util.regex.Pattern.quote(s);
    }
}
