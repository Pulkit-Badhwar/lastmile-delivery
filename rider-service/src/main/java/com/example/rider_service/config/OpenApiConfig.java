package com.example.rider_service.config;

import com.example.rider_service.common.RequestId;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer requestIdHeaderCustomizer() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation -> {
                    boolean requestHeaderExists = operation.getParameters() != null
                            && operation.getParameters().stream().anyMatch(parameter ->
                            RequestId.HEADER.equalsIgnoreCase(parameter.getName())
                                    && "header".equalsIgnoreCase(parameter.getIn()));
                    if (!requestHeaderExists) {
                        operation.addParametersItem(new HeaderParameter()
                                .name(RequestId.HEADER)
                                .description("Correlation id for tracing a request across services. Generated if missing.")
                                .required(false)
                                .schema(new StringSchema()));
                    }
                    operation.getResponses().values().forEach(response -> {
                        var headers = response.getHeaders();
                        if (headers == null) {
                            headers = new LinkedHashMap<>();
                            response.setHeaders(headers);
                        }
                        headers.putIfAbsent(RequestId.HEADER, new Header()
                                .description("Correlation id used to trace this request.")
                                .schema(new StringSchema()));
                    });
                }));
    }
}
