package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class XmlActionTest {

    @Test
    @DisplayName("Should detect METS XML format via root element and namespace attribute")
    void testMetsXmlDetection() throws Exception {
        String xmlContent = """
                <?xml version="1.0" encoding="UTF-8"?>
                <mets:mets xmlns:mets="http://www.loc.gov/METS/" OBJID="ark:/12345/6789">
                    <mets:metsHdr CREATEDATE="2026-12-15T12:00:00"/>
                </mets:mets>
                """;

        XmlFormatConfig metsConfig = new XmlFormatConfig(
                "mets:mets",
                true,
                Map.of("xmlns:mets", "^https?://www.loc.gov/METS/?$"),
                "metadata",
                "METS",
                "application/xml",
                "fmt/mets"
        );

        XmlAction action = new XmlAction("xml", Map.of("mets", metsConfig));
        ResultV2 result = action.stream(new ByteArrayInputStream(xmlContent.getBytes(StandardCharsets.UTF_8)), "mets.xml", "application/xml");

        assertThat(result.getType()).isEqualTo("metadata");
        assertThat(result.getSubtype()).isEqualTo("METS");
        assertThat(result.getPronom()).isEqualTo("fmt/mets");
        assertThat(result.getMimetype()).isEqualTo("application/xml");
        assertThat(result.getMetadata("xml", Object.class)).isPresent();
    }
}
