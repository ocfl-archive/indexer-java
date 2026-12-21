package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Aggregated ImageMagick output containing the primary image metadata and all sub-frame geometries.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FullMagickResult {
    @JsonProperty("magick")
    private MagickResult magick;
    @JsonProperty("frames")
    private List<Geometry> frames;

    public FullMagickResult() {
    }

    public FullMagickResult(MagickResult magick, List<Geometry> frames) {
        this.magick = magick;
        this.frames = frames;
    }

    public MagickResult getMagick() {
        return magick;
    }

    public void setMagick(MagickResult magick) {
        this.magick = magick;
    }

    public List<Geometry> getFrames() {
        return frames;
    }

    public void setFrames(List<Geometry> frames) {
        this.frames = frames;
    }
}
