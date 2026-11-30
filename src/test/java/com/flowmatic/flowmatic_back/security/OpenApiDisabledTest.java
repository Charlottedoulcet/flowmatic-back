package com.flowmatic.flowmatic_back.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.flowmatic.flowmatic_back.repository.UserRepository;

/** SWAGGER_ENABLED=false (read through application.properties) must switch the docs off. */
@WebMvcTest(controllers = com.flowmatic.flowmatic_back.controller.AgencyController.class, properties = "SWAGGER_ENABLED=false")
@Import({ SecurityConfig.class, com.flowmatic.flowmatic_back.config.CorsConfig.class })
@ImportAutoConfiguration({
    org.springdoc.core.configuration.SpringDocConfiguration.class,
    org.springdoc.core.properties.SpringDocConfigProperties.class,
    org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration.class,
    org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration.class,
    org.springdoc.webmvc.ui.SwaggerConfig.class,
    org.springdoc.core.properties.SwaggerUiConfigProperties.class,
    org.springdoc.core.properties.SwaggerUiOAuthProperties.class,
    org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration.class })
class OpenApiDisabledTest {

  @Autowired MockMvc mvc;
  @org.springframework.test.context.bean.override.mockito.MockitoBean JwtTokenService jwtTokenService;
  @org.springframework.test.context.bean.override.mockito.MockitoBean UserRepository userRepository;
  @org.springframework.test.context.bean.override.mockito.MockitoBean CustomAuthenticationManager customAuthenticationManager;
  @org.springframework.test.context.bean.override.mockito.MockitoBean com.flowmatic.flowmatic_back.service.AgencyService agencyService;

  @Test
  void apiDocsAndSwaggerUi_areNotServed() throws Exception {
    mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
  }
}
