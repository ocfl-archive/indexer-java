package org.objectspace.indexer.actions;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration descriptor for matching and identifying structured JSON formats.
 * <p>
 * Defines required mandatory fields and threshold counts of optional fields. When a JSON document
 * contains the matching keys, the configured MIME type, PRONOM PUID, type, and subtype are assigned.
 * </p>
 */
public class JsonFormatConfig {
    @JsonProperty("mandatoryfields")
    @JsonAlias({"MandatoryFields", "mandatoryFields"})
    private List<String> mandatoryFields = new ArrayList<>();

    @JsonProperty("optionalfields")
    @JsonAlias({"OptionalFields", "optionalFields"})
    private List<String> optionalFields = new ArrayList<>();

    @JsonProperty("numoptionals")
    @JsonAlias({"NumOptionals", "numOptionals"})
    private int numOptionals;

    @JsonProperty("pronom")
    @JsonAlias({"Pronom", "PRONOM"})
    private String pronom;

    @JsonProperty("mime")
    @JsonAlias({"Mime", "MIME"})
    private String mime;

    @JsonProperty("type")
    @JsonAlias({"Type", "TYPE"})
    private String type;

    @JsonProperty("subtype")
    @JsonAlias({"Subtype", "SUBTYPE"})
    private String subtype;

    public JsonFormatConfig() {
    }

    public JsonFormatConfig(List<String> mandatoryFields, List<String> optionalFields, int numOptionals, String pronom, String mime, String type, String subtype) {
        this.mandatoryFields = mandatoryFields != null ? mandatoryFields : new ArrayList<>();
        this.optionalFields = optionalFields != null ? optionalFields : new ArrayList<>();
        this.numOptionals = numOptionals;
        this.pronom = pronom;
        this.mime = mime;
        this.type = type;
        this.subtype = subtype;
    }

    public List<String> getMandatoryFields() {
        return mandatoryFields;
    }

    public void setMandatoryFields(List<String> mandatoryFields) {
        this.mandatoryFields = mandatoryFields != null ? mandatoryFields : new ArrayList<>();
    }

    public List<String> getOptionalFields() {
        return optionalFields;
    }

    public void setOptionalFields(List<String> optionalFields) {
        this.optionalFields = optionalFields != null ? optionalFields : new ArrayList<>();
    }

    public int getNumOptionals() {
        return numOptionals;
    }

    public void setNumOptionals(int numOptionals) {
        this.numOptionals = numOptionals;
    }

    public String getPronom() {
        return pronom;
    }

    public void setPronom(String pronom) {
        this.pronom = pronom;
    }

    public String getMime() {
        return mime;
    }

    public void setMime(String mime) {
        this.mime = mime;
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
}
