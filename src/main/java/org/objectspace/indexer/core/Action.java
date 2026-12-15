package org.objectspace.indexer.core;

import org.objectspace.indexer.model.ResultV2;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Set;

/**
 * Action represents an identification or metadata extraction component in the indexer pipeline.
 */
public interface Action {

    /**
     * Executes analysis on an InputStream data stream.
     *
     * @param input       data stream
     * @param filename    optional original filename
     * @param contentType optional content type hint
     * @return ResultV2 containing identified formats and metadata
     * @throws Exception on processing failure
     */
    ResultV2 stream(InputStream input, String filename, String contentType) throws Exception;

    /**
     * Executes analysis on a local file on disk using Java NIO.2 Path.
     *
     * @param path local file system path
     * @return ResultV2 containing identified formats and metadata
     * @throws Exception on processing failure
     */
    ResultV2 doV2(Path path) throws Exception;

    /**
     * Checks if this action can process the given content type or file name.
     *
     * @param contentType MIME type candidate or hint
     * @param filename    original file name or path
     * @return true if this action can handle the target
     */
    boolean canHandle(String contentType, String filename);

    /**
     * Returns the unique name of the action.
     */
    String getName();

    /**
     * Returns the set of ActionCapability flags supported by this action.
     */
    Set<ActionCapability> getCaps();

    /**
     * Returns the priority weight of the action during sorting and execution.
     */
    int getWeight();
}
