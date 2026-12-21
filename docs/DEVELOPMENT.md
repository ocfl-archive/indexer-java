# Developer & Contributor Guide

This guide describes how to develop, test, extend, and benchmark the **ObjectSpace Indexer (Java)** codebase.

---

## Table of Contents

- [Development Environment](#development-environment)
- [Building & Testing](#building--testing)
- [Implementing a Custom Action](#implementing-a-custom-action)
  - [Step 1: Implement the Action Interface](#step-1-implement-the-action-interface)
  - [Step 2: Register in ActionDispatcher](#step-2-register-in-actiondispatcher)
  - [Step 3: Add Unit & Integration Tests](#step-3-add-unit--integration-tests)
- [Performance & Concurrency Guidelines](#performance--concurrency-guidelines)
- [Testing Best Practices](#testing-best-practices)
- [Releasing & Publishing to Maven Central](#releasing--publishing-to-maven-central)
- [Troubleshooting & Common Pitfalls](#troubleshooting--common-pitfalls)

---

## Development Environment

- **JDK**: Java Development Kit 21 or later (Oracle JDK, Eclipse Temurin, or Amazon Corretto).
- **Build Tool**: Apache Maven 3.9+ (bundled Maven Wrapper `./mvnw.cmd` / `./mvnw` is provided).
- **IDE**: IntelliJ IDEA, VSCode, or Eclipse with Java 21 preview features enabled.

---

## Building & Testing

Run all unit tests across all actions:

```shell
./mvnw.cmd test
```

Compile and package the standalone JAR:

```shell
./mvnw.cmd clean package
```

Run a specific test class:

```shell
./mvnw.cmd test -Dtest=ChecksumActionTest
```

---

## Implementing a Custom Action

Custom format detectors, virus engines, or metadata extractors implement `org.objectspace.indexer.core.Action`.

### Step 1: Implement the Action Interface

```java
package org.objectspace.indexer.actions;

import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class CustomMetadataAction implements Action {

    private final String name;
    private final int weight;

    public CustomMetadataAction(String name, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "custom";
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        ResultV2 result = ResultV2.empty();

        // 1. Read necessary bytes (e.g. magic header or custom framing)
        byte[] header = input.readNBytes(1024);

        if (header.length >= 4 && header[0] == 0x43 && header[1] == 0x55 && header[2] == 0x53 && header[3] == 0x54) {
            result.setMimetype("application/x-custom-binary");
            result.addMimetype("application/x-custom-binary");
            result.setPronom("fmt/9999");
            result.addPronom("fmt/9999");
            result.setMetadata(getName(), Map.of("version", 1, "customFlag", true));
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
        // Return true if applicable to all, or filter by file extension / candidate MIME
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
```

### Step 2: Register in ActionDispatcher

```java
ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);
dispatcher.registerAction(new CustomMetadataAction("custom", 50));
```

### Step 3: Add Unit & Integration Tests

Create a JUnit 5 test class under `src/test/java/org/objectspace/indexer/actions/`:

```java
package org.objectspace.indexer.actions;

import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.*;

class CustomMetadataActionTest {

    @Test
    void testCustomHeaderDetection() throws Exception {
        CustomMetadataAction action = new CustomMetadataAction("custom", 50);
        byte[] payload = new byte[]{0x43, 0x55, 0x53, 0x54, 0x01, 0x02};

        ResultV2 result = action.stream(new ByteArrayInputStream(payload), "test.dat", null);

        assertEquals("application/x-custom-binary", result.getMimetype());
        assertEquals("fmt/9999", result.getPronom());
        assertNotNull(result.getMetadata().get("custom"));
    }
}
```

---

## Performance & Concurrency Guidelines

1. **Non-Blocking Virtual Thread Execution**: Never block carrier threads with synchronized methods on shared bottlenecks. Use `ConcurrentHashMap` or thread-confined local buffers.
2. **Buffer Sizing**: The default chunk size in `StreamMultiplexer.pump()` is 64 KB, and each subscriber pipe buffer is 1 MB. This configuration provides high throughput with negligible memory footprint.
3. **Stream Consuming Hygiene**: In streaming actions, consume as many bytes as needed and return promptly. If only the preamble is required, close the pipe early; the multiplexer will gracefully handle closed pipes.
4. **Process Lifetime**: When spawning native CLI tools (e.g. `ffprobe`, `magick`, `yr`), always configure process timeouts via `process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)` and invoke `process.destroyForcibly()` if the timeout expires.

---

## Testing Best Practices

- **Mock Streams**: Use `ByteArrayInputStream` to test stream parsing edge cases (empty streams, truncated headers, corrupt magic bytes).
- **Zero-Byte Streams**: Verify that all actions handle 0-byte input streams gracefully without throwing unhandled exceptions.
- **Merge Invariants**: When testing `ResultV2.merge()`, verify that candidate arrays (`mimetypes`, `pronoms`), checksum entries, and errors from both instances are preserved.

---

## Releasing & Publishing to Maven Central

The project is configured to automatically publish releases to **Maven Central** (via Sonatype Central Portal) upon pushing a Git tag.

### 1. GitHub Secrets Configuration

Ensure the following repository secrets are configured in GitHub (`Settings -> Secrets and variables -> Actions`):

| Secret Name | Description |
| :--- | :--- |
| `MAVEN_CENTRAL_USERNAME` (oder `SONATYPE_CENTRAL_USERNAME`) | Sonatype Central Portal User Token Username |
| `MAVEN_CENTRAL_TOKEN` (oder `SONATYPE_CENTRAL_PASSWORD`) | Sonatype Central Portal User Token Password |
| `MAVEN_GPG_PRIVATE_KEY` | ASCII-armored GPG private key for signing artifacts |
| `MAVEN_GPG_PASSPHRASE` | Passphrase for the GPG private key |

### 2. Publishing via Git Tag

Pushing any tag triggers the `.github/workflows/release.yml` workflow, which sets the POM version to the tag name (stripping leading `v`), builds artifacts, signs them, publishes to Maven Central, and creates a GitHub Release:

```shell
git tag v1.0.0
git push origin v1.0.0
```

---

## Troubleshooting & Common Pitfalls

| Symptom | Cause | Solution |
| :--- | :--- | :--- |
| `PipedInputStream` deadlock | Subscriber reading on the same thread as the multiplexer writer. | Ensure subscriber reads run on asynchronous Virtual Threads (`CompletableFuture.supplyAsync(..., executor)`). |
| Missing external binary (`ffprobe` / `magick`) | Binary not in system `PATH`. | Configure absolute executable path in TOML or verify with `ProgramChecker.findExecutable()`. |
| MIME type tie resolution | Multiple actions return different MIME types. | Add explicit `[Indexer.MimeRelevance]` priority rules in `indexer.toml`. |
| Large stream timeout | Network download or slow disk I/O exceeding action timeout. | Increase `timeout` duration for the specific action in `indexer.toml`. |
