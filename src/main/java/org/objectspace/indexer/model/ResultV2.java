package org.objectspace.indexer.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.*;

/**
 * Unified metadata and format identification output model for the Indexer engine.
 * <p>
 * Contains primary and candidate MIME types, PRONOM PUIDs, multi-algorithm cryptographic digests,
 * geometric image and video dimensions, duration, total byte size, nested action metadata structures,
 * type/subtype taxonomy classifications, and per-action error logs.
 * </p>
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ResultV2 {

    @JsonProperty("errors")
    private Map<String, String> errors = new LinkedHashMap<>();

    @JsonProperty("mimetype")
    private String mimetype;

    @JsonProperty("mimetypes")
    private List<String> mimetypes = new ArrayList<>();

    @JsonProperty("pronom")
    private String pronom;

    @JsonProperty("pronoms")
    private List<String> pronoms = new ArrayList<>();

    @JsonProperty("checksum")
    private Map<String, String> checksum = new LinkedHashMap<>();

    @JsonProperty("width")
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private long width;

    @JsonProperty("height")
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private long height;

    @JsonProperty("duration")
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private long duration;

    @JsonProperty("size")
    private long size;

    @JsonProperty("metadata")
    private Map<String, Object> metadata = new LinkedHashMap<>();

    @JsonProperty("type")
    private String type;

    @JsonProperty("subtype")
    private String subtype;

    public ResultV2() {
    }

    public static ResultV2 empty() {
        return new ResultV2();
    }

    /**
     * Merges another ResultV2 into this instance, copying all detected mime types,
     * pronoms, checksums, dimensions, errors, and metadata entries.
     */
    public synchronized void merge(ResultV2 r) {
        if (r == null) {
            return;
        }
        if (r.mimetypes != null && !r.mimetypes.isEmpty()) {
            Set<String> set = new TreeSet<>(this.mimetypes);
            set.addAll(r.mimetypes);
            this.mimetypes = new ArrayList<>(set);
        }
        if (r.pronoms != null && !r.pronoms.isEmpty()) {
            Set<String> set = new TreeSet<>(this.pronoms);
            set.addAll(r.pronoms);
            this.pronoms = new ArrayList<>(set);
        }
        if (r.checksum != null && !r.checksum.isEmpty()) {
            this.checksum.putAll(r.checksum);
        }
        if (r.mimetype != null && !r.mimetype.isBlank()) {
            this.mimetype = r.mimetype;
        }
        if (r.pronom != null && !r.pronom.isBlank()) {
            this.pronom = r.pronom;
        }
        if (r.width > this.width) {
            this.width = r.width;
        }
        if (r.height > this.height) {
            this.height = r.height;
        }
        if (r.duration > this.duration) {
            this.duration = r.duration;
        }
        if (r.size > this.size) {
            this.size = r.size;
        }
        if (r.metadata != null && !r.metadata.isEmpty()) {
            this.metadata.putAll(r.metadata);
        }
        if (r.errors != null && !r.errors.isEmpty()) {
            this.errors.putAll(r.errors);
        }
        if (r.type != null && !r.type.isBlank()) {
            this.type = r.type;
            this.subtype = r.subtype;
        }
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> getMetadata(String key, Class<T> targetClass) {
        if (metadata == null || key == null || !metadata.containsKey(key)) {
            return Optional.empty();
        }
        Object val = metadata.get(key);
        if (val == null) {
            return Optional.empty();
        }
        if (targetClass.isInstance(val)) {
            return Optional.of((T) val);
        }
        return Optional.empty();
    }

    public void setMetadata(String key, Object val) {
        if (this.metadata == null) {
            this.metadata = new LinkedHashMap<>();
        }
        this.metadata.put(key, val);
    }

    public void addError(String actionName, String error) {
        if (this.errors == null) {
            this.errors = new LinkedHashMap<>();
        }
        this.errors.put(actionName, error);
    }

    public void addMimetype(String mime) {
        if (mime != null && !mime.isBlank() && !this.mimetypes.contains(mime)) {
            this.mimetypes.add(mime);
            Collections.sort(this.mimetypes);
        }
    }

    public void addPronom(String puid) {
        if (puid != null && !puid.isBlank() && !this.pronoms.contains(puid)) {
            this.pronoms.add(puid);
            Collections.sort(this.pronoms);
        }
    }

    public void addChecksum(String algorithm, String hexDigest) {
        if (this.checksum == null) {
            this.checksum = new LinkedHashMap<>();
        }
        this.checksum.put(algorithm, hexDigest);
    }

    // Getters and Setters

    public Map<String, String> getErrors() {
        return errors;
    }

    public void setErrors(Map<String, String> errors) {
        this.errors = errors != null ? new LinkedHashMap<>(errors) : new LinkedHashMap<>();
    }

    public String getMimetype() {
        return mimetype;
    }

    public void setMimetype(String mimetype) {
        this.mimetype = mimetype;
    }

    public List<String> getMimetypes() {
        return mimetypes;
    }

    public void setMimetypes(List<String> mimetypes) {
        this.mimetypes = mimetypes != null ? new ArrayList<>(mimetypes) : new ArrayList<>();
    }

    public String getPronom() {
        return pronom;
    }

    public void setPronom(String pronom) {
        this.pronom = pronom;
    }

    public List<String> getPronoms() {
        return pronoms;
    }

    public void setPronoms(List<String> pronoms) {
        this.pronoms = pronoms != null ? new ArrayList<>(pronoms) : new ArrayList<>();
    }

    public Map<String, String> getChecksum() {
        return checksum;
    }

    public void setChecksum(Map<String, String> checksum) {
        this.checksum = checksum != null ? new LinkedHashMap<>(checksum) : new LinkedHashMap<>();
    }

    public long getWidth() {
        return width;
    }

    public void setWidth(long width) {
        this.width = width;
    }

    public long getHeight() {
        return height;
    }

    public void setHeight(long height) {
        this.height = height;
    }

    public long getDuration() {
        return duration;
    }

    public void setDuration(long duration) {
        this.duration = duration;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata != null ? new LinkedHashMap<>(metadata) : new LinkedHashMap<>();
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSubtype() {
        return subtype;
    }

    public void setSubtype(String subtype) {
        this.subtype = subtype;
    }

    // Builder
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final ResultV2 instance = new ResultV2();

        public Builder mimetype(String mimetype) {
            instance.setMimetype(mimetype);
            return this;
        }

        public Builder mimetypes(List<String> mimetypes) {
            instance.setMimetypes(mimetypes);
            return this;
        }

        public Builder pronom(String pronom) {
            instance.setPronom(pronom);
            return this;
        }

        public Builder pronoms(List<String> pronoms) {
            instance.setPronoms(pronoms);
            return this;
        }

        public Builder checksum(Map<String, String> checksum) {
            instance.setChecksum(checksum);
            return this;
        }

        public Builder width(long width) {
            instance.setWidth(width);
            return this;
        }

        public Builder height(long height) {
            instance.setHeight(height);
            return this;
        }

        public Builder duration(long duration) {
            instance.setDuration(duration);
            return this;
        }

        public Builder size(long size) {
            instance.setSize(size);
            return this;
        }

        public Builder metadata(Map<String, Object> metadata) {
            instance.setMetadata(metadata);
            return this;
        }

        public Builder type(String type) {
            instance.setType(type);
            return this;
        }

        public Builder subtype(String subtype) {
            instance.setSubtype(subtype);
            return this;
        }

        public Builder errors(Map<String, String> errors) {
            instance.setErrors(errors);
            return this;
        }

        public ResultV2 build() {
            return instance;
        }
    }
}
