package com.jalkrantikus.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;
import org.springdoc.core.models.GroupedOpenApi;

class OpenApiConfigTest {
    private final OpenApiConfig config = new OpenApiConfig();

    @Test
    void configuresApiMetadataAndBearerAuthentication() {
        OpenAPI openApi = config.api();

        assertThat(openApi.getInfo().getTitle()).isEqualTo("Jalkrantikus API");
        assertThat(openApi.getInfo().getVersion()).isEqualTo("v1");
        assertThat(openApi.getComponents().getSecuritySchemes())
                .containsKey("bearerAuth");
        assertThat(openApi.getComponents().getSecuritySchemes().get("bearerAuth").getType())
                .isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(openApi.getComponents().getSecuritySchemes().get("bearerAuth").getScheme())
                .isEqualTo("bearer");
    }

    @Test
    void limitsPublishedDocumentationToApiEndpoints() {
        GroupedOpenApi group = config.publicApi();

        assertThat(group.getGroup()).isEqualTo("jalkrantikus-api");
        assertThat(group.getPathsToMatch()).containsExactly("/api/**");
    }
}
