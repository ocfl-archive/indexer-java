package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ClamavActionTest {

    @Test
    @DisplayName("Should communicate with ClamAV daemon via zINSTREAM protocol")
    void testClamavScanProtocol() throws Exception {
        try (ServerSocket mockClamd = new ServerSocket(0)) {
            int port = mockClamd.getLocalPort();

            Thread.startVirtualThread(() -> {
                try (Socket client = mockClamd.accept();
                     InputStream in = client.getInputStream();
                     OutputStream out = client.getOutputStream()) {
                    // Read zINSTREAM command
                    byte[] cmd = in.readNBytes(10);
                    // Read chunk size + chunk
                    byte[] size = in.readNBytes(4);
                    byte[] zero = in.readNBytes(4);
                    out.write("stream: OK\n".getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } catch (Exception ignored) {
                }
            });

            ClamavAction action = new ClamavAction("clamav", "127.0.0.1", port, Duration.ofSeconds(2));
            ResultV2 result = action.stream(new ByteArrayInputStream("test file content".getBytes(StandardCharsets.UTF_8)), "file.txt", null);

            assertThat(result.getErrors()).isEmpty();
            assertThat(result.getMetadata()).containsKey("clamav");
            @SuppressWarnings("unchecked")
            var meta = (java.util.Map<String, String>) result.getMetadata().get("clamav");
            assertThat(meta).containsEntry("status", "CLEAN");
        }
    }
}
