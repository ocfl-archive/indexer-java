package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data record representing a high-level file type and specific subtype classification.
 *
 * @param type    broad categorization (e.g. "image", "audio", "video", "text", "archive")
 * @param subtype specific format specification (e.g. "jpeg", "mp4", "mets+xml", "pdf")
 */
public record TypeSubtype(
        @JsonProperty("type") @JsonAlias({"Type", "TYPE"}) String type,
        @JsonProperty("subtype") @JsonAlias({"Subtype", "SUBTYPE"}) String subtype
) {}
