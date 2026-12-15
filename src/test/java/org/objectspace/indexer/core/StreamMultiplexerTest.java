package org.objectspace.indexer.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class StreamMultiplexerTest {

    @Test
    @DisplayName("Should multiplex stream data concurrently to multiple subscribers")
    void testMultiplexStream() throws Exception {
        byte[] testData = "Hello, Virtual Threads Stream Multiplexing in Java 25!".getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream source = new ByteArrayInputStream(testData);

        try (StreamMultiplexer multiplexer = new StreamMultiplexer();
             var executor = Executors.newVirtualThreadPerTaskExecutor()) {

            int subscribersCount = 5;
            List<InputStream> subscribers = multiplexer.createSubscribers(subscribersCount);
            List<CompletableFuture<byte[]>> readFutures = new ArrayList<>();

            for (InputStream sub : subscribers) {
                readFutures.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        sub.transferTo(baos);
                        return baos.toByteArray();
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }, executor));
            }

            long pumped = multiplexer.pump(source);
            assertThat(pumped).isEqualTo(testData.length);

            for (CompletableFuture<byte[]> future : readFutures) {
                byte[] received = future.join();
                assertThat(received).isEqualTo(testData);
            }
        }
    }
}
