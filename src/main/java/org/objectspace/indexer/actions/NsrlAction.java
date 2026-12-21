package org.objectspace.indexer.actions;

import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Performs NIST National Software Reference Library (NSRL) Reference Data Set (RDS) hash lookups.
 * <p>
 * Identifies known software files, operating system components, commercial products, and manufacturers
 * by matching calculated SHA-1 hashes against the NSRL dataset.
 * </p>
 */
public class NsrlAction implements Action {

    private final String name;
    private final Map<String, Map<String, Object>> nsrlDatabase = new ConcurrentHashMap<>();
    private final int weight;

    /**
     * Constructs an NsrlAction with default empty database and weight (100).
     *
     * @param name action identifier name (e.g. "nsrl")
     */
    public NsrlAction(String name) {
        this(name, Collections.emptyMap(), 100);
    }

    /**
     * Constructs an NsrlAction with pre-populated NSRL RDS entries and custom priority weight.
     *
     * @param name    action identifier name
     * @param entries map of SHA-1 hex strings to metadata attribute maps
     * @param weight  execution priority weight
     */
    public NsrlAction(String name, Map<String, Map<String, Object>> entries, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "nsrl";
        if (entries != null) {
            this.nsrlDatabase.putAll(entries);
        }
        this.weight = weight;
    }

    /**
     * Adds an NSRL RDS hash entry to the in-memory lookup table.
     *
     * @param sha1Hex  40-character SHA-1 hex string
     * @param metadata metadata map containing product, OS, and file details
     */
    public void addEntry(String sha1Hex, Map<String, Object> metadata) {
        if (sha1Hex != null && metadata != null) {
            nsrlDatabase.put(sha1Hex.toLowerCase(Locale.ROOT), metadata);
        }
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = input.read(buffer)) != -1) {
            sha1.update(buffer, 0, read);
        }
        String sha1Hex = bytesToHex(sha1.digest());

        ResultV2 result = ResultV2.empty();
        result.addChecksum("sha1", sha1Hex);

        Map<String, Object> entry = nsrlDatabase.get(sha1Hex.toLowerCase(Locale.ROOT));
        if (entry != null) {
            result.setMetadata(getName(), entry);
            if (entry.containsKey("mime")) {
                result.addMimetype(entry.get("mime").toString());
                result.setMimetype(entry.get("mime").toString());
            }
        }
        return result;
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            return stream(in, path.getFileName().toString(), null);
        }
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        return true;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ActionCapability> getCaps() {
        return Collections.unmodifiableSet(EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE));
    }

    @Override
    public int getWeight() {
        return weight;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
