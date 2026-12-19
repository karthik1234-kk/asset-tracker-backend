package com.time.assettracking.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI: /swagger-ui.html  -  click "Authorize" and paste the JWT returned by /api/auth/login. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI assetTrackingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Internal Asset Tracking Management System API")
                        .version("1.0.0")
                        .description("FSD-26: JWT-secured REST API for tracking organisational assets. "
                                + "ADMIN creates and assigns assets; USER requests, uses and returns them. "
                                + "An asset must be returned before it can be reassigned (HTTP 409 otherwise)."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
