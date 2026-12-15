package org.objectspace.indexer.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ActionDispatcherTest {

    @Test
    @DisplayName("Should execute multiple streaming actions and merge results deterministically")
    void testStreamingActionsMerge() throws Exception {
        ActionDispatcher dispatcher = new ActionDispatcher(List.of(
                new MimeWeight("^application/pdf$", 100),
                new MimeWeight("^text/plain$", 40),
                new MimeWeight("^application/octet-stream$", 1)
        ));

        // Action 1: returns text/plain and fmt/111
        Action textAction = new Action() {
            @Override
            public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
                byte[] bytes = input.readAllBytes();
                ResultV2 res = ResultV2.builder()
                        .mimetype("text/plain")
                        .mimetypes(List.of("text/plain"))
                        .pronom("x-fmt/111")
                        .pronoms(List.of("x-fmt/111"))
                        .build();
                res.setMetadata("textLength", bytes.length);
                return res;
            }

            @Override
            public ResultV2 doV2(Path path) throws Exception {
                return stream(Files.newInputStream(path), path.getFileName().toString(), "text/plain");
            }

            @Override
            public boolean canHandle(String contentType, String filename) {
                return true;
            }

            @Override
            public String getName() {
                return "textAction";
            }

            @Override
            public Set<ActionCapability> getCaps() {
                return EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE);
            }

            @Override
            public int getWeight() {
                return 10;
            }
        };

        // Action 2: returns application/pdf and fmt/18
        Action pdfAction = new Action() {
            @Override
            public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
                byte[] bytes = input.readAllBytes();
                ResultV2 res = ResultV2.builder()
                        .mimetype("application/pdf")
                        .mimetypes(List.of("application/pdf"))
                        .pronom("fmt/18")
                        .pronoms(List.of("fmt/18"))
                        .build();
                res.setMetadata("pdfBytes", bytes.length);
                return res;
            }

            @Override
            public ResultV2 doV2(Path path) throws Exception {
                return stream(Files.newInputStream(path), path.getFileName().toString(), "application/pdf");
            }

            @Override
            public boolean canHandle(String contentType, String filename) {
                return true;
            }

            @Override
            public String getName() {
                return "pdfAction";
            }

            @Override
            public Set<ActionCapability> getCaps() {
                return EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE);
            }

            @Override
            public int getWeight() {
                return 20;
            }
        };

        // Action 3: throws error to test isolation
        Action failingAction = new Action() {
            @Override
            public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
                throw new IllegalStateException("Simulated stream error in action");
            }

            @Override
            public ResultV2 doV2(Path path) throws Exception {
                throw new IllegalStateException("Simulated path error in action");
            }

            @Override
            public boolean canHandle(String contentType, String filename) {
                return true;
            }

            @Override
            public String getName() {
                return "failingAction";
            }

            @Override
            public Set<ActionCapability> getCaps() {
                return EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE);
            }

            @Override
            public int getWeight() {
                return 30;
            }
        };

        dispatcher.registerAction(textAction);
        dispatcher.registerAction(pdfAction);
        dispatcher.registerAction(failingAction);

        byte[] payload = "%PDF-1.4 dummy content".getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream in = new ByteArrayInputStream(payload);

        ResultV2 result = dispatcher.stream(in, List.of("sample.pdf"), List.of("textAction", "pdfAction", "failingAction"));

        // Since application/pdf has weight 100 > text/plain (40), application/pdf wins as primary mimetype
        assertThat(result.getMimetype()).isEqualTo("application/pdf");
        assertThat(result.getMimetypes()).contains("application/pdf", "text/plain");
        assertThat(result.getPronom()).isEqualTo("fmt/18");
        assertThat(result.getPronoms()).contains("fmt/18", "x-fmt/111");
        assertThat(result.getType()).isEqualTo("application");
        assertThat(result.getSubtype()).isEqualTo("pdf");
        assertThat(result.getSize()).isEqualTo(payload.length);

        // Verify metadata from successful actions
        assertThat(result.getMetadata("textLength", Integer.class)).contains(payload.length);
        assertThat(result.getMetadata("pdfBytes", Integer.class)).contains(payload.length);

        // Verify error isolation
        assertThat(result.getErrors()).containsKey("failingAction");
        assertThat(result.getErrors().get("failingAction")).contains("Simulated stream error");
    }

    @Test
    @DisplayName("Should execute actions on NIO.2 Path")
    void testDoV2Path(@TempDir Path tempDir) throws Exception {
        Path testFile = tempDir.resolve("test.txt");
        Files.writeString(testFile, "Hello World from Java NIO.2");

        ActionDispatcher dispatcher = new ActionDispatcher(List.of(new MimeWeight("^text/plain$", 80)));
        dispatcher.registerAction(new Action() {
            @Override
            public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
                return ResultV2.builder().mimetype("text/plain").build();
            }

            @Override
            public ResultV2 doV2(Path path) throws Exception {
                return ResultV2.builder()
                        .mimetype("text/plain")
                        .mimetypes(List.of("text/plain"))
                        .checksum(Map.of("sha256", "mock-hash"))
                        .build();
            }

            @Override
            public boolean canHandle(String contentType, String filename) {
                return true;
            }

            @Override
            public String getName() {
                return "fileAction";
            }

            @Override
            public Set<ActionCapability> getCaps() {
                return EnumSet.of(ActionCapability.ACTFILE);
            }

            @Override
            public int getWeight() {
                return 10;
            }
        });

        ResultV2 result = dispatcher.doV2(testFile, List.of("test.txt"), List.of("fileAction"));
        assertThat(result.getMimetype()).isEqualTo("text/plain");
        assertThat(result.getChecksum()).containsEntry("sha256", "mock-hash");
        assertThat(result.getSize()).isEqualTo(Files.size(testFile));
    }
}
