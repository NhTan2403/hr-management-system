package vn.stu.mvp.common;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI ở /swagger-ui.html: bấm Authorize rồi dán access token lấy từ POST /api/auth/login. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        String scheme = "bearer-jwt";
        return new OpenAPI()
                .info(new Info().title("Hệ Thống Quản Lý Nhân Sự API").version("2.10.0"))
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(scheme));
    }
}
