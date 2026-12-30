package com.flowmatic.flowmatic_back.security;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.AgencyService;
import com.flowmatic.flowmatic_back.service.AuthService;
import com.flowmatic.flowmatic_back.service.CloudinaryService;
import com.flowmatic.flowmatic_back.service.ImageSearchService;
import com.flowmatic.flowmatic_back.service.PdfExtractionService;
import com.flowmatic.flowmatic_back.service.QuoteService;
import com.flowmatic.flowmatic_back.service.UserService;

/**
 * Real SecurityConfig + all real controllers + springdoc. A WebMvcTest slice does not load springdoc by itself,
 * so its auto-configurations are imported by hand (full context needs Postgres).
 */
@WebMvcTest
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class,
    com.flowmatic.flowmatic_back.config.OpenApiConfig.class })
@ImportAutoConfiguration({
    org.springdoc.core.configuration.SpringDocConfiguration.class,
    org.springdoc.core.properties.SpringDocConfigProperties.class,
    org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration.class,
    org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration.class,
    org.springdoc.webmvc.ui.SwaggerConfig.class,
    org.springdoc.core.properties.SwaggerUiConfigProperties.class,
    org.springdoc.core.properties.SwaggerUiOAuthProperties.class,
    org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration.class })
class OpenApiDocsTest {

  @Autowired MockMvc mvc;
  @MockitoBean JwtTokenService jwtTokenService;
  @MockitoBean UserRepository userRepository;
  @MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @MockitoBean QuoteService quoteService;
  @MockitoBean com.flowmatic.flowmatic_back.service.QuoteShareService quoteShareService;
  @MockitoBean AgencyService agencyService;
  @MockitoBean PdfExtractionService pdfExtractionService;
  @MockitoBean AuthService authService;
  @MockitoBean UserService userService;
  @MockitoBean ImageSearchService imageSearchService;
  @MockitoBean CloudinaryService cloudinaryService;

  @Test
  void apiDocs_isPublic_andListsEveryEndpoint() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths", hasKey("/api/auth/login")))
        .andExpect(jsonPath("$.paths", hasKey("/api/auth/register")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/stats")))
        .andExpect(jsonPath("$.paths['/api/quotes'].get.parameters[*].name",
            org.hamcrest.Matchers.hasItems("status", "q", "scope", "page", "size")))
        .andExpect(jsonPath("$.paths['/api/quotes'].get.responses", hasKey("400")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/{id}")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/{id}/status")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/{id}/history")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/history'].get.responses", hasKey("404")))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/extract")))
        .andExpect(jsonPath("$.paths", hasKey("/api/users")))
        .andExpect(jsonPath("$.paths", hasKey("/api/users/{id}")))
        .andExpect(jsonPath("$.paths", hasKey("/api/agency")))
        .andExpect(jsonPath("$.paths", hasKey("/api/uploads/image")))
        .andExpect(jsonPath("$.paths", hasKey("/api/images/search")));
  }

  @Test
  void apiDocs_declaresJwtBearerScheme() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
        .andExpect(jsonPath("$.security[0].bearerAuth").exists());
  }

  @Test
  void loginAndRegister_areMarkedPublic() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(jsonPath("$.paths['/api/auth/login'].post.security", empty()))
        .andExpect(jsonPath("$.paths['/api/auth/register'].post.security", empty()))
        .andExpect(jsonPath("$.paths['/api/auth/login'].post.description")
            .value(org.hamcrest.Matchers.containsString("Authorization: Bearer")));
  }

  @Test
  void swaggerUi_isPublic() throws Exception {
    mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
  }

  @Test
  void documentedStatusCodes_matchWhatTheServicesThrow() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(jsonPath("$.paths['/api/users/{id}'].put.responses", hasKey("409")))
        .andExpect(jsonPath("$.paths['/api/users/{id}'].delete.responses", hasKey("400")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}'].delete.responses", hasKey("400")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}'].put.responses", hasKey("400")))
        .andExpect(jsonPath("$.paths['/api/uploads/image'].post.summary")
            .value(org.hamcrest.Matchers.containsString("5 MB")))
        .andExpect(jsonPath("$.paths['/api/uploads/image'].post.responses", hasKey("400")));
  }

  @Test
  void shareLinkEndpoints_areDocumentedWithTheirErrorCodes() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(jsonPath("$.paths", hasKey("/api/quotes/{id}/share-link")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].post.summary").exists())
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].post.responses", hasKey("201")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].post.responses", hasKey("400")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].post.responses", hasKey("404")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].get.responses", hasKey("200")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].get.responses", hasKey("404")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].delete.responses", hasKey("204")))
        .andExpect(jsonPath("$.paths['/api/quotes/{id}/share-link'].delete.responses", hasKey("404")));
  }

  @Test
  void otherEndpoints_stillNeedAToken() throws Exception {
    mvc.perform(get("/api/quotes")).andExpect(status().isUnauthorized());
  }
}
