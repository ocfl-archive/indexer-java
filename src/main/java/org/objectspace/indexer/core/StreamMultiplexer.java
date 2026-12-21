package org.objectspace.indexer.core;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Distributes a single master {@link InputStream} concurrently to multiple recipient subscriber
 * {@link InputStream} instances using non-blocking in-memory piped streams.
 * <p>
 * This class facilitates efficient, single-pass streaming across multiple independent analysis
 * actions (e.g., checksumming, PRONOM identification, antivirus scanning, text extraction) without
 * buffering the entire payload into disk temporary files or duplicating network transfers.
 * </p>
 * <p>
 * <b>Threading Model:</b> Subscribers typically run in separate Virtual Threads. While {@link #pump(InputStream)}
 * writes data chunks to all registered output pipes, each subscriber independently consumes from its
 * corresponding piped input stream. If a subscriber closes its pipe early (e.g. after reading header bytes),
 * subsequent writes to that specific pipe are silently ignored without interrupting other subscribers.
 * </p>
 */
public class StreamMultiplexer implements Closeable {

    /** Default buffer size (1 MB) allocated for each subscriber's piped input stream. */
    private static final int DEFAULT_BUFFER_SIZE = 1024 * 1024; // 1MB buffer

    private final List<PipedOutputStream> outputs = new ArrayList<>();
    private final List<PipedInputStream> inputs = new ArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /**
     * Creates and connects {@code count} subscriber {@link InputStream} instances.
     * Each subscriber will receive an exact copy of the bytes pumped through this multiplexer.
     *
     * @param count the number of subscriber streams to create
     * @return a list of {@link InputStream} instances, one for each subscriber
     * @throws IOException if pipe initialization or connection fails
     */
    public synchronized List<InputStream> createSubscribers(int count) throws IOException {
        List<InputStream> subscribers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            PipedInputStream pin = new PipedInputStream(DEFAULT_BUFFER_SIZE);
            PipedOutputStream pout = new PipedOutputStream(pin);
            outputs.add(pout);
            inputs.add(pin);
            subscribers.add(pin);
        }
        return subscribers;
    }

    /**
     * Reads the source input stream to completion and broadcasts each byte chunk to all registered subscribers.
     * <p>
     * Once the source stream reaches EOF, all subscriber output streams are flushed and closed, signaling
     * EOF to each subscriber.
     * </p>
     *
     * @param source the master {@link InputStream} to read; must not be null
     * @return the total number of bytes read from the source stream and pumped to subscribers
     * @throws IOException if reading from the source stream fails
     */
    public long pump(InputStream source) throws IOException {
        byte[] buffer = new byte[64 * 1024]; // 64KB transfer chunks
        long totalBytes = 0;
        int read;

        try {
            while ((read = source.read(buffer)) != -1) {
                totalBytes += read;
                for (PipedOutputStream out : outputs) {
                    try {
                        out.write(buffer, 0, read);
                    } catch (IOException ignored) {
                        // subscriber might have closed early or finished
                    }
                }
            }
            for (PipedOutputStream out : outputs) {
                try {
                    out.flush();
                } catch (IOException ignored) {
                }
            }
        } finally {
            closeOutputs();
        }

        return totalBytes;
    }

    /**
     * Closes all subscriber output pipes, causing subscribers reading from their input pipes to receive EOF.
     */
    private void closeOutputs() {
        for (PipedOutputStream out : outputs) {
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Closes this multiplexer and all associated piped input and output streams.
     */
    @Override
    public synchronized void close() {
        if (closed.compareAndSet(false, true)) {
            closeOutputs();
            for (PipedInputStream in : inputs) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }
}
