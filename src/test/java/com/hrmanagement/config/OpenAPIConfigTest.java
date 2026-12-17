package com.hrmanagement.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.parameters.Parameter;

/** Unit test for the Swagger customizer (no Spring context, no database). */
class OpenAPIConfigTest {

    @Test
    @DisplayName("every operation gets an optional Accept-Language header with en and vi")
    void acceptLanguageHeader_addsHeaderParameter() {
        Operation operation = new OpenAPIConfig().acceptLanguageHeader().customize(new Operation(), null);

        assertThat(operation.getParameters()).hasSize(1);
        Parameter header = operation.getParameters().get(0);
        assertThat(header.getIn()).isEqualTo("header");
        assertThat(header.getName()).isEqualTo("Accept-Language");
        assertThat(header.getRequired()).isFalse();
        assertThat(header.getSchema().getEnum()).containsExactly("en", "vi");
        assertThat(header.getSchema().getDefault()).isEqualTo("en");
    }
}
