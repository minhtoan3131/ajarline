package vn.io.ajarline.platform.web;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    public static final String ADMIN_SESSION = "adminSession";

    @Bean
    OpenAPI ajarlineOpenApi() {
        SecurityScheme adminSession = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.COOKIE)
                .name("AJARLINE_SESSION")
                .description("HttpOnly Admin session created by the login operation.");

        Components components = new Components()
                .addSecuritySchemes(ADMIN_SESSION, adminSession);

        return new OpenAPI()
                .info(new Info()
                        .title("Ajarline API")
                        .version("1")
                        .description("Source-generated documentation for implemented Ajarline HTTP APIs."))
                .components(components);
    }

    @Bean
    OpenApiCustomizer apiResponsePolicyDocumentation() {
        return openApi -> {
            // readAll also adds the schemas that ApiProblem refers to, such as ApiFieldError.
            ModelConverters.getInstance()
                    .readAll(ApiProblem.class)
                    .forEach(openApi.getComponents()::addSchemas);

            openApi.getPaths().forEach((path, pathItem) ->
                    pathItem.readOperations().forEach(operation -> {
                        operation.getResponses().putIfAbsent(
                                "500",
                                internalServerErrorResponse());
                        operation.getResponses().forEach((status, response) -> {
                            boolean errorResponse = status.startsWith("4")
                                    || status.startsWith("5");
                            boolean missingProblemContent = response.getContent() == null
                                    || !response.getContent().containsKey(
                                    MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                            if (errorResponse && missingProblemContent) {
                                response.content(problemContent());
                            }

                            boolean adminOrAuth = path.startsWith("/api/admin/")
                                    || path.startsWith("/api/auth/");
                            if (adminOrAuth || errorResponse) {
                                response.addHeaderObject(
                                        "Cache-Control",
                                        noStoreHeader());
                            }
                        });
                    }));
        };
    }

    private ApiResponse internalServerErrorResponse() {
        return new ApiResponse()
                .description("Unexpected internal failure (INTERNAL_ERROR)")
                .content(problemContent());
    }

    private Content problemContent() {
        return new Content().addMediaType(
                MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                new io.swagger.v3.oas.models.media.MediaType()
                        .schema(new Schema<>()
                                .$ref("#/components/schemas/ApiProblem")));
    }

    private Header noStoreHeader() {
        return new Header()
                .description("The response must not be stored by caches")
                .schema(new StringSchema().addEnumItem("no-store"));
    }
}
