package org.objectspace.indexer.actions;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Security;
import java.util.*;

/**
 * Calculates cryptographic message digests (MD5, SHA-1, SHA-256, SHA-512, SHA-3, BLAKE2b)
 * concurrently in a single stream pass.
 * <p>
 * Uses standard Java Cryptography Architecture (JCA) providers alongside BouncyCastle for extended
 * digest algorithms such as BLAKE2b and SHA-3.
 * </p>
 */
public class ChecksumAction implements Action {

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    private final String name;
    private final List<String> algorithms;
    private final int weight;

    /**
     * Constructs a ChecksumAction with standard priority weight (10).
     *
     * @param name       action identifier name (e.g. "checksum")
     * @param algorithms list of hash algorithm names (e.g. "md5", "sha256", "sha512")
     */
    public ChecksumAction(String name, List<String> algorithms) {
        this(name, algorithms, 10);
    }

    /**
     * Constructs a ChecksumAction with custom priority weight.
     *
     * @param name       action identifier name
     * @param algorithms list of hash algorithm names
     * @param weight     execution priority weight
     */
    public ChecksumAction(String name, List<String> algorithms, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "checksum";
        this.algorithms = (algorithms != null && !algorithms.isEmpty()) ? new ArrayList<>(algorithms) : List.of("md5", "sha256", "sha512");
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        Map<String, MessageDigest> digests = new LinkedHashMap<>();
        for (String algo : algorithms) {
            MessageDigest md = resolveMessageDigest(algo);
            if (md != null) {
                digests.put(algo.toLowerCase(Locale.ROOT), md);
            }
        }

        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = input.read(buffer)) != -1) {
            for (MessageDigest md : digests.values()) {
                md.update(buffer, 0, read);
            }
        }

        Map<String, String> checksumResults = new LinkedHashMap<>();
        for (Map.Entry<String, MessageDigest> entry : digests.entrySet()) {
            byte[] hash = entry.getValue().digest();
            checksumResults.put(entry.getKey(), bytesToHex(hash));
        }

        ResultV2 result = ResultV2.empty();
        result.setChecksum(checksumResults);
        result.setMetadata(getName(), checksumResults);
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

    private MessageDigest resolveMessageDigest(String algo) {
        String normalized = algo.trim().toUpperCase(Locale.ROOT).replace("-", "");
        try {
            return switch (normalized) {
                case "MD5" -> MessageDigest.getInstance("MD5");
                case "SHA1" -> MessageDigest.getInstance("SHA-1");
                case "SHA256" -> MessageDigest.getInstance("SHA-256");
                case "SHA512" -> MessageDigest.getInstance("SHA-512");
                case "SHA3256" -> MessageDigest.getInstance("SHA3-256");
                case "SHA3512" -> MessageDigest.getInstance("SHA3-512");
                case "BLAKE2B256" -> MessageDigest.getInstance("BLAKE2B-256", "BC");
                case "BLAKE2B512", "BLAKE2B" -> MessageDigest.getInstance("BLAKE2B-512", "BC");
                default -> MessageDigest.getInstance(algo);
            };
        } catch (NoSuchAlgorithmException | java.security.NoSuchProviderException e) {
            try {
                return MessageDigest.getInstance(algo);
            } catch (NoSuchAlgorithmException ex) {
                return null;
            }
        }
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
