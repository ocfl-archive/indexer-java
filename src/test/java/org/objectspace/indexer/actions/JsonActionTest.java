package org.objectspace.indexer.actions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectspace.indexer.model.ResultV2;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonActionTest {

    @Test
    @DisplayName("Should detect JSON schema based on mandatory and optional fields")
    void testJsonSchemaDetection() throws Exception {
        String jsonPayload = """
                {
                    "@context": "https://schema.org",
                    "@type": "Person",
                    "name": "John Doe",
                    "birthDate": "1980-01-01"
                }
                """;

        JsonFormatConfig schemaOrgConfig = new JsonFormatConfig(
                List.of("@context", "@type"),
                List.of("name", "birthdate", "description"),
                1,
                "fmt/json-ld",
                "application/ld+json",
                "metadata",
                "SCHEMA_ORG"
        );

        JsonAction action = new JsonAction("json", Map.of("schemaOrg", schemaOrgConfig));
        ResultV2 result = action.stream(new ByteArrayInputStream(jsonPayload.getBytes(StandardCharsets.UTF_8)), "person.json", "application/json");

        assertThat(result.getType()).isEqualTo("metadata");
        assertThat(result.getSubtype()).isEqualTo("SCHEMA_ORG");
        assertThat(result.getPronom()).isEqualTo("fmt/json-ld");
        assertThat(result.getMimetype()).isEqualTo("application/ld+json");
    }
}
