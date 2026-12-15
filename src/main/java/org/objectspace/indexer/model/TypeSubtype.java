package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

public record TypeSubtype(
        @JsonProperty("type") @JsonAlias({"Type", "TYPE"}) String type,
        @JsonProperty("subtype") @JsonAlias({"Subtype", "SUBTYPE"}) String subtype
) {}
