package com.campus.selection.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置（springdoc / OpenAPI 3）。
 *
 * <p>Swagger UI：http://localhost:8080/api/swagger-ui/index.html
 * <br>OpenAPI JSON：http://localhost:8080/api/v3/api-docs</p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI courseSelectionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("校园课程抢选平台 API")
                        .description("SpringBoot 3 + Vue 3 课程抢选系统。所有接口前缀为 /api，"
                                + "除登录接口外均需在 Authorization 头携带 Bearer Token。")
                        .version("0.1.0"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
