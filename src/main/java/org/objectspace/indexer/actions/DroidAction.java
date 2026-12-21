package org.objectspace.indexer.actions;

import org.apache.tika.Tika;
import org.apache.tika.config.TikaConfig;
import org.apache.tika.detect.DefaultDetector;
import org.apache.tika.detect.Detector;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.mime.MediaType;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypes;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.objectspace.indexer.model.TypeSubtype;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import uk.gov.nationalarchives.droid.core.BinarySignatureIdentifier;
import uk.gov.nationalarchives.droid.core.SignatureParseException;
import uk.gov.nationalarchives.droid.core.interfaces.IdentificationRequest;
import uk.gov.nationalarchives.droid.core.interfaces.IdentificationResult;
import uk.gov.nationalarchives.droid.core.interfaces.IdentificationResultCollection;
import uk.gov.nationalarchives.droid.core.interfaces.RequestIdentifier;
import uk.gov.nationalarchives.droid.core.interfaces.resource.FileSystemIdentificationRequest;
import uk.gov.nationalarchives.droid.core.interfaces.resource.RequestMetaData;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Implements PRONOM file format identification directly in Java memory,
 * fully compatible with Siegfried/DROID signature files and PRONOM PUID taxonomies.
 * <p>
 * Evaluates binary file signatures against PRONOM DROID signature definitions (`DROID_SignatureFile_*.xml`),
 * maps identified PUIDs to authoritative MIME types via custom mappings, and provides fallback identification
 * via Apache Tika detection when binary signatures are absent.
 * </p>
 */
public class DroidAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(DroidAction.class);

    private final String name;
    private final Map<String, String> mimeMap = new LinkedHashMap<>();
    private final Map<String, TypeSubtype> typeMap = new LinkedHashMap<>();
    private final int weight;
    private final BinarySignatureIdentifier signatureIdentifier;
    private final Detector fallbackDetector;
    private final MimeTypes tikaMimeTypes;

    /**
     * Constructs a DroidAction with standard priority weight (10).
     *
     * @param name          action identifier name (e.g. "siegfried" or "droid")
     * @param signatureFile path to the DROID XML signature file
     * @param mimeMap       custom PUID-to-MIME overrides
     * @param typeMap       custom PUID-to-(Type, Subtype) overrides
     */
    public DroidAction(String name, String signatureFile, Map<String, String> mimeMap, Map<String, TypeSubtype> typeMap) {
        this(name, signatureFile, mimeMap, typeMap, 10);
    }

    /**
     * Constructs a DroidAction with custom priority weight.
     *
     * @param name          action identifier name
     * @param signatureFile path to the DROID XML signature file
     * @param mimeMap       custom PUID-to-MIME overrides
     * @param typeMap       custom PUID-to-(Type, Subtype) overrides
     * @param weight        execution priority weight
     */
    public DroidAction(String name, String signatureFile, Map<String, String> mimeMap, Map<String, TypeSubtype> typeMap, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "siegfried";
        this.weight = weight;
        if (mimeMap != null) {
            this.mimeMap.putAll(mimeMap);
        }
        if (typeMap != null) {
            this.typeMap.putAll(typeMap);
        }

        BinarySignatureIdentifier bsi = null;
        if (signatureFile != null && !signatureFile.isBlank()) {
            try {
                Path sigPath = Path.of(signatureFile);
                if (Files.exists(sigPath)) {
                    bsi = new BinarySignatureIdentifier();
                    bsi.setSignatureFile(sigPath.toAbsolutePath().toString());
                    bsi.init();
                }
            } catch (SignatureParseException e) {
                log.warn("Failed to load DROID signature file {}: {}", signatureFile, e.getMessage());
            }
        }
        this.signatureIdentifier = bsi;

        TikaConfig config = TikaConfig.getDefaultConfig();
        this.fallbackDetector = config.getDetector();
        this.tikaMimeTypes = config.getMimeRepository();
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        ResultV2 result = ResultV2.empty();
        byte[] headerBytes = input.readNBytes(64 * 1024);

        String identifiedMime = null;
        String identifiedPuid = null;
        String formatName = null;

        // Try DROID native binary signature identification if initialized
        if (signatureIdentifier != null && headerBytes.length > 0) {
            try {
                Path tempFile = Files.createTempFile("droid-stream-", ".bin");
                try {
                    Files.write(tempFile, headerBytes);
                    RequestMetaData metaData = new RequestMetaData((long) headerBytes.length, System.currentTimeMillis(), filename);
                    RequestIdentifier reqId = new RequestIdentifier(tempFile.toUri());
                    FileSystemIdentificationRequest req = new FileSystemIdentificationRequest(metaData, reqId);
                    req.open(tempFile);
                    IdentificationResultCollection results = signatureIdentifier.matchBinarySignatures(req);
                    if (results != null && results.getResults() != null && !results.getResults().isEmpty()) {
                        IdentificationResult top = results.getResults().getFirst();
                        identifiedPuid = top.getPuid();
                        identifiedMime = top.getMimeType();
                        formatName = top.getName();
                    }
                } finally {
                    try {
                        Files.deleteIfExists(tempFile);
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception e) {
                log.debug("DROID stream matching exception: {}", e.getMessage());
            }
        }

        // Tika PRONOM / magic byte fallback
        if (identifiedMime == null || identifiedPuid == null) {
            Metadata meta = new Metadata();
            if (filename != null) {
                meta.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
            }
            try (InputStream bis = new ByteArrayInputStream(headerBytes);
                 TikaInputStream tis = TikaInputStream.get(bis)) {
                MediaType mediaType = fallbackDetector.detect(tis, meta);
                if (mediaType != null) {
                    identifiedMime = mediaType.getBaseType().toString();
                    try {
                        MimeType mt = tikaMimeTypes.forName(identifiedMime);
                        if (mt != null && mt.getUniformTypeIdentifier() != null) {
                            identifiedPuid = mt.getUniformTypeIdentifier();
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        if (identifiedPuid != null && !identifiedPuid.isBlank()) {
            result.addPronom(identifiedPuid);
            result.setPronom(identifiedPuid);

            if (typeMap.containsKey(identifiedPuid)) {
                TypeSubtype ts = typeMap.get(identifiedPuid);
                result.setType(ts.type());
                result.setSubtype(ts.subtype());
            }

            if (mimeMap.containsKey(identifiedPuid)) {
                String mappedMime = mimeMap.get(identifiedPuid);
                if (mappedMime != null && !mappedMime.isBlank()) {
                    result.addMimetype(mappedMime);
                    result.setMimetype(mappedMime);
                }
            }
        }

        if (identifiedMime != null && !identifiedMime.isBlank()) {
            result.addMimetype(identifiedMime);
            if (result.getMimetype() == null || result.getMimetype().isBlank()) {
                result.setMimetype(identifiedMime);
            }
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        if (identifiedPuid != null) metadata.put("puid", identifiedPuid);
        if (identifiedMime != null) metadata.put("mime", identifiedMime);
        if (formatName != null) metadata.put("formatName", formatName);
        result.setMetadata(getName(), metadata);

        return result;
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        if (signatureIdentifier != null) {
            try {
                RequestMetaData metaData = new RequestMetaData(Files.size(path), Files.getLastModifiedTime(path).toMillis(), path.getFileName().toString());
                RequestIdentifier reqId = new RequestIdentifier(path.toUri());
                FileSystemIdentificationRequest req = new FileSystemIdentificationRequest(metaData, reqId);
                req.open(path);
                IdentificationResultCollection results = signatureIdentifier.matchBinarySignatures(req);
                if (results != null && results.getResults() != null && !results.getResults().isEmpty()) {
                    IdentificationResult top = results.getResults().getFirst();
                    ResultV2 result = ResultV2.empty();
                    String puid = top.getPuid();
                    String mime = top.getMimeType();

                    if (puid != null && !puid.isBlank()) {
                        result.addPronom(puid);
                        result.setPronom(puid);
                        if (typeMap.containsKey(puid)) {
                            result.setType(typeMap.get(puid).type());
                            result.setSubtype(typeMap.get(puid).subtype());
                        }
                        if (mimeMap.containsKey(puid)) {
                            mime = mimeMap.get(puid);
                        }
                    }
                    if (mime != null && !mime.isBlank()) {
                        result.addMimetype(mime);
                        result.setMimetype(mime);
                    }
                    Map<String, Object> meta = new LinkedHashMap<>();
                    meta.put("puid", puid);
                    meta.put("mime", mime);
                    meta.put("formatName", top.getName());
                    result.setMetadata(getName(), meta);
                    return result;
                }
            } catch (Exception e) {
                log.debug("DROID path matching fallback: {}", e.getMessage());
            }
        }

        try (InputStream in = Files.newInputStream(path)) {
            return stream(in, path.getFileName().toString(), Files.probeContentType(path));
        }
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        return true;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ActionCapability> getCaps() {
        return Collections.unmodifiableSet(EnumSet.of(ActionCapability.ACTSTREAM, ActionCapability.ACTFILE, ActionCapability.ACTHEAD));
    }

    @Override
    public int getWeight() {
        return weight;
    }
}
