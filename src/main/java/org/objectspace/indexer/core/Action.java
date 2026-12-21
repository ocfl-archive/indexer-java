package org.objectspace.indexer.core;

import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Set;

/**
 * Represents an identification or metadata extraction component in the indexer pipeline.
 * <p>
 * Implementations of this interface can perform format identification (e.g., MIME detection, PRONOM PUID matching),
 * cryptographic checksum calculation, malware and antivirus scanning, technical metadata extraction (audio, video,
 * image properties), or invoke external webhooks and CLI tools.
 * </p>
 * <p>
 * Actions must be thread-safe as they may be invoked concurrently across multiple Virtual Threads.
 * </p>
 */
public interface Action {

    /**
     * Executes analysis on a streamed input data source.
     * <p>
     * When executed as part of a stream dispatch, each streaming action receives its own dedicated
     * piped input stream supplied by {@link StreamMultiplexer}. Actions reading the stream should
     * read until EOF or as much as required for identification/extraction.
     * </p>
     *
     * @param input       the data stream to analyze; must not be null
     * @param filename    optional original filename or URI used for format hints
     * @param contentType optional preliminary MIME type hint (e.g. from HTTP headers or magic bytes)
     * @return a {@link ResultV2} containing identified formats, metadata, checksums, and errors
     * @throws Exception if an unrecoverable I/O or processing error occurs during execution
     */
    ResultV2 stream(InputStream input, String filename, String contentType) throws Exception;

    /**
     * Executes analysis directly on a local file on disk using Java NIO.2 {@link Path}.
     * <p>
     * File-based actions are typically executed concurrently using Virtual Threads when processing
     * local file system artifacts.
     * </p>
     *
     * @param path the local file system path to analyze; must not be null and file must exist
     * @return a {@link ResultV2} containing identified formats, metadata, checksums, and errors
     * @throws Exception if an unrecoverable I/O or processing error occurs during file analysis
     */
    ResultV2 doV2(Path path) throws Exception;

    /**
     * Determines whether this action is capable of handling the specified content type or file name.
     * <p>
     * Used by the dispatcher to skip actions that are incompatible with candidate MIME types or file extensions.
     * </p>
     *
     * @param contentType candidate MIME type or hint (may be null)
     * @param filename    original file name or path (may be null)
     * @return {@code true} if this action can process the target; {@code false} otherwise
     */
    boolean canHandle(String contentType, String filename);

    /**
     * Returns the unique identifier name of the action (e.g. {@code "checksum"}, {@code "tika"}, {@code "siegfried"}).
     *
     * @return the unique action name
     */
    String getName();

    /**
     * Returns the set of {@link ActionCapability} flags supported by this action (e.g. streaming, file, header inspection).
     *
     * @return an unmodifiable set of supported action capabilities
     */
    Set<ActionCapability> getCaps();

    /**
     * Returns the priority weight of the action during sorting and execution ordering.
     * Lower values indicate higher execution priority.
     *
     * @return the integer priority weight
     */
    int getWeight();
}
