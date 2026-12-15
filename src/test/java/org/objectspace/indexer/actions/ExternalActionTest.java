package org.objectspace.indexer.actions;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ExternalActionTest {

    private static HttpServer server;
    private static int port;

    @BeforeAll
    static void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();

        server.createContext("/webhook/url", exchange -> {
            String response = """
                    {
                        "mimetype": "application/x-custom-external",
                        "pronom": "fmt/custom-ext",
                        "metadata": {"validated": true}
                    }
                    """;
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        server.start();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Should invoke external HTTP REST webhook and merge result")
    void testExternalWebhook() throws Exception {
        String address = "http://127.0.0.1:" + port + "/webhook/url?path=[[PATH]]";
        ExternalAction action = new ExternalAction(
                "externalValidator",
                address,
                ExternalAction.CallType.EACTURL,
                null,
                Set.of(ActionCapability.ACTFILE, ActionCapability.ACTSTREAM),
                Duration.ofSeconds(5),
                100
        );

        ResultV2 result = action.stream(new ByteArrayInputStream(new byte[0]), "video.mp4", "video/mp4");
        assertThat(result.getMimetype()).isEqualTo("application/x-custom-external");
        assertThat(result.getPronom()).isEqualTo("fmt/custom-ext");
        assertThat(result.getMetadata("validated", Boolean.class)).contains(true);
    }
}
