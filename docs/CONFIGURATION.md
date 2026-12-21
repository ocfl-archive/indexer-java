# Configuration Guide & Reference

This document provides a comprehensive configuration guide for **ObjectSpace Indexer**, covering all supported TOML, YAML, and JSON configuration parameters.

---

## Table of Contents

- [Overview & File Formats](#overview--file-formats)
- [Global Parameters](#global-parameters)
- [Indexer Section (`[Indexer]`)](#indexer-section-indexer)
  - [MIME Relevance Rules (`[Indexer.MimeRelevance]`)](#mime-relevance-rules-indexermimerelevance)
  - [XML Format Matchers (`[Indexer.XML]`)](#xml-format-matchers-indexerxml)
  - [JSON Format Matchers (`[Indexer.JSON]`)](#json-format-matchers-indexerjson)
  - [Siegfried / DROID Section (`[Indexer.Siegfried]`)](#siegfried--droid-section-indexersiegfried)
  - [Apache Tika Section (`[Indexer.Tika]`)](#apache-tika-section-indexertika)
  - [FFprobe Section (`[Indexer.FFMPEG]`)](#ffprobe-section-indexerffmpeg)
  - [ImageMagick Section (`[Indexer.ImageMagick]`)](#imagemagick-section-indexerimagemagick)
  - [ClamAV Antivirus Daemon (`[Indexer.clamav]`)](#clamav-antivirus-daemon-indexerclamav)
  - [NSRL RDS Hash Lookup (`[Indexer.nsrl]`)](#nsrl-rds-hash-lookup-indexernsrl)
  - [YARA / YARA-X Rules (`[Indexer.YaraX]`)](#yara--yara-x-rules-indexeryarax)
  - [External Webhooks (`[[Indexer.External]]`)](#external-webhooks-indexerexternal)
  - [File Host Path Mapping (`[[Indexer.FileMap]]`)](#file-host-path-mapping-indexerfilemap)
- [Complete Example Configuration](#complete-example-configuration)

---

## Overview & File Formats

Configuration files can be written in **TOML**, **YAML**, or **JSON**. The engine deserializes Go-style duration strings (e.g. `"100s"`, `"15m"`, `"500ms"`, `"2h"`) and supports case-insensitive property aliases.

```mermaid
graph LR
    TOML[indexer.toml] --> ConfigLoader
    YAML[indexer.yaml] --> ConfigLoader
    JSON[indexer.json] --> ConfigLoader
    ConfigLoader --> IndexerConfig[IndexerConfig Object]
    IndexerConfig --> ActionDispatcher
```

---

## Global Parameters

| Key | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `headersize` | integer | `100000` | Number of bytes to read during initial header probing. |
| `headertimeout` | string | `"100s"` | Go-style duration timeout for initial header inspection. |
| `forcedownload` | string | `"^image/.*$"` | Regex pattern of MIME types that force immediate payload fetching. |
| `maxdownloadsize`| integer | `4294967295` | Maximum allowable stream size in bytes (~4 GB). |
| `tempDir` | string | `null` | Optional custom directory for temporary file storage. |

---

## Indexer Section (`[Indexer]`)

### MIME Relevance Rules (`[Indexer.MimeRelevance]`)
Used by `ActionDispatcher` to sort and pick the authoritative primary MIME type when multiple actions report candidate types.

```toml
[Indexer.MimeRelevance.1]
regexp = "^application/pdf$"
weight = 100

[Indexer.MimeRelevance.2]
regexp = "^application/mets\\+xml$"
weight = 90

[Indexer.MimeRelevance.3]
regexp = "^text/xml$"
weight = 10
```

---

### XML Format Matchers (`[Indexer.XML]`)
Defines StAX streaming element and attribute match rules:

```toml
[Indexer.XML.mets]
element = "mets"
regexp = false
type = "text"
subtype = "xml"
mime = "application/mets+xml"
pronom = "fmt/999"

[Indexer.XML.alto]
element = "alto"
regexp = true
type = "text"
subtype = "xml"
mime = "application/alto+xml"
pronom = "fmt/888"

[Indexer.XML.alto.attributes]
"xmlns" = "^http://www\\.loc\\.gov/standards/alto/.*"
```

---

### JSON Format Matchers (`[Indexer.JSON]`)
Defines field-based matching rules for structured JSON formats:

```toml
[Indexer.JSON.geojson]
mandatoryfields = ["type", "features"]
optionalfields = ["geometry", "properties", "coordinates"]
numoptionals = 1
mime = "application/geo+json"
pronom = "fmt/1000"
type = "application"
subtype = "geo+json"
```

---

### Siegfried / DROID Section (`[Indexer.Siegfried]`)

```toml
[Indexer.Siegfried]
enabled = true
signaturefile = "data/DROID_SignatureFile_V119.xml"

[Indexer.Siegfried.MimeMap]
"fmt/18" = "application/pdf"

[Indexer.Siegfried.TypeMap.fmt_18]
type = "application"
subtype = "pdf"
```

---

### Apache Tika Section (`[Indexer.Tika]`)

```toml
[Indexer.Tika]
enabled = true
timeout = "15s"
field = "content"
regexpmime = ".*"
regexpmimenot = "^(video|audio)/.*"
```

---

### FFprobe Section (`[Indexer.FFMPEG]`)

```toml
[Indexer.FFMPEG]
enabled = true
ffprobe = "ffprobe"
wsl = false
timeout = "15s"
```

---

### ImageMagick Section (`[Indexer.ImageMagick]`)

```toml
[Indexer.ImageMagick]
enabled = true
identify = "magick identify"
convert = "magick convert"
wsl = false
timeout = "15s"
```

---

### ClamAV Antivirus Daemon (`[Indexer.clamav]`)

```toml
[Indexer.clamav]
enabled = true
host = "127.0.0.1"
port = 3310
timeout = "10s"
```

---

### NSRL RDS Hash Lookup (`[Indexer.nsrl]`)

```toml
[Indexer.nsrl]
enabled = true
```

---

### YARA / YARA-X Rules (`[Indexer.YaraX]`)

```toml
[Indexer.YaraX]
enabled = true
rulesfiles = ["rules/index.yar"]
timeout = "15s"
```

---

### External Webhooks (`[[Indexer.External]]`)

```toml
[[Indexer.External]]
name = "custom-enricher"
address = "https://enricher.internal.org/inspect?file=[[PATH]]"
calltype = "EACTURL"
actioncapabilities = ["ACTFILE", "ACTHTTP", "ACTHTTPS"]
mimetype = "^application/.*"

[[Indexer.External]]
name = "post-analyzer"
address = "https://analyzer.internal.org/analyze"
calltype = "EACTJSONPOST"
actioncapabilities = ["ACTSTREAM", "ACTFILE"]
mimetype = ".*"
```

---

### File Host Path Mapping (`[[Indexer.FileMap]]`)
Maps virtual file URI host aliases (e.g. `file://archive/path/doc.xml`) to concrete local directories:

```toml
[[Indexer.FileMap]]
alias = "archive"
folder = "/mnt/storage/archive"

[[Indexer.FileMap]]
alias = "incoming"
folder = "D:\\data\\incoming"
```

---

## Complete Example Configuration

```toml
headersize = 100000
headertimeout = "100s"
forcedownload = "^image/.*$"
maxdownloadsize = 4294967295

[Indexer]

# MIME relevance ranking rules
[Indexer.MimeRelevance.1]
regexp = "^application/pdf$"
weight = 100

[Indexer.MimeRelevance.2]
regexp = "^application/mets\\+xml$"
weight = 90

[Indexer.MimeRelevance.3]
regexp = "^text/xml$"
weight = 10

# XML dialect recognition
[Indexer.XML.mets]
element = "mets"
regexp = false
type = "text"
subtype = "xml"
mime = "application/mets+xml"
pronom = "fmt/999"

# JSON format recognition
[Indexer.JSON.geojson]
mandatoryfields = ["type", "features"]
numoptionals = 0
mime = "application/geo+json"
type = "application"
subtype = "geo+json"

# Native DROID / Siegfried
[Indexer.Siegfried]
enabled = true
signaturefile = "data/DROID_SignatureFile_V119.xml"

# In-process Apache Tika
[Indexer.Tika]
enabled = true
timeout = "15s"

# FFprobe technical AV metadata
[Indexer.FFMPEG]
enabled = true
ffprobe = "ffprobe"
timeout = "15s"

# ImageMagick technical image metadata
[Indexer.ImageMagick]
enabled = true
identify = "magick identify"
timeout = "15s"

# ClamAV daemon antivirus scanner
[Indexer.clamav]
enabled = false
host = "127.0.0.1"
port = 3310
timeout = "10s"

# NSRL RDS hash verification
[Indexer.nsrl]
enabled = true

# YARA pattern rules
[Indexer.YaraX]
enabled = false
rulesfiles = ["rules/default.yar"]
timeout = "15s"
```
