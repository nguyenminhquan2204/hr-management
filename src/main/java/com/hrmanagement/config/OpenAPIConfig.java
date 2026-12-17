package com.hrmanagement.config;

import java.util.List;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

import com.hrmanagement.config.i18n.I18nConfig;

@Configuration
public class OpenAPIConfig {

	@Value("${server.port}")
	private String serverPort;

	private SecurityScheme createBearerScheme() {
		// @formatter:off
		return new SecurityScheme()
				.type(SecurityScheme.Type.HTTP)
				.bearerFormat("JWT")
				.scheme("bearer");
		// @formatter:on
	}

	/** Name used by @SecurityRequirement on endpoints that need the X-API-Key header. */
	public static final String API_KEY_SCHEME = "API Key";

	private SecurityScheme createApiKeyScheme() {
		// @formatter:off
		return new SecurityScheme()
				.type(SecurityScheme.Type.APIKEY)
				.in(SecurityScheme.In.HEADER)
				.name("X-API-Key");
		// @formatter:on
	}

	private Server createServer(String url, String description) {
		Server server = new Server();
		server.setUrl(url);
		server.setDescription(description);
		return server;
	}

	private Contact createContact() {
		// @formatter:off
		return new Contact()
				.email("hr-support@example.com")
				.name("HR Management Team")
				.url("https://hr-management.example.com");
		// @formatter:on
	}

	private License createLicense() {
		return new License().name("MIT License")
				.url("https://choosealicense.com/licenses/mit/");
	}

	private Info createApiInfo() {
		// @formatter:off
		return new Info()
				.title("HR Management API")
				.version("1.0")
				.contact(createContact())
				.description("This API exposes all endpoints (hr-management)")
				.license(createLicense());
		// @formatter:on
	}

	@Bean
	OpenAPI myOpenAPI() {
		// @formatter:off
		return new OpenAPI()
				.info(createApiInfo())
				.servers(List.of(
						createServer("http://localhost:" + serverPort,
								"Server URL in Development environment"),
						createServer("https://uat.example.com",
								"Server URL in Testing environment"),
						createServer("https://hr-management.example.com",
								"Server URL in Production environment")))
				.addSecurityItem(
						new SecurityRequirement().addList("Bearer Authentication"))
				.components(new Components()
						.addSecuritySchemes("Bearer Authentication", createBearerScheme())
						.addSecuritySchemes(API_KEY_SCHEME, createApiKeyScheme()));
		// @formatter:on
	}

	/**
	 * Adds an "Accept-Language" dropdown (en, vi) to every endpoint in Swagger UI,
	 * so the multi-language messages (ADR-006) can be tried without another tool.
	 */
	@Bean
	OperationCustomizer acceptLanguageHeader() {
		return (operation, handlerMethod) -> {
			List<String> languages = I18nConfig.SUPPORTED_LOCALES.stream()
					.map(locale -> locale.getLanguage()).toList();
			StringSchema schema = new StringSchema();
			schema.setEnum(languages);
			schema.setDefault(I18nConfig.DEFAULT_LOCALE.getLanguage());
			operation.addParametersItem(new HeaderParameter()
					.name("Accept-Language")
					.description("Language of the response messages: " + String.join(", ", languages))
					.required(false)
					.schema(schema));
			return operation;
		};
	}
}
