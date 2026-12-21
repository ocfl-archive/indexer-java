package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Root container object produced by ImageMagick {@code identify -format "%[json:]"} command.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MagickResult {
    @JsonProperty("version")
    private String version;
    @JsonProperty("image")
    private MagickImage image;

    public MagickResult() {
    }

    public MagickResult(String version, MagickImage image) {
        this.version = version;
        this.image = image;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public MagickImage getImage() {
        return image;
    }

    public void setImage(MagickImage image) {
        this.image = image;
    }
}
