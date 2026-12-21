# System Architecture

This document describes the architectural design, concurrency model, stream multiplexing mechanisms, and decision algorithms of the **ObjectSpace Indexer**.

---

## Table of Contents

- [Architectural Goals & Principles](#architectural-goals--principles)
- [Component Architecture](#component-architecture)
- [Concurrency & Virtual Threading Model](#concurrency--virtual-threading-model)
- [Zero-Copy Stream Multiplexing](#zero-copy-stream-multiplexing)
  - [Multiplexing Sequence Flow](#multiplexing-sequence-flow)
- [Execution Lifecycle](#execution-lifecycle)
- [MIME Relevance & Conflict Resolution](#mime-relevance--conflict-resolution)
  - [Decision Flowchart](#decision-flowchart)
- [Class & Interface Hierarchy](#class--interface-hierarchy)
- [Error Handling & Fault Tolerance](#error-handling--fault-tolerance)

---

## Architectural Goals & Principles

1. **Streaming-First Execution**: Avoid buffering large datasets or entire video/audio files into temporary files whenever streaming is supported.
2. **True Parallelism via Java Virtual Threads**: Utilize lightweight Java 21+ Virtual Threads (`Thread.ofVirtual()` / `Executors.newVirtualThreadPerTaskExecutor()`) to achieve zero thread-exhaustion during I/O-bound analysis.
3. **Deterministic Identification**: Resolve competing file format candidates (e.g. generic `text/xml` vs specialized `application/mets+xml`) using weighted regular expression rules.
4. **Resilience & Isolation**: Failure or timeout in one analysis action (e.g. an external webhook or malformed image) does not crash or degrade other actions in the pipeline.
5. **Format & Language Agnostic Configuration**: Compatible with configurations exported from Go-based indexing infrastructures (supporting TOML, YAML, and JSON).

---

## Component Architecture

The indexer is organized into modular layers:

```mermaid
graph TD
    subgraph ConfigLayer["Configuration Layer"]
        CL["ConfigLoader"]
        IC["IndexerConfig"]
        MR["MimeWeight Rules"]
        FM["FileMapper"]
    end

    subgraph CoreLayer["Core Orchestration Engine"]
        AD["ActionDispatcher"]
        SM["StreamMultiplexer"]
        VTE["VirtualThreadPerTaskExecutor"]
        AC["ActionCapability Registry"]
    end

    subgraph ActionLayer["Action Handlers (org.objectspace.indexer.actions)"]
        CA["ChecksumAction"]
        DA["DroidAction (PRONOM)"]
        TA["TikaAction (Apache Tika)"]
        XA["XmlAction (StAX)"]
        JA["JsonAction (Jackson)"]
        FA["FfprobeAction (AV)"]
        IA["IdentifyAction (Magick)"]
        CLAM["ClamavAction (clamd)"]
        NS["NsrlAction (NIST RDS)"]
        YA["YaraAction (YARA-X)"]
        EA["ExternalAction (REST)"]
    end

    subgraph ModelLayer["Unified Data Model"]
        RV["ResultV2"]
        TS["TypeSubtype"]
        MI["MagickImage / FullMagickResult"]
    end

    CL -->|Produces| IC
    IC -->|Configures| AD
    IC -->|Initializes| FM
    AD -->|Dispatches via| VTE
    AD -->|Splits Streams via| SM
    VTE --> CA & DA & TA & XA & JA & FA & IA & CLAM & NS & YA & EA
    CA & DA & TA & XA & JA & FA & IA & CLAM & NS & YA & EA -->|Accumulate| RV
```

---

## Concurrency & Virtual Threading Model

Traditional thread pools face thread-exhaustion bottlenecks when waiting on network sockets (ClamAV daemon, REST webhooks) or piped stream reads. 

ObjectSpace Indexer uses **Java 21 Virtual Threads**:
- For every streaming dispatch, an unbonded `ExecutorService` created via `Executors.newVirtualThreadPerTaskExecutor()` is instantiated.
- Each registered action runs inside its own isolated Virtual Thread.
- When an action blocks on stream I/O or network reads, the underlying carrier thread is released to service other tasks.
- Virtual Threads provide full asynchronous non-blocking performance while retaining simple, sequential blocking code semantics.

---

## Zero-Copy Stream Multiplexing

The `StreamMultiplexer` enables single-pass distribution of an `InputStream` to an arbitrary number of consumer actions without copying bytes to disk:

1. **Pipe Allocation**: `StreamMultiplexer.createSubscribers(N)` establishes $N$ connected pairs of `PipedOutputStream` and `PipedInputStream` with 1 MB in-memory buffers.
2. **Concurrent Execution**: Asynchronous Virtual Threads begin reading from their dedicated `PipedInputStream`.
3. **Master Pumping**: The `pump(InputStream source)` loop reads 64 KB chunks from the master source stream and writes each chunk to all open `PipedOutputStream` instances.
4. **Early Termination Handling**: If an action finishes early (e.g., inspecting only the first 8 KB header bytes) and closes its pipe, `StreamMultiplexer` suppresses `IOException` on that closed pipe and continues pumping seamlessly to remaining subscribers.

### Multiplexing Sequence Flow

```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant Dispatcher as ActionDispatcher
    participant Mux as StreamMultiplexer
    participant VT1 as Virtual Thread 1 (ChecksumAction)
    participant VT2 as Virtual Thread 2 (DroidAction)
    participant VT3 as Virtual Thread 3 (TikaAction)

    Client->>Dispatcher: stream(sourceStream, filename, mimeHint)
    Dispatcher->>Mux: createSubscribers(3)
    Mux-->>Dispatcher: [pipeIn1, pipeIn2, pipeIn3]

    Dispatcher->>VT1: CompletableFuture.supplyAsync(ChecksumAction.stream(pipeIn1))
    Dispatcher->>VT2: CompletableFuture.supplyAsync(DroidAction.stream(pipeIn2))
    Dispatcher->>VT3: CompletableFuture.supplyAsync(TikaAction.stream(pipeIn3))

    Dispatcher->>Mux: pump(sourceStream)
    loop For each 64KB chunk
        Mux->>VT1: write chunk
        Mux->>VT2: write chunk
        Mux->>VT3: write chunk
    end
    Mux->>Mux: closeOutputs() (EOF signaled)

    VT1-->>Dispatcher: Checksum Result
    VT2-->>Dispatcher: DROID Result
    VT3-->>Dispatcher: Tika Result

    Dispatcher->>Dispatcher: merge(results) & resolveMimeAndPronom()
    Dispatcher-->>Client: Unified ResultV2
```

---

## Execution Lifecycle

The processing pipeline executes through five distinct stages:

```mermaid
stateDiagram-v2
    [*] --> Probing: Source Provided (Stream or Path)
    Probing --> Dispatching: Read Initial Preamble (8KB Magic Bytes)
    Dispatching --> FanOut: Spawn Virtual Threads & Subscribe Pipes
    FanOut --> Execution: Run Registered Actions Concurrently
    Execution --> Merging: Collect Action Outputs & Error Reports
    Merging --> MIME_Resolution: Apply MimeWeight Scoring & Taxonomies
    MIME_Resolution --> [*]: Return ResultV2
```

1. **Probing Stage**: The engine samples the first 8 KB of the stream (using mark/reset on `BufferedInputStream`) to determine initial content type candidates.
2. **Dispatching Stage**: Actions are filtered by capability (`ActionCapability.ACTSTREAM` or `ActionCapability.ACTFILE`) and compatibility rules (`canHandle`).
3. **Concurrent Fan-Out**: Virtual Threads execute action routines simultaneously against multiplexed stream pipes or direct file paths.
4. **Result Merging**: The dispatcher collects all `CompletableFuture` outcomes, merging dimensions, durations, checksums, error logs, and custom metadata maps into a central `ResultV2`.
5. **MIME & PRONOM Resolution**: Candidate MIME types and PRONOM PUIDs are ranked and selected based on configured priority weights.

---

## MIME Relevance & Conflict Resolution

In digital preservation pipelines, format identifiers frequently produce conflicting classifications:
- DROID may identify a file as `fmt/101` (`application/pdf`).
- Tika may return `application/pdf`.
- An XML analyzer may detect a specific schema such as `application/mets+xml` while Apache Tika identifies it as generic `text/xml` or `application/xml`.

The `ActionDispatcher` uses a prioritized rule set of `MimeWeight` regular expressions to select the authoritative MIME type:

$$ \text{Selected MIME} = \arg\max_{m \in \text{Candidates}} \left( \text{Weight}(m), \text{PatternLength}(m) \right) $$

### Decision Flowchart

```mermaid
flowchart TD
    Start(["Start MIME Resolution"]) --> Collect["Gather all candidate MIME types from Action results"]
    Collect --> CheckEmpty{"Candidates Empty?"}

    CheckEmpty -- Yes --> Fallback["Use Probed / Default MIME (e.g. application/octet-stream)"]
    CheckEmpty -- No --> SortMimes["Sort Candidates against MimeWeight Rules in Descending Priority"]

    Fallback --> SetMime
    SortMimes --> SetMime["Set Primary result.mimetype = candidates.first()"]

    SetMime --> PronomCheck{"PRONOM candidates present?"}
    PronomCheck -- Yes --> SetPronom["Set Primary result.pronom = pronoms.first()"]
    PronomCheck -- No --> TaxonomySplit
    SetPronom --> TaxonomySplit

    TaxonomySplit["Split MIME into (Type, Subtype)<br/>e.g. 'application/pdf' -> type='application', subtype='pdf'"]
    TaxonomySplit --> End(["Return Normalized ResultV2"])
```

---

## Class & Interface Hierarchy

```mermaid
classDiagram
    class Action {
        <<interface>>
        +stream(InputStream, String, String) ResultV2
        +doV2(Path) ResultV2
        +canHandle(String, String) boolean
        +getName() String
        +getCaps() Set~ActionCapability~
        +getWeight() int
    }

    class ActionDispatcher {
        -Map~String, Action~ actions
        -List~MimeWeight~ mimeRelevance
        +registerAction(Action)
        +stream(InputStream, List~String~, List~String~) ResultV2
        +doV2(Path, List~String~, List~String~) ResultV2
        -resolveMimeAndPronom(ResultV2, String)
    }

    class StreamMultiplexer {
        -List~PipedOutputStream~ outputs
        -List~PipedInputStream~ inputs
        +createSubscribers(int) List~InputStream~
        +pump(InputStream) long
        +close()
    }

    class ChecksumAction {
        -List~String~ algorithms
    }
    class DroidAction {
        -BinarySignatureIdentifier signatureIdentifier
        -Detector fallbackDetector
    }
    class TikaAction {
        -Parser parser
        -Duration timeout
    }
    class XmlAction {
        -Map~String, XmlFormatConfig~ formats
    }
    class JsonAction {
        -Map~String, JsonFormatConfig~ formats
    }
    class ClamavAction {
        -String host
        -int port
    }
    class FfprobeAction {
        -String ffprobePath
    }
    class IdentifyAction {
        -String identifyPath
    }
    class NsrlAction {
        -Map~String, Map~ nsrlDatabase
    }
    class YaraAction {
        -String yaraExecutable
        -String rulesPath
    }
    class ExternalAction {
        -String url
        -CallType callType
    }

    Action <|.. ChecksumAction
    Action <|.. DroidAction
    Action <|.. TikaAction
    Action <|.. XmlAction
    Action <|.. JsonAction
    Action <|.. ClamavAction
    Action <|.. FfprobeAction
    Action <|.. IdentifyAction
    Action <|.. NsrlAction
    Action <|.. YaraAction
    Action <|.. ExternalAction

    ActionDispatcher o-- Action
    ActionDispatcher ..> StreamMultiplexer
```

---

## Error Handling & Fault Tolerance

- **Isolated Action Execution**: Exceptions occurring inside an individual action's Virtual Thread are caught, converted to error messages in `ResultV2.addError(actionName, message)`, and logged without terminating other executing actions.
- **Socket & Process Timeouts**: Network connections (ClamAV daemon, REST webhooks) and external processes (FFprobe, ImageMagick, YARA) enforce strict timeouts configured via `Duration`. If exceeded, processes are destroyed forcibly and recorded as timeout errors.
- **Resource Cleanup**: All streams, subscriber pipes, socket connections, and process handles implement `AutoCloseable` or `try-with-resources` blocks to prevent resource leaks.
