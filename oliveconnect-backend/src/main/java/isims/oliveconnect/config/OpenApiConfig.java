package isims.oliveconnect.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation Swagger de l'API (T38) : description générale et bouton « Authorize » pour le jeton JWT.
 *
 * <p>Utilisation dans Swagger UI : appeler POST /api/auth/login, copier le champ "token" de la réponse,
 * cliquer sur « Authorize » et coller le jeton seul (sans le mot « Bearer »).
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI oliveConnectOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("OliveConnect API")
                        .version("0.0.1")
                        .description("Gestion de la collecte des olives : agriculteurs, vergers, variétés, alertes, "
                                + "collectes, ressources, pressoirs, pesées et imports de données."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
