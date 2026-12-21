package org.objectspace.indexer.actions;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuration descriptor for matching and identifying structured XML documents and schemas.
 * <p>
 * Matches root element tags and attribute sets/namespaces (using exact strings or regular expressions).
 * When matched, applies the configured MIME type, PRONOM PUID, type, and subtype.
 * </p>
 */
public class XmlFormatConfig {
    @JsonProperty("element")
    @JsonAlias({"Element", "ELEMENT"})
    private String element;

    @JsonProperty("regexp")
    @JsonAlias({"Regexp", "REGEXP"})
    private boolean regexp;

    @JsonProperty("attributes")
    @JsonAlias({"Attributes", "ATTRIBUTES"})
    private Map<String, String> attributes = new LinkedHashMap<>();

    @JsonProperty("type")
    @JsonAlias({"Type", "TYPE"})
    private String type;

    @JsonProperty("subtype")
    @JsonAlias({"Subtype", "SUBTYPE"})
    private String subtype;

    @JsonProperty("mime")
    @JsonAlias({"Mime", "MIME"})
    private String mime;

    @JsonProperty("pronom")
    @JsonAlias({"Pronom", "PRONOM"})
    private String pronom;

    public XmlFormatConfig() {
    }

    public XmlFormatConfig(String element, boolean regexp, Map<String, String> attributes, String type, String subtype, String mime, String pronom) {
        this.element = element;
        this.regexp = regexp;
        this.attributes = attributes != null ? attributes : new LinkedHashMap<>();
        this.type = type;
        this.subtype = subtype;
        this.mime = mime;
        this.pronom = pronom;
    }

    public String getElement() {
        return element;
    }

    public void setElement(String element) {
        this.element = element;
    }

    public boolean isRegexp() {
        return regexp;
    }

    public void setRegexp(boolean regexp) {
        this.regexp = regexp;
    }

    public Map<String, String> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, String> attributes) {
        this.attributes = attributes != null ? attributes : new LinkedHashMap<>();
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

    public String getMime() {
        return mime;
    }

    public void setMime(String mime) {
        this.mime = mime;
    }

    public String getPronom() {
        return pronom;
    }

    public void setPronom(String pronom) {
        this.pronom = pronom;
    }
}
