package br.com.TiagoSecundo.rest_with_spring_boot.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    OpenAPI customOpenAPI(){
        return new OpenAPI()
                .info(new Info().title("RESTful API with Spring Boot and Java 17")
                        .version("v1")
                        .description("Some description about this API.")
                        .termsOfService("https://www.tiagosecundo.com/terms")
                        .license(new io.swagger.v3.oas.models.info.License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}
