package com.example.rider_service.config;

import com.example.rider_service.common.RequestId;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer requestIdHeaderCustomizer() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation ->
                        operation.addParametersItem(new HeaderParameter()
                                .name(RequestId.HEADER)
                                .description("Correlation id for tracing a request across services. Generated if missing.")
                                .required(false)
                                .schema(new StringSchema()))));
    }
}
