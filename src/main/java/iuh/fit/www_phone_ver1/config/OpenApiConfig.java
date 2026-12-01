package iuh.fit.www_phone_ver1.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI phoneStoreOpenApi() {
    return new OpenAPI()
        .info(new Info()
            .title("PTV Mobile Store API")
            .description("Tài liệu REST API cho cửa hàng điện thoại PTV Mobile")
            .version("1.0.0")
            .contact(new Contact().name("Nhóm phát triển PTV Mobile"))
            .license(new License().name("Dự án học tập")))
        .servers(List.of(new Server()
            .url("http://localhost:8080")
            .description("Máy chủ phát triển")));
  }
}
