package com.example.roombooking.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI roomBookingOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Meeting Room Booking API")
                .version("1.0")
                .description("Book meeting rooms, find common free slots, and book safely under load."));
    }
}
