package org.objectspace.indexer.actions;

import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;

/**
 * Connects directly to ClamAV Daemon (clamd) via TCP socket using the {@code zINSTREAM} streaming protocol.
 * <p>
 * Streams data chunks prefixed with 4-byte big-endian length headers, terminating with a 4-byte zero frame.
 * Captures and parses scan verdicts ({@code CLEAN}, {@code VIRUS_FOUND}, or error reports).
 * </p>
 */
public class ClamavAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(ClamavAction.class);

    private final String name;
    private final String host;
    private final int port;
    private final Duration timeout;
    private final int weight;

    /**
     * Constructs a ClamavAction with standard priority weight (100).
     *
     * @param name    action identifier name (e.g. "clamav")
     * @param host    clamd server hostname or IP address (e.g. "127.0.0.1")
     * @param port    clamd server port (default 3310)
     * @param timeout network socket connection and read timeout
     */
    public ClamavAction(String name, String host, int port, Duration timeout) {
        this(name, host, port, timeout, 100);
    }

    /**
     * Constructs a ClamavAction with custom priority weight.
     *
     * @param name    action identifier name
     * @param host    clamd server hostname or IP address
     * @param port    clamd server port
     * @param timeout network socket connection and read timeout
     * @param weight  execution priority weight
     */
    public ClamavAction(String name, String host, int port, Duration timeout, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "clamav";
        this.host = (host != null && !host.isBlank()) ? host : "127.0.0.1";
        this.port = (port > 0) ? port : 3310;
        this.timeout = timeout != null ? timeout : Duration.ofSeconds(10);
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        ResultV2 result = ResultV2.empty();

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), (int) timeout.toMillis());
            socket.setSoTimeout((int) timeout.toMillis());

            try (OutputStream out = socket.getOutputStream();
                 InputStream in = socket.getInputStream()) {

                // Send zINSTREAM command
                out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
                out.flush();

                byte[] chunk = new byte[64 * 1024];
                int read;
                while ((read = input.read(chunk)) != -1) {
                    ByteBuffer sizeHeader = ByteBuffer.allocate(4).putInt(read);
                    out.write(sizeHeader.array());
                    out.write(chunk, 0, read);
                }

                // Send zero-length chunk to terminate
                out.write(new byte[]{0, 0, 0, 0});
                out.flush();

                // Read clamd response
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String response = reader.readLine();

                Map<String, String> meta = new LinkedHashMap<>();
                if (response != null && response.contains("FOUND")) {
                    meta.put("status", "VIRUS_FOUND");
                    meta.put("details", response.trim());
                    result.addError(getName(), "Virus detected: " + response.trim());
                } else if (response != null && response.contains("OK")) {
                    meta.put("status", "CLEAN");
                } else {
                    meta.put("status", "UNKNOWN");
                    meta.put("response", response != null ? response : "null");
                }
                result.setMetadata(getName(), meta);
            }
        } catch (Exception e) {
            log.debug("ClamAV daemon scan error or not available: {}", e.getMessage());
            result.addError(getName(), "ClamAV error: " + e.getMessage());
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
}
