package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * Detailed image metadata model representing an individual image frame or layer
 * extracted via ImageMagick identify.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MagickImage {
    @JsonProperty("name")
    private String name;
    @JsonProperty("baseName")
    private String baseName;
    @JsonProperty("permissions")
    private Integer permissions;
    @JsonProperty("format")
    private String format;
    @JsonProperty("formatDescription")
    private String formatDescription;
    @JsonProperty("mimeType")
    private String mimeType;
    @JsonProperty("class")
    private String imageClass;
    @JsonProperty("geometry")
    private Geometry geometry;
    @JsonProperty("resolution")
    private Size resolution;
    @JsonProperty("printSize")
    private Size printSize;
    @JsonProperty("units")
    private String units;
    @JsonProperty("type")
    private String type;
    @JsonProperty("baseType")
    private String baseType;
    @JsonProperty("endianness")
    private String endianness;
    @JsonProperty("colorspace")
    private String colorspace;
    @JsonProperty("depth")
    private Integer depth;
    @JsonProperty("baseDepth")
    private Integer baseDepth;
    @JsonProperty("channelDepth")
    private Map<String, Integer> channelDepth;
    @JsonProperty("pixels")
    private Integer pixels;
    @JsonProperty("imageStatistics")
    private Map<String, Statistics> imageStatistics;
    @JsonProperty("channelStatistics")
    private Map<String, Statistics> channelStatistics;
    @JsonProperty("renderingIntent")
    private String renderingIntent;
    @JsonProperty("gamma")
    private Double gamma;
    @JsonProperty("chromaticity")
    private Map<String, Chromaticity> chromaticity;
    @JsonProperty("matteColor")
    private String matteColor;
    @JsonProperty("backgroundColor")
    private String backgroundColor;
    @JsonProperty("borderColor")
    private String borderColor;
    @JsonProperty("transparentColor")
    private String transparentColor;
    @JsonProperty("interlace")
    private String interlace;
    @JsonProperty("intensity")
    private String intensity;
    @JsonProperty("compose")
    private String compose;
    @JsonProperty("pageGeometry")
    private Geometry pageGeometry;
    @JsonProperty("dispose")
    private String dispose;
    @JsonProperty("iterations")
    private Integer iterations;
    @JsonProperty("compression")
    private String compression;
    @JsonProperty("quality")
    private Double quality;
    @JsonProperty("orientation")
    private String orientation;
    @JsonProperty("properties")
    private Map<String, Object> properties;
    @JsonProperty("artifacts")
    private Map<String, Object> artifacts;
    @JsonProperty("profiles")
    private Map<String, Object> profiles;
    @JsonProperty("tainted")
    private Boolean tainted;
    @JsonProperty("filesize")
    private String filesize;
    @JsonProperty("numberPixels")
    private String numberPixels;
    @JsonProperty("pixelsPerSecond")
    private String pixelsPerSecond;
    @JsonProperty("userTime")
    private String userTime;
    @JsonProperty("elapsedTime")
    private String elapsedTime;
    @JsonProperty("version")
    private String version;

    public MagickImage() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getBaseName() {
        return baseName;
    }

    public void setBaseName(String baseName) {
        this.baseName = baseName;
    }

    public Integer getPermissions() {
        return permissions;
    }

    public void setPermissions(Integer permissions) {
        this.permissions = permissions;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public String getFormatDescription() {
        return formatDescription;
    }

    public void setFormatDescription(String formatDescription) {
        this.formatDescription = formatDescription;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public String getImageClass() {
        return imageClass;
    }

    public void setImageClass(String imageClass) {
        this.imageClass = imageClass;
    }

    public Geometry getGeometry() {
        return geometry;
    }

    public void setGeometry(Geometry geometry) {
        this.geometry = geometry;
    }

    public Size getResolution() {
        return resolution;
    }

    public void setResolution(Size resolution) {
        this.resolution = resolution;
    }

    public Size getPrintSize() {
        return printSize;
    }

    public void setPrintSize(Size printSize) {
        this.printSize = printSize;
    }

    public String getUnits() {
        return units;
    }

    public void setUnits(String units) {
        this.units = units;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getBaseType() {
        return baseType;
    }

    public void setBaseType(String baseType) {
        this.baseType = baseType;
    }

    public String getEndianness() {
        return endianness;
    }

    public void setEndianness(String endianness) {
        this.endianness = endianness;
    }

    public String getColorspace() {
        return colorspace;
    }

    public void setColorspace(String colorspace) {
        this.colorspace = colorspace;
    }

    public Integer getDepth() {
        return depth;
    }

    public void setDepth(Integer depth) {
        this.depth = depth;
    }

    public Integer getBaseDepth() {
        return baseDepth;
    }

    public void setBaseDepth(Integer baseDepth) {
        this.baseDepth = baseDepth;
    }

    public Map<String, Integer> getChannelDepth() {
        return channelDepth;
    }

    public void setChannelDepth(Map<String, Integer> channelDepth) {
        this.channelDepth = channelDepth;
    }

    public Integer getPixels() {
        return pixels;
    }

    public void setPixels(Integer pixels) {
        this.pixels = pixels;
    }

    public Map<String, Statistics> getImageStatistics() {
        return imageStatistics;
    }

    public void setImageStatistics(Map<String, Statistics> imageStatistics) {
        this.imageStatistics = imageStatistics;
    }

    public Map<String, Statistics> getChannelStatistics() {
        return channelStatistics;
    }

    public void setChannelStatistics(Map<String, Statistics> channelStatistics) {
        this.channelStatistics = channelStatistics;
    }

    public String getRenderingIntent() {
        return renderingIntent;
    }

    public void setRenderingIntent(String renderingIntent) {
        this.renderingIntent = renderingIntent;
    }

    public Double getGamma() {
        return gamma;
    }

    public void setGamma(Double gamma) {
        this.gamma = gamma;
    }

    public Map<String, Chromaticity> getChromaticity() {
        return chromaticity;
    }

    public void setChromaticity(Map<String, Chromaticity> chromaticity) {
        this.chromaticity = chromaticity;
    }

    public String getMatteColor() {
        return matteColor;
    }

    public void setMatteColor(String matteColor) {
        this.matteColor = matteColor;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(String backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public String getBorderColor() {
        return borderColor;
    }

    public void setBorderColor(String borderColor) {
        this.borderColor = borderColor;
    }

    public String getTransparentColor() {
        return transparentColor;
    }

    public void setTransparentColor(String transparentColor) {
        this.transparentColor = transparentColor;
    }

    public String getInterlace() {
        return interlace;
    }

    public void setInterlace(String interlace) {
        this.interlace = interlace;
    }

    public String getIntensity() {
        return intensity;
    }

    public void setIntensity(String intensity) {
        this.intensity = intensity;
    }

    public String getCompose() {
        return compose;
    }

    public void setCompose(String compose) {
        this.compose = compose;
    }

    public Geometry getPageGeometry() {
        return pageGeometry;
    }

    public void setPageGeometry(Geometry pageGeometry) {
        this.pageGeometry = pageGeometry;
    }

    public String getDispose() {
        return dispose;
    }

    public void setDispose(String dispose) {
        this.dispose = dispose;
    }

    public Integer getIterations() {
        return iterations;
    }

    public void setIterations(Integer iterations) {
        this.iterations = iterations;
    }

    public String getCompression() {
        return compression;
    }

    public void setCompression(String compression) {
        this.compression = compression;
    }

    public Double getQuality() {
        return quality;
    }

    public void setQuality(Double quality) {
        this.quality = quality;
    }

    public String getOrientation() {
        return orientation;
    }

    public void setOrientation(String orientation) {
        this.orientation = orientation;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }

    public void setProperties(Map<String, Object> properties) {
        this.properties = properties;
    }

    public Map<String, Object> getArtifacts() {
        return artifacts;
    }

    public void setArtifacts(Map<String, Object> artifacts) {
        this.artifacts = artifacts;
    }

    public Map<String, Object> getProfiles() {
        return profiles;
    }

    public void setProfiles(Map<String, Object> profiles) {
        this.profiles = profiles;
    }

    public Boolean getTainted() {
        return tainted;
    }

    public void setTainted(Boolean tainted) {
        this.tainted = tainted;
    }

    public String getFilesize() {
        return filesize;
    }

    public void setFilesize(String filesize) {
        this.filesize = filesize;
    }

    public String getNumberPixels() {
        return numberPixels;
    }

    public void setNumberPixels(String numberPixels) {
        this.numberPixels = numberPixels;
    }

    public String getPixelsPerSecond() {
        return pixelsPerSecond;
    }

    public void setPixelsPerSecond(String pixelsPerSecond) {
        this.pixelsPerSecond = pixelsPerSecond;
    }

    public String getUserTime() {
        return userTime;
    }

    public void setUserTime(String userTime) {
        this.userTime = userTime;
    }

    public String getElapsedTime() {
        return elapsedTime;
    }

    public void setElapsedTime(String elapsedTime) {
        this.elapsedTime = elapsedTime;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }
}
