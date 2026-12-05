package com.paicore.sms.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paicoreOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("PAiCore SMS Gateway")
                .version("0.0.1")
                .description("HTTP-to-SMPP messaging gateway - technical assessment solution")
                .license(new License().name("Internal technical assessment")));
    }
}
