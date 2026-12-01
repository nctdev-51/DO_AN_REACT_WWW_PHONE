package iuh.fit.www_phone_ver1.config;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayRepairConfig {

  private static final Logger log = LoggerFactory.getLogger(FlywayRepairConfig.class);

  @Bean
  public FlywayMigrationStrategy flywayMigrationStrategy() {
    return flyway -> {
      log.info("Running Flyway repair to align schema history checksums...");
      try {
        flyway.repair();
      } catch (Exception e) {
        log.warn("Flyway repair warning: {}", e.getMessage());
      }
      log.info("Running Flyway migrate...");
      flyway.migrate();
    };
  }
}
