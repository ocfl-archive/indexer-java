# Action Catalog & Technical Reference

This document provides technical documentation for all built-in `Action` implementations in **ObjectSpace Indexer**.

---

## Table of Contents

- [Action Interface & Lifecycle](#action-interface--lifecycle)
- [1. ChecksumAction](#1-checksumaction)
- [2. DroidAction (Siegfried / PRONOM)](#2-droidaction-siegfried--pronom)
- [3. TikaAction (Apache Tika Native)](#3-tikaaction-apache-tika-native)
- [4. ClamavAction (Antivirus Daemon)](#4-clamavaction-antivirus-daemon)
- [5. FfprobeAction (Audiovisual Metadata)](#5-ffprobeaction-audiovisual-metadata)
- [6. IdentifyAction (ImageMagick)](#6-identifyaction-imagemagick)
- [7. JsonAction (Jackson Streaming Schema)](#7-jsonaction-jackson-streaming-schema)
- [8. XmlAction (StAX Streaming XML)](#8-xmlaction-stax-streaming-xml)
- [9. NsrlAction (NIST RDS Hash Lookup)](#9-nsrlaction-nist-rds-hash-lookup)
- [10. YaraAction (YARA-X Signature Rules)](#10-yaraaction-yara-x-signature-rules)
- [11. ExternalAction (HTTP REST & Webhooks)](#11-externalaction-http-rest--webhooks)

---

## Action Interface & Lifecycle

Every identification and metadata component implements the `org.objectspace.indexer.core.Action` interface:

```mermaid
classDiagram
    class Action {
        <<interface>>
        +stream(InputStream input, String filename, String contentType) ResultV2
        +doV2(Path path) ResultV2
        +canHandle(String contentType, String filename) boolean
        +getName() String
        +getCaps() Set~ActionCapability~
        +getWeight() int
    }
```

### Action Capabilities

| Capability Flag | Bitmask | Description |
| :--- | :--- | :--- |
| `ACTFILE` | 1 | Supports scanning files directly from local disk via Java NIO.2 `Path`. |
| `ACTHTTP` | 2 | Supports processing HTTP URL resources. |
| `ACTHTTPS` | 4 | Supports processing HTTPS URL resources. |
| `ACTHEAD` | 8 | Supports quick preamble inspection (e.g. first 8 KB). |
| `ACTSTREAM` | 16 | Supports real-time streaming analysis via `InputStream`. |

---

## 1. ChecksumAction

### Overview
Computes cryptographic message digests over data streams in a single pass using JCA providers and BouncyCastle.

- **Identifier**: `checksum`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`
- **Supported Algorithms**: `MD5`, `SHA-1`, `SHA-256`, `SHA-512`, `SHA3-256`, `SHA3-512`, `BLAKE2B-256`, `BLAKE2B-512`.

### Execution Flow
```mermaid
flowchart LR
    StreamIn[InputStream] --> Pump[64KB Chunk Buffer]
    Pump --> MD5[MessageDigest MD5]
    Pump --> SHA256[MessageDigest SHA-256]
    Pump --> SHA512[MessageDigest SHA-512]
    MD5 --> Hex[bytesToHex]
    SHA256 --> Hex
    SHA512 --> Hex
    Hex --> Result[ResultV2.checksum Map]
```

### Output Result Schema
```json
{
  "checksum": {
    "md5": "e2fc714c4727ee9395f324cd2e7f331f",
    "sha256": "8f434346648f6b96df89dda901c5176b10a6d83961dd3c1ac88b59b2dc327aa4",
    "sha512": "38b060a751ac96384cd9327eb1b1e36a21fdb71114be07434c0cc7bf63f6e1da274edebfe76f65fbd51ad2f14898b95b22ed49d41d488dcede3f3e2f80e60ab5"
  }
}
```

---

## 2. DroidAction (Siegfried / PRONOM)

### Overview
Executes native in-process PRONOM format identification using UK National Archives DROID binary signature parsing (`DROID_SignatureFile_*.xml`). If no signature matches, it transparently falls back to Apache Tika magic byte detection.

- **Identifier**: `siegfried` (or `droid`)
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`

### Output Result Schema
```json
{
  "mimetype": "application/pdf",
  "mimetypes": ["application/pdf"],
  "pronom": "fmt/18",
  "pronoms": ["fmt/18"],
  "type": "application",
  "subtype": "pdf",
  "metadata": {
    "siegfried": {
      "puid": "fmt/18",
      "format": "Acrobat PDF 1.4 - Portable Document Format",
      "mime": "application/pdf"
    }
  }
}
```

---

## 3. TikaAction (Apache Tika Native)

### Overview
Embeds Apache Tika natively in-process without spawning external Java sub-processes or REST daemons. Extracts document properties, author, title, page counts, media durations, image dimensions, and full-text content up to a configurable length.

- **Identifier**: `tika`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`
- **Configuration Options**:
  - `timeout`: Maximum parsing timeout (default `10s`).
  - `regexpmime` / `regexpmimenot`: MIME filtering regular expressions.
  - `field`: Target metadata key for extracted text (default `"content"`).
  - `maxstringlength`: Maximum characters extracted (default `100,000`).

---

## 4. ClamavAction (Antivirus Daemon)

### Overview
Integrates directly with ClamAV Daemon (`clamd`) over a TCP socket using the zero-copy `zINSTREAM` streaming protocol.

```mermaid
sequenceDiagram
    participant Indexer as ClamavAction
    participant clamd as ClamAV Daemon (TCP 3310)

    Indexer->>clamd: Connect TCP socket (host:port)
    Indexer->>clamd: Write "zINSTREAM\0"
    loop For each 64KB chunk
        Indexer->>clamd: [4-byte length header] + [chunk payload]
    end
    Indexer->>clamd: [0x00000000] (End of Stream)
    clamd-->>Indexer: "stream: OK" OR "stream: Eicar-Signature FOUND"
```

- **Identifier**: `clamav`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`
- **Verdict Mapping**:
  - `OK` $\rightarrow$ `status: "CLEAN"`
  - `FOUND` $\rightarrow$ `status: "VIRUS_FOUND"`, records virus signature name into `ResultV2.errors`.

---

## 5. FfprobeAction (Audiovisual Metadata)

### Overview
Executes `ffprobe` in JSON output mode to extract audio/video streams, container formats, duration, bitrates, audio channels, and video dimensions.

- **Identifier**: `ffprobe`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`
- **WSL Support**: Set `wsl = true` to transparently route execution through Windows Subsystem for Linux (`wsl ffprobe`).

### Extracted Core Fields
- `result.width` & `result.height`: Maximum dimensions across video streams.
- `result.duration`: Media duration in integer seconds.
- `result.metadata["ffprobe"]`: Full raw JSON stream hierarchy from ffprobe.

---

## 6. IdentifyAction (ImageMagick)

### Overview
Executes ImageMagick (`magick identify -format "%[json:]"`) to capture comprehensive technical image properties including dimensions, resolution, color channels, bit depth, chromaticity, and EXIF profiles.

- **Identifier**: `identify`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`
- **Extracted Models**: Parsed into typed `MagickResult`, `MagickImage`, `Geometry`, `Statistics`, and `Chromaticity` objects.

---

## 7. JsonAction (Jackson Streaming Schema)

### Overview
Identifies specific JSON dialects and schemas using Jackson's high-speed streaming `JsonParser`. Iterates through property tokens without loading full JSON trees into memory.

- **Identifier**: `json`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`
- **Matching Rules**: Evaluates `mandatoryfields` and a minimum count (`numoptionals`) of `optionalfields`.

---

## 8. XmlAction (StAX Streaming XML)

### Overview
Uses non-validating streaming StAX (`XMLStreamReader`) to inspect XML root elements, namespaces, and attribute sets (with optional regex matching).

- **Identifier**: `xml`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHEAD`
- **Security**: Disables external entity resolution (XXE) and external DTD parsing.
- **Supported Formats**: METS, ALTO, MarcXML, Dublin Core, TEI, EAD, and custom schemas.

---

## 9. NsrlAction (NIST RDS Hash Lookup)

### Overview
Performs NIST National Software Reference Library (NSRL) Reference Data Set (RDS) hash lookups against calculated SHA-1 checksums to identify known operating system files and commercial software packages.

- **Identifier**: `nsrl`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`

---

## 10. YaraAction (YARA-X Signature Rules)

### Overview
Evaluates compiled or text YARA signature rules (`.yar`) using the YARA-X / YARA CLI binary (`yr scan`).

- **Identifier**: `yarax`
- **Capabilities**: `ACTSTREAM`, `ACTFILE`
- **Output**: Populates `ResultV2.metadata["yarax"]` with matched rule names, namespaces, and matched byte offsets.

---

## 11. ExternalAction (HTTP REST & Webhooks)

### Overview
Invokes external REST HTTP microservices to enrich metadata or delegate specialized format identification.

- **Identifier**: Custom configured name (e.g. `external-enricher`)
- **Capabilities**: `ACTSTREAM`, `ACTFILE`, `ACTHTTP`, `ACTHTTPS`
- **Invocation Modes**:
  1. `EACTURL`: HTTP GET request with `[[PATH]]` parameter placeholder substitution.
  2. `EACTJSONPOST`: HTTP POST request with JSON payload `{"path": "...", "contentType": "..."}`.
- **Response Handling**: If the response is a valid `ResultV2` JSON structure, it is automatically merged into the master result.
