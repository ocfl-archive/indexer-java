package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * CIE xy chromaticity coordinates describing color quality and white points.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Chromaticity {
    @JsonProperty("x")
    private Double x;
    @JsonProperty("y")
    private Double y;

    public Chromaticity() {
    }

    public Chromaticity(Double x, Double y) {
        this.x = x;
        this.y = y;
    }

    public Double getX() {
        return x;
    }

    public void setX(Double x) {
        this.x = x;
    }

    public Double getY() {
        return y;
    }

    public void setY(Double y) {
        this.y = y;
    }
}
