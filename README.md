# ObjectSpace Indexer (Java)

High-performance, streaming-first digital preservation and format identification engine written in modern Java 21+.

`ObjectSpace Indexer` analyzes files and data streams concurrently using Java Virtual Threads (Project Loom) to identify file formats, extract technical metadata, compute cryptographic digests, scan for malware, and evaluate format schemas with zero temporary-disk-buffering overhead.

---

## Table of Contents

- [Key Features](#key-features)
- [Architecture Overview](#architecture-overview)
- [Quick Start](#quick-start)
  - [Prerequisites](#prerequisites)
  - [Maven Dependency](#maven-dependency)
  - [Basic Code Example](#basic-code-example)
  - [Streaming Code Example](#streaming-code-example)
- [Action Catalog Summary](#action-catalog-summary)
- [Configuration Summary](#configuration-summary)
- [Documentation Index](#documentation-index)
- [Building & Testing](#building--testing)
- [License](#license)

---

## Key Features

- **🚀 Concurrent Virtual Thread Fan-Out**: Distributes identification tasks across unbounded Virtual Threads (`Executors.newVirtualThreadPerTaskExecutor()`) for maximum throughput.
- **🌊 Non-Blocking Stream Multiplexing**: {@link org.objectspace.indexer.core.StreamMultiplexer} fans out a single `InputStream` to multiple subscriber actions simultaneously via in-memory piped buffers without spooling data to disk.
- **🏷️ Multi-Engine Format Identification**:
  - **PRONOM / DROID**: Native in-memory signature matching against UK National Archives DROID XML signatures.
  - **Apache Tika**: In-process document, media, and text extraction with zero external daemon overhead.
  - **XML & JSON Schema Matchers**: StAX-based streaming XML recognition and Jackson streaming JSON token inspection.
- **🔒 Multi-Digest Checksumming**: Computes MD5, SHA-1, SHA-256, SHA-512, SHA-3, and BLAKE2b digests concurrently in a single stream pass.
- **🛡️ Threat & Security Analysis**: Direct TCP `zINSTREAM` scanning via ClamAV daemon (`clamd`), NIST NSRL RDS hash verification, and YARA / YARA-X rule matching.
- **🎥 Deep Technical Metadata**: Audio, video, and image container inspection via FFprobe and ImageMagick (`magick identify`).
- **🌐 REST & Webhook Extensibility**: Invoke external webhooks via HTTP GET path interpolation or HTTP POST JSON payloads.
- **⚖️ Configurable MIME Relevance Engine**: Deterministic MIME type priority resolution using weighted regular expression rules.

---

## Architecture Overview

The indexer operates on a pipeline model coordinated by `ActionDispatcher`. Master data streams are fanned out concurrently to registered `Action` components via `StreamMultiplexer`.

```mermaid
flowchart TD
    subgraph Input["Input Data Source"]
        SourceStream["Master InputStream / NIO.2 File Path"]
    end

    subgraph Core["Indexer Core Engine"]
        AD["ActionDispatcher"]
        SM["StreamMultiplexer"]
        VT["Virtual Thread Pool<br/>(Executors.newVirtualThreadPerTaskExecutor)"]
    end

    subgraph Actions["Concurrent Action Pipeline"]
        A1["ChecksumAction<br/>(MD5, SHA-256, SHA-512, BLAKE2b)"]
        A2["DroidAction<br/>(PRONOM PUID Signatures)"]
        A3["TikaAction<br/>(Apache Tika In-Process)"]
        A4["XmlAction / JsonAction<br/>(StAX / Jackson Streaming)"]
        A5["ClamavAction<br/>(clamd TCP Socket zINSTREAM)"]
        A6["FfprobeAction / IdentifyAction<br/>(Technical AV & Image Metadata)"]
        A7["NsrlAction / YaraAction<br/>(Threat Intelligence & Hash RDS)"]
        A8["ExternalAction<br/>(HTTP REST Webhooks)"]
    end

    subgraph Output["Result Aggregation"]
        MimeEngine["MIME Relevance & Conflict Engine<br/>(Weighted Regex Rules)"]
        Result["ResultV2 Unified Metadata Object<br/>(MIME, PRONOM, Hashes, Dimensions, Metadata)"]
    end

    SourceStream --> AD
    AD --> SM
    SM -->|Piped Stream 1| VT
    SM -->|Piped Stream 2| VT
    SM -->|Piped Stream N| VT

    VT --> A1
    VT --> A2
    VT --> A3
    VT --> A4
    VT --> A5
    VT --> A6
    VT --> A7
    VT --> A8

    A1 --> MimeEngine
    A2 --> MimeEngine
    A3 --> MimeEngine
    A4 --> MimeEngine
    A5 --> MimeEngine
    A6 --> MimeEngine
    A7 --> MimeEngine
    A8 --> MimeEngine

    MimeEngine --> Result
```

---

## Quick Start

### Prerequisites

- **Java JDK 21** or higher.
- **Maven 3.9+** (or use the bundled `./mvnw.cmd` / `./mvnw` wrapper).

### Maven Build

Build and package the JAR:

```shell
./mvnw.cmd clean package
```

### Basic Code Example

Initialize the engine and analyze a local file:

```java
import org.objectspace.indexer.config.ConfigLoader;
import org.objectspace.indexer.config.IndexerConfig;
import org.objectspace.indexer.core.ActionDispatcher;
import org.objectspace.indexer.model.ResultV2;

import java.nio.file.Path;
import java.util.List;

public class Example {
    public static void main(String[] args) throws Exception {
        // 1. Load configuration from TOML
        IndexerConfig config = ConfigLoader.loadToml(Path.of("indexer.toml"));

        // 2. Instantiate the ActionDispatcher
        ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);

        // 3. Analyze a file on disk
        Path targetFile = Path.of("sample.pdf");
        ResultV2 result = dispatcher.doV2(targetFile, List.of(targetFile.getFileName().toString()), null);

        // 4. Inspect results
        System.out.println("Authoritative MIME: " + result.getMimetype());
        System.out.println("PRONOM PUID:        " + result.getPronom());
        System.out.println("SHA-256 Digest:     " + result.getChecksum().get("sha256"));
        System.out.println("File Size (bytes):  " + result.getSize());
    }
}
```

### Streaming Code Example

Analyze an in-memory or network input stream without saving to disk:

```java
import org.objectspace.indexer.config.ConfigLoader;
import org.objectspace.indexer.config.IndexerConfig;
import org.objectspace.indexer.core.ActionDispatcher;
import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class StreamExample {
    public static void main(String[] args) throws Exception {
        IndexerConfig config = ConfigLoader.loadToml(Path.of("indexer.toml"));
        ActionDispatcher dispatcher = ConfigLoader.createDispatcher(config);

        try (InputStream stream = Files.newInputStream(Path.of("archive.zip"))) {
            // Concurrent stream fan-out to all registered streaming actions
            ResultV2 result = dispatcher.stream(stream, List.of("archive.zip"), null);

            System.out.println("MIME: " + result.getMimetype());
            System.out.println("Checksums: " + result.getChecksum());
        }
    }
}
```

---

## Action Catalog Summary

| Action Name | Identifier | Input Protocol | Description |
| :--- | :--- | :--- | :--- |
| **Checksum** | `checksum` | Stream, File | Single-pass multi-digest calculation (MD5, SHA-1, SHA-256, SHA-512, SHA-3, BLAKE2b). |
| **Siegfried / DROID** | `siegfried` | Stream, File, Head | Native in-process PRONOM PUID binary signature identifier. |
| **Apache Tika** | `tika` | Stream, File, Head | Native in-process metadata and full-text extractor. |
| **ClamAV** | `clamav` | Stream, File | Antivirus scanning via ClamAV daemon TCP `zINSTREAM` socket. |
| **FFprobe** | `ffprobe` | Stream, File, Head | Technical audio/video duration, codec, bitrate, and container metadata. |
| **ImageMagick** | `identify` | Stream, File, Head | Image geometry (width/height), color depth, profiles, and frame properties. |
| **XML Matcher** | `xml` | Stream, File, Head | Streaming StAX recognition for root elements and schema attributes (METS, ALTO, etc.). |
| **JSON Matcher** | `json` | Stream, File, Head | Streaming Jackson token matching for mandatory and optional schema fields. |
| **NSRL RDS** | `nsrl` | Stream, File | NIST NSRL Reference Data Set hash lookup for known software identification. |
| **YARA / YARA-X** | `yarax` | Stream, File | Pattern matching engine evaluating compiled YARA signature rules. |
| **External Webhook** | custom | Stream, File, HTTP | Extensible REST integration supporting URL interpolation and JSON POST requests. |

---

## Configuration Summary

The indexer is configured via TOML (or YAML/JSON) files. Below is an excerpt illustrating common configuration sections:

```toml
headersize = 100000
headertimeout = "100s"
forcedownload = "^image/.*$"
maxdownloadsize = 4294967295

[Indexer]
# MIME type priority scoring (higher weight wins during conflict resolution)
[Indexer.MimeRelevance.1]
regexp = "^application/pdf$"
weight = 100

[Indexer.MimeRelevance.2]
regexp = "^application/mets\\+xml$"
weight = 90

[Indexer.XML.mets]
element = "mets"
regexp = false
type = "text"
subtype = "xml"
mime = "application/mets+xml"
pronom = "fmt/999"

[Indexer.Siegfried]
enabled = true
signaturefile = "data/DROID_SignatureFile_V119.xml"

[Indexer.Tika]
enabled = true
timeout = "15s"

[Indexer.clamav]
enabled = false
host = "127.0.0.1"
port = 3310
timeout = "10s"
```

For complete configuration specifications, see [docs/CONFIGURATION.md](docs/CONFIGURATION.md).

---

## Documentation Index

Explore the comprehensive documentation guides:

1. 🏛️ **[Architecture Guide](docs/ARCHITECTURE.md)**: Deep dive into the streaming engine, Virtual Threads execution model, StreamMultiplexer, and MIME resolution mechanics.
2. 📦 **[Action Catalog & Reference](docs/ACTIONS.md)**: Detailed technical specifications for every built-in action, input/output schemas, and execution options.
3. ⚙️ **[Configuration Reference](docs/CONFIGURATION.md)**: Exhaustive reference for all TOML/YAML/JSON configuration properties and schema formats.
4. 🛠️ **[Developer & Contributor Guide](docs/DEVELOPMENT.md)**: Guidelines for writing custom actions, building from source, testing, and performance tuning.

---

## Building & Testing

### Running Tests

Execute all unit and integration tests:

```shell
./mvnw.cmd test
```

### Packaging

Generate the deployment JAR artifact:

```shell
./mvnw.cmd package
```

The resulting artifact is located in `target/indexer-1.0.0-SNAPSHOT.jar`.

---

## License

This project is licensed under the Apache License 2.0.
