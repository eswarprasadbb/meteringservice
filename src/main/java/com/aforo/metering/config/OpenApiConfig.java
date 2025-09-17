package com.aforo.metering.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.License;

@OpenAPIDefinition(
        info = @Info(
                title = "Aforo Metering API",
                version = "1.0",
                description = "API documentation for metering and pricing engine",
                contact = @Contact(name = "Aforo Engineering", email = "engineering@aforo.com"),
                license = @License(name = "Apache 2.0", url = "https://www.apache.org/licenses/LICENSE-2.0")
        )
)
public class OpenApiConfig {
    // No implementation needed – annotations drive the metadata
}
