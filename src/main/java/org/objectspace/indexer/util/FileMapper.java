package org.objectspace.indexer.util;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Maps virtual or remote file URIs (e.g. {@code file://archive/data.xml}) to concrete local Java NIO.2 {@link Path}
 * locations based on configured host alias mount mappings.
 */
public class FileMapper {

    private final Map<String, String> mapping = new LinkedHashMap<>();

    /**
     * Constructs a FileMapper with host alias to local directory mapping rules.
     *
     * @param mapping map where keys are URI host aliases (e.g. "archive") and values are local base directories
     */
    public FileMapper(Map<String, String> mapping) {
        if (mapping != null) {
            for (Map.Entry<String, String> entry : mapping.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    this.mapping.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
                }
            }
        }
    }

    /**
     * Resolves a file URI (e.g. {@code file://archive/folder/data.xml} or {@code file:///tmp/test.txt}) to a local NIO.2 {@link Path}.
     *
     * @param uri URI to resolve; must have the "file" scheme
     * @return normalized local NIO.2 {@link Path}
     * @throws IllegalArgumentException if the URI scheme is not "file" or if the host alias is unmapped
     */
    public Path mapUriToPath(URI uri) {
        if (uri == null || uri.getScheme() == null || !"file".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Cannot handle URI scheme: need 'file://' scheme");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            host = uri.getAuthority();
        }
        String basePath = "";
        if (host != null && !host.isBlank()) {
            basePath = mapping.get(host.toLowerCase(Locale.ROOT));
            if (basePath == null) {
                throw new IllegalArgumentException("No mapping configured for host alias: " + host);
            }
        }

        String rawPath = uri.getRawPath();
        String decodedPath = URLDecoder.decode(rawPath != null ? rawPath : "", StandardCharsets.UTF_8);

        if (!basePath.isBlank()) {
            // Strip leading slashes if appending to basePath
            if (decodedPath.startsWith("/") || decodedPath.startsWith("\\")) {
                decodedPath = decodedPath.substring(1);
            }
            return Path.of(basePath, decodedPath).normalize();
        }

        // Standard absolute local path
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            if (decodedPath.startsWith("/") && decodedPath.length() > 2 && decodedPath.charAt(2) == ':') {
                decodedPath = decodedPath.substring(1);
            }
        }
        return Path.of(decodedPath).normalize();
    }
}
