package org.objectspace.indexer.actions;

import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Identifies XML metadata dialects and schemas (e.g. METS, ALTO, MarcXML, Dublin Core)
 * using high-performance streaming StAX parser inspection.
 * <p>
 * Matches root XML element names, namespaces, and attribute patterns without constructing full DOM trees in memory.
 * External entity resolution (XXE) and DTD processing are safely disabled.
 * </p>
 */
public class XmlAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(XmlAction.class);

    private final String name;
    private final Map<String, XmlFormatConfig> formats = new LinkedHashMap<>();
    private final Map<String, Map<String, Pattern>> compiledPatterns = new LinkedHashMap<>();
    private final int weight;

    /**
     * Constructs an XmlAction with standard priority weight (10).
     *
     * @param name    action identifier name (e.g. "xml")
     * @param formats map of format identifier name to {@link XmlFormatConfig} rules
     */
    public XmlAction(String name, Map<String, XmlFormatConfig> formats) {
        this(name, formats, 10);
    }

    /**
     * Constructs an XmlAction with custom priority weight.
     *
     * @param name    action identifier name
     * @param formats map of format identifier name to {@link XmlFormatConfig} rules
     * @param weight  execution priority weight
     */
    public XmlAction(String name, Map<String, XmlFormatConfig> formats, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "xml";
        this.weight = weight;
        if (formats != null) {
            for (Map.Entry<String, XmlFormatConfig> entry : formats.entrySet()) {
                String key = entry.getKey();
                XmlFormatConfig cfg = entry.getValue();
                if (cfg.getElement() == null || cfg.getElement().isBlank()) {
                    cfg.setElement(key.toLowerCase(Locale.ROOT));
                }
                this.formats.put(key, cfg);

                if (cfg.isRegexp() && cfg.getAttributes() != null) {
                    Map<String, Pattern> patternMap = new LinkedHashMap<>();
                    for (Map.Entry<String, String> attr : cfg.getAttributes().entrySet()) {
                        try {
                            patternMap.put(attr.getKey().toLowerCase(Locale.ROOT), Pattern.compile(attr.getValue()));
                        } catch (Exception e) {
                            log.warn("Invalid regex {} in xml format {}: {}", attr.getValue(), key, e.getMessage());
                        }
                    }
                    this.compiledPatterns.put(key, patternMap);
                }
            }
        }
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        ResultV2 result = ResultV2.empty();
        result.setMimetype("application/xml");
        result.addMimetype("application/xml");

        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);

        XMLStreamReader reader = null;
        try {
            reader = factory.createXMLStreamReader(input);
            boolean matched = false;

            while (reader.hasNext() && !matched) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String prefix = reader.getPrefix();
                    String localName = reader.getLocalName();
                    String qName = (prefix != null && !prefix.isBlank()) ? prefix + ":" + localName : localName;

                    Map<String, String> currentAttrs = new LinkedHashMap<>();
                    for (int i = 0; i < reader.getAttributeCount(); i++) {
                        String attrPrefix = reader.getAttributePrefix(i);
                        String attrLocal = reader.getAttributeLocalName(i);
                        String attrQName = (attrPrefix != null && !attrPrefix.isBlank()) ? attrPrefix + ":" + attrLocal : attrLocal;
                        currentAttrs.put(attrQName.toLowerCase(Locale.ROOT), reader.getAttributeValue(i));
                    }
                    for (int i = 0; i < reader.getNamespaceCount(); i++) {
                        String nsPrefix = reader.getNamespacePrefix(i);
                        String nsKey = (nsPrefix != null && !nsPrefix.isBlank()) ? "xmlns:" + nsPrefix : "xmlns";
                        currentAttrs.put(nsKey.toLowerCase(Locale.ROOT), reader.getNamespaceURI(i));
                    }

                    for (Map.Entry<String, XmlFormatConfig> formatEntry : formats.entrySet()) {
                        String formatKey = formatEntry.getKey();
                        XmlFormatConfig format = formatEntry.getValue();

                        boolean elementMatch = format.getElement().equalsIgnoreCase(qName)
                                || format.getElement().equalsIgnoreCase(localName);
                        if (!elementMatch) {
                            continue;
                        }

                        if (format.getAttributes() == null || format.getAttributes().isEmpty()) {
                            applyFormat(result, format, qName, "none");
                            matched = true;
                            break;
                        }

                        for (Map.Entry<String, String> reqAttr : format.getAttributes().entrySet()) {
                            String attrKey = reqAttr.getKey().toLowerCase(Locale.ROOT);
                            String reqVal = reqAttr.getValue();
                            String actualVal = currentAttrs.get(attrKey);

                            if (actualVal == null) {
                                continue;
                            }

                            boolean attrMatches;
                            if (format.isRegexp()) {
                                Pattern pat = compiledPatterns.getOrDefault(formatKey, Collections.emptyMap()).get(attrKey);
                                attrMatches = pat != null && pat.matcher(actualVal).find();
                            } else {
                                attrMatches = actualVal.equals(reqVal);
                            }

                            if (attrMatches) {
                                applyFormat(result, format, qName, attrKey + "=" + actualVal);
                                matched = true;
                                break;
                            }
                        }
                        if (matched) break;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("XML stream parse ended or interrupted: {}", e.getMessage());
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }

        return result;
    }

    private void applyFormat(ResultV2 result, XmlFormatConfig format, String element, String attribute) {
        if (format.getType() != null) result.setType(format.getType());
        if (format.getSubtype() != null) result.setSubtype(format.getSubtype());
        if (format.getMime() != null && !format.getMime().isBlank()) {
            result.addMimetype(format.getMime());
            result.setMimetype(format.getMime());
        }
        if (format.getPronom() != null && !format.getPronom().isBlank()) {
            result.addPronom(format.getPronom());
            result.setPronom(format.getPronom());
        }
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("element", element);
        meta.put("attribute", attribute);
        result.setMetadata(getName(), meta);
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        try (InputStream in = Files.newInputStream(path)) {
            return stream(in, path.getFileName().toString(), "application/xml");
        }
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".xml")) {
            return true;
        }
        if (contentType != null) {
            String lower = contentType.toLowerCase(Locale.ROOT);
            return lower.contains("xml") || lower.contains("text/plain");
        }
        return false;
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
