package com.example.autoerd.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Auto ERD API")
                        .version("1.0.0")
                        .description("데이터베이스 스키마를 읽어 자동으로 ERD를 생성하는 API"));
    }
}
