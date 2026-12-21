package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 2D size vector representation (x, y).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Size {
    @JsonProperty("x")
    private Double x;
    @JsonProperty("y")
    private Double y;

    public Size() {
    }

    public Size(Double x, Double y) {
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
