package org.objectspace.indexer.util;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * FileMapper maps virtual or remote file URIs to local Java NIO.2 Paths based on host aliases.
 */
public class FileMapper {

    private final Map<String, String> mapping = new LinkedHashMap<>();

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
     * Resolves a file URI (e.g. file://archive/folder/data.xml or file:///tmp/test.txt) to a local NIO.2 Path.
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
