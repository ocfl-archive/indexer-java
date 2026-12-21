package org.objectspace.indexer.config;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.objectspace.indexer.actions.JsonFormatConfig;
import org.objectspace.indexer.actions.XmlFormatConfig;
import org.objectspace.indexer.model.TypeSubtype;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;

/**
 * Root configuration model for the Indexer application.
 * <p>
 * Supports serialization and deserialization across TOML, YAML, and JSON format variants,
 * with case-insensitive property aliases and Go-style duration parsing.
 * Contains configuration sections for header probing, MIME relevance ranking, format extractors
 * (XML, JSON), external analyzers (Siegfried/DROID, Apache Tika, FFprobe, ImageMagick, ClamAV, NSRL, Yara),
 * custom webhook endpoints, and virtual file mapping paths.
 * </p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class IndexerConfig {

    @JsonProperty("headersize")
    private long headerSize = 100000;

    @JsonProperty("headertimeout")
    @JsonDeserialize(using = GoDurationDeserializer.class)
    private Duration headerTimeout = Duration.ofSeconds(100);

    @JsonProperty("forcedownload")
    private String forceDownload = "^image/.*$";

    @JsonProperty("maxdownloadsize")
    private long maxDownloadSize = 4294967295L;

    @JsonProperty("tempDir")
    @JsonAlias({"tempdir", "TempDir"})
    private Path tempDir;

    @JsonProperty("Indexer")
    @JsonAlias({"indexer"})
    private IndexerSection indexer = new IndexerSection();

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IndexerSection {
        @JsonProperty("MimeRelevance")
        @JsonAlias({"mimerelevance", "mimeRelevance"})
        private Map<String, MimeRelevanceItem> mimeRelevance = new LinkedHashMap<>();

        @JsonProperty("XML")
        @JsonAlias({"xml", "Xml"})
        private XmlSection xml = new XmlSection();

        @JsonProperty("JSON")
        @JsonAlias({"json", "Json"})
        private JsonSection json = new JsonSection();

        @JsonProperty("Siegfried")
        @JsonAlias({"siegfried", "DROID", "droid", "Droid"})
        private SiegfriedSection siegfried = new SiegfriedSection();

        @JsonProperty("Tika")
        @JsonAlias({"tika"})
        private TikaSection tika = new TikaSection();

        @JsonProperty("FFMPEG")
        @JsonAlias({"ffmpeg", "Ffmpeg"})
        private FfmpegSection ffmpeg = new FfmpegSection();

        @JsonProperty("ImageMagick")
        @JsonAlias({"imagemagick", "Imagemagick"})
        private ImageMagickSection imageMagick = new ImageMagickSection();

        @JsonProperty("clamav")
        @JsonAlias({"Clamav", "ClamAV"})
        private ClamavSection clamav = new ClamavSection();

        @JsonProperty("nsrl")
        @JsonAlias({"Nsrl", "NSRL"})
        private NsrlSection nsrl = new NsrlSection();

        @JsonProperty("External")
        @JsonAlias({"external"})
        private List<ExternalItem> external = new ArrayList<>();

        @JsonProperty("YaraX")
        @JsonAlias({"yarax", "Yara", "yara"})
        private YaraXSection yaraX = new YaraXSection();

        @JsonProperty("FileMap")
        @JsonAlias({"filemap", "fileMap"})
        private List<FileMapItem> fileMap = new ArrayList<>();

        public Map<String, MimeRelevanceItem> getMimeRelevance() {
            return mimeRelevance;
        }

        public void setMimeRelevance(Map<String, MimeRelevanceItem> mimeRelevance) {
            this.mimeRelevance = mimeRelevance != null ? mimeRelevance : new LinkedHashMap<>();
        }

        public XmlSection getXml() {
            return xml;
        }

        public void setXml(XmlSection xml) {
            this.xml = xml != null ? xml : new XmlSection();
        }

        public JsonSection getJson() {
            return json;
        }

        public void setJson(JsonSection json) {
            this.json = json != null ? json : new JsonSection();
        }

        public SiegfriedSection getSiegfried() {
            return siegfried;
        }

        public void setSiegfried(SiegfriedSection siegfried) {
            this.siegfried = siegfried != null ? siegfried : new SiegfriedSection();
        }

        public TikaSection getTika() {
            return tika;
        }

        public void setTika(TikaSection tika) {
            this.tika = tika != null ? tika : new TikaSection();
        }

        public FfmpegSection getFfmpeg() {
            return ffmpeg;
        }

        public void setFfmpeg(FfmpegSection ffmpeg) {
            this.ffmpeg = ffmpeg != null ? ffmpeg : new FfmpegSection();
        }

        public ImageMagickSection getImageMagick() {
            return imageMagick;
        }

        public void setImageMagick(ImageMagickSection imageMagick) {
            this.imageMagick = imageMagick != null ? imageMagick : new ImageMagickSection();
        }

        public ClamavSection getClamav() {
            return clamav;
        }

        public void setClamav(ClamavSection clamav) {
            this.clamav = clamav != null ? clamav : new ClamavSection();
        }

        public NsrlSection getNsrl() {
            return nsrl;
        }

        public void setNsrl(NsrlSection nsrl) {
            this.nsrl = nsrl != null ? nsrl : new NsrlSection();
        }

        public List<ExternalItem> getExternal() {
            return external;
        }

        public void setExternal(List<ExternalItem> external) {
            this.external = external != null ? external : new ArrayList<>();
        }

        public YaraXSection getYaraX() {
            return yaraX;
        }

        public void setYaraX(YaraXSection yaraX) {
            this.yaraX = yaraX != null ? yaraX : new YaraXSection();
        }

        public List<FileMapItem> getFileMap() {
            return fileMap;
        }

        public void setFileMap(List<FileMapItem> fileMap) {
            this.fileMap = fileMap != null ? fileMap : new ArrayList<>();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MimeRelevanceItem {
        @JsonProperty("regexp")
        private String regexp;
        @JsonProperty("weight")
        private int weight = 50;

        public String getRegexp() {
            return regexp;
        }

        public void setRegexp(String regexp) {
            this.regexp = regexp;
        }

        public int getWeight() {
            return weight;
        }

        public void setWeight(int weight) {
            this.weight = weight;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class XmlSection {
        @JsonProperty("Enabled")
        @JsonAlias({"enabled"})
        private boolean enabled = true;

        @JsonProperty("Format")
        @JsonAlias({"format"})
        private Map<String, XmlFormatConfig> format = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Map<String, XmlFormatConfig> getFormat() {
            return format;
        }

        public void setFormat(Map<String, XmlFormatConfig> format) {
            this.format = format != null ? format : new LinkedHashMap<>();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class JsonSection {
        @JsonProperty("Enabled")
        @JsonAlias({"enabled"})
        private boolean enabled = true;

        @JsonProperty("Format")
        @JsonAlias({"format"})
        private Map<String, JsonFormatConfig> format = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Map<String, JsonFormatConfig> getFormat() {
            return format;
        }

        public void setFormat(Map<String, JsonFormatConfig> format) {
            this.format = format != null ? format : new LinkedHashMap<>();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SiegfriedSection {
        @JsonProperty("enabled")
        private boolean enabled = true;

        @JsonProperty("signaturefile")
        @JsonAlias({"signatureFile"})
        private String signatureFile;

        @JsonProperty("MimeMap")
        @JsonAlias({"mimemap", "mimeMap"})
        private Map<String, String> mimeMap = new LinkedHashMap<>();

        @JsonProperty("TypeMap")
        @JsonAlias({"typemap", "typeMap"})
        private Map<String, TypeSubtype> typeMap = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getSignatureFile() {
            return signatureFile;
        }

        public void setSignatureFile(String signatureFile) {
            this.signatureFile = signatureFile;
        }

        public Map<String, String> getMimeMap() {
            return mimeMap;
        }

        public void setMimeMap(Map<String, String> mimeMap) {
            this.mimeMap = mimeMap != null ? mimeMap : new LinkedHashMap<>();
        }

        public Map<String, TypeSubtype> getTypeMap() {
            return typeMap;
        }

        public void setTypeMap(Map<String, TypeSubtype> typeMap) {
            this.typeMap = typeMap != null ? typeMap : new LinkedHashMap<>();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TikaSection {
        @JsonProperty("enabled")
        private boolean enabled = true;

        @JsonProperty("address")
        private String address;

        @JsonProperty("timeout")
        @JsonDeserialize(using = GoDurationDeserializer.class)
        private Duration timeout = Duration.ofSeconds(10);

        @JsonProperty("regexpMime")
        @JsonAlias({"regexpmime"})
        private String regexpMime;

        @JsonProperty("regexpMimeNot")
        @JsonAlias({"regexpmimenot"})
        private String regexpMimeNot;

        @JsonProperty("online")
        private boolean online = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getAddress() {
            return address;
        }

        public void setAddress(String address) {
            this.address = address;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public String getRegexpMime() {
            return regexpMime;
        }

        public void setRegexpMime(String regexpMime) {
            this.regexpMime = regexpMime;
        }

        public String getRegexpMimeNot() {
            return regexpMimeNot;
        }

        public void setRegexpMimeNot(String regexpMimeNot) {
            this.regexpMimeNot = regexpMimeNot;
        }

        public boolean isOnline() {
            return online;
        }

        public void setOnline(boolean online) {
            this.online = online;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FfmpegSection {
        @JsonProperty("enabled")
        private boolean enabled = true;

        @JsonProperty("ffprobe")
        private String ffprobe = "ffprobe";

        @JsonProperty("wsl")
        private boolean wsl = false;

        @JsonProperty("timeout")
        @JsonDeserialize(using = GoDurationDeserializer.class)
        private Duration timeout = Duration.ofSeconds(25);

        @JsonProperty("online")
        private boolean online = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getFfprobe() {
            return ffprobe;
        }

        public void setFfprobe(String ffprobe) {
            this.ffprobe = ffprobe;
        }

        public boolean isWsl() {
            return wsl;
        }

        public void setWsl(boolean wsl) {
            this.wsl = wsl;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public boolean isOnline() {
            return online;
        }

        public void setOnline(boolean online) {
            this.online = online;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ImageMagickSection {
        @JsonProperty("enabled")
        private boolean enabled = true;

        @JsonProperty("identify")
        private String identify = "magick identify";

        @JsonProperty("convert")
        private String convert = "magick";

        @JsonProperty("wsl")
        private boolean wsl = false;

        @JsonProperty("timeout")
        @JsonDeserialize(using = GoDurationDeserializer.class)
        private Duration timeout = Duration.ofSeconds(480);

        @JsonProperty("online")
        private boolean online = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getIdentify() {
            return identify;
        }

        public void setIdentify(String identify) {
            this.identify = identify;
        }

        public String getConvert() {
            return convert;
        }

        public void setConvert(String convert) {
            this.convert = convert;
        }

        public boolean isWsl() {
            return wsl;
        }

        public void setWsl(boolean wsl) {
            this.wsl = wsl;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public boolean isOnline() {
            return online;
        }

        public void setOnline(boolean online) {
            this.online = online;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ClamavSection {
        @JsonProperty("enabled")
        private boolean enabled = false;

        @JsonProperty("clamscan")
        private String clamscan;

        @JsonProperty("host")
        private String host = "127.0.0.1";

        @JsonProperty("port")
        private int port = 3310;

        @JsonProperty("wsl")
        private boolean wsl = false;

        @JsonProperty("timeout")
        @JsonDeserialize(using = GoDurationDeserializer.class)
        private Duration timeout = Duration.ofSeconds(15);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getClamscan() {
            return clamscan;
        }

        public void setClamscan(String clamscan) {
            this.clamscan = clamscan;
        }

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public boolean isWsl() {
            return wsl;
        }

        public void setWsl(boolean wsl) {
            this.wsl = wsl;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NsrlSection {
        @JsonProperty("enabled")
        private boolean enabled = false;

        @JsonProperty("badger")
        private String badger;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBadger() {
            return badger;
        }

        public void setBadger(String badger) {
            this.badger = badger;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ExternalItem {
        @JsonProperty("name")
        private String name;

        @JsonProperty("address")
        private String address;

        @JsonProperty("calltype")
        @JsonAlias({"callType"})
        private String callType = "EACTURL";

        @JsonProperty("mimetype")
        @JsonAlias({"mimeType"})
        private String mimeType;

        @JsonProperty("ActionCapabilities")
        @JsonAlias({"actioncapabilities", "actionCapabilities"})
        private List<String> actionCapabilities = new ArrayList<>();

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getAddress() {
            return address;
        }

        public void setAddress(String address) {
            this.address = address;
        }

        public String getCallType() {
            return callType;
        }

        public void setCallType(String callType) {
            this.callType = callType;
        }

        public String getMimeType() {
            return mimeType;
        }

        public void setMimeType(String mimeType) {
            this.mimeType = mimeType;
        }

        public List<String> getActionCapabilities() {
            return actionCapabilities;
        }

        public void setActionCapabilities(List<String> actionCapabilities) {
            this.actionCapabilities = actionCapabilities != null ? actionCapabilities : new ArrayList<>();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class YaraXSection {
        @JsonProperty("enabled")
        private boolean enabled = false;

        @JsonProperty("rulesfiles")
        @JsonAlias({"rulesFiles"})
        private List<String> rulesFiles = new ArrayList<>();

        @JsonProperty("fastscan")
        private boolean fastScan = false;

        @JsonProperty("timeout")
        @JsonDeserialize(using = GoDurationDeserializer.class)
        private Duration timeout = Duration.ofSeconds(10);

        @JsonProperty("maxmatchesperpattern")
        private int maxMatchesPerPattern = 0;

        @JsonProperty("streamsize")
        private long streamSize = 67108864L;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public List<String> getRulesFiles() {
            return rulesFiles;
        }

        public void setRulesFiles(List<String> rulesFiles) {
            this.rulesFiles = rulesFiles != null ? rulesFiles : new ArrayList<>();
        }

        public boolean isFastScan() {
            return fastScan;
        }

        public void setFastScan(boolean fastScan) {
            this.fastScan = fastScan;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public int getMaxMatchesPerPattern() {
            return maxMatchesPerPattern;
        }

        public void setMaxMatchesPerPattern(int maxMatchesPerPattern) {
            this.maxMatchesPerPattern = maxMatchesPerPattern;
        }

        public long getStreamSize() {
            return streamSize;
        }

        public void setStreamSize(long streamSize) {
            this.streamSize = streamSize;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FileMapItem {
        @JsonProperty("alias")
        private String alias;

        @JsonProperty("folder")
        private String folder;

        public String getAlias() {
            return alias;
        }

        public void setAlias(String alias) {
            this.alias = alias;
        }

        public String getFolder() {
            return folder;
        }

        public void setFolder(String folder) {
            this.folder = folder;
        }
    }

    // Getters and Setters for top-level

    public long getHeaderSize() {
        return headerSize;
    }

    public void setHeaderSize(long headerSize) {
        this.headerSize = headerSize;
    }

    public Duration getHeaderTimeout() {
        return headerTimeout;
    }

    public void setHeaderTimeout(Duration headerTimeout) {
        this.headerTimeout = headerTimeout;
    }

    public String getForceDownload() {
        return forceDownload;
    }

    public void setForceDownload(String forceDownload) {
        this.forceDownload = forceDownload;
    }

    public long getMaxDownloadSize() {
        return maxDownloadSize;
    }

    public void setMaxDownloadSize(long maxDownloadSize) {
        this.maxDownloadSize = maxDownloadSize;
    }

    public Path getTempDir() {
        return tempDir;
    }

    public void setTempDir(Path tempDir) {
        this.tempDir = tempDir;
    }

    public IndexerSection getIndexer() {
        return indexer;
    }

    public void setIndexer(IndexerSection indexer) {
        this.indexer = indexer != null ? indexer : new IndexerSection();
    }
}
