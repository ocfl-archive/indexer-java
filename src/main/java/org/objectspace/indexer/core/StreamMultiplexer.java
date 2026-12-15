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
 * StreamMultiplexer distributes a single source InputStream concurrently to multiple recipient InputStreams
 * using in-memory piped streams and virtual-thread-safe buffers.
 */
public class StreamMultiplexer implements Closeable {

    private static final int DEFAULT_BUFFER_SIZE = 1024 * 1024; // 1MB buffer

    private final List<PipedOutputStream> outputs = new ArrayList<>();
    private final List<PipedInputStream> inputs = new ArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /**
     * Creates N subscriber InputStreams that will receive copies of whatever is multiplexed.
     *
     * @param count number of subscriber streams
     * @return list of InputStreams for subscribers
     * @throws IOException if pipe creation fails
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
     * Reads the source stream completely and distributes its bytes to all registered subscribers in real-time.
     *
     * @param source source InputStream
     * @return total bytes written
     * @throws IOException if reading or writing fails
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

    private void closeOutputs() {
        for (PipedOutputStream out : outputs) {
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }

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
