package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 2D spatial dimensions and offset coordinates (width, height, x, y).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Geometry {
    @JsonProperty("width")
    private Double width;
    @JsonProperty("height")
    private Double height;
    @JsonProperty("x")
    private Double x;
    @JsonProperty("y")
    private Double y;

    public Geometry() {
    }

    public Geometry(Double width, Double height, Double x, Double y) {
        this.width = width;
        this.height = height;
        this.x = x;
        this.y = y;
    }

    public Double getWidth() {
        return width;
    }

    public void setWidth(Double width) {
        this.width = width;
    }

    public Double getHeight() {
        return height;
    }

    public void setHeight(Double height) {
        this.height = height;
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
