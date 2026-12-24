package com.example.rider_service.config;

import com.example.rider_service.common.RequestId;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OpenApiConfigTest {
    @Test
    void documentsRequestAndResponseRequestIdHeadersWithoutDuplicates() {
        var create = new Operation()
                .addParametersItem(new HeaderParameter().name(RequestId.HEADER).in("header"))
                .responses(new ApiResponses().addApiResponse("201", new ApiResponse()));
        var list = new Operation()
                .responses(new ApiResponses().addApiResponse("200", new ApiResponse()));
        var api = new OpenAPI().paths(new Paths().addPathItem("/riders",
                new PathItem().post(create).get(list)));

        new OpenApiConfig().requestIdHeaderCustomizer().customise(api);

        assertEquals(1, create.getParameters().stream()
                .filter(parameter -> RequestId.HEADER.equals(parameter.getName())).count());
        assertNotNull(create.getResponses().get("201").getHeaders().get(RequestId.HEADER));
        assertEquals("header", list.getParameters().get(0).getIn());
        assertNotNull(list.getResponses().get("200").getHeaders().get(RequestId.HEADER));
    }
}
