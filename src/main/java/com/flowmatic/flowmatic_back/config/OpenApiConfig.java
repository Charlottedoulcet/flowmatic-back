package com.flowmatic.flowmatic_back.config;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.flowmatic.flowmatic_back.dto.request.auth.LoginRequest;
import com.flowmatic.flowmatic_back.dto.response.auth.AuthResponse;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.parameters.RequestBody;

/** OpenAPI metadata, the JWT bearer scheme (Authorize button) and the login endpoint. */
@Configuration
public class OpenApiConfig {

  static final String BEARER = "bearerAuth";

  @Bean
  public OpenAPI openAPI() {
    return new OpenAPI()
        .info(new Info().title("Flowmatic API").version("v1")
            .description("Travel quotes platform for agencies. Log in with POST /api/auth/login, "
                + "then click Authorize and paste the token."))
        .components(new io.swagger.v3.oas.models.Components().addSecuritySchemes(BEARER,
            new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
        .addSecurityItem(new SecurityRequirement().addList(BEARER));
  }

  /** Login is handled by a servlet filter, not a controller, so springdoc cannot see it: describe it by hand. */
  @Bean
  public OpenApiCustomizer loginEndpoint() {
    return openApi -> {
      for (Class<?> type : java.util.List.of(LoginRequest.class, AuthResponse.class)) {
        ModelConverters.getInstance().readAll(type).forEach(openApi.getComponents()::addSchemas);
      }

      Operation login = new Operation()
          .addTagsItem("Auth")
          .summary("Log in")
          .description("Public. The response `token` is the RAW JWT (no `Bearer ` prefix). "
              + "Clients send it on every other call as `Authorization: Bearer <token>`. "
              + "Rate limited per IP and per IP+email (429).")
          .security(new java.util.ArrayList<>())
          .requestBody(new RequestBody().required(true).content(json("LoginRequest")))
          .responses(new ApiResponses()
              .addApiResponse("200", new ApiResponse().description("Authenticated").content(json("AuthResponse")))
              .addApiResponse("401", new ApiResponse().description("Invalid credentials"))
              .addApiResponse("429", new ApiResponse().description("Too many attempts")));
      openApi.path("/api/auth/login", new PathItem().post(login));
    };
  }

  private static Content json(String schema) {
    return new Content().addMediaType("application/json",
        new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + schema)));
  }
}
