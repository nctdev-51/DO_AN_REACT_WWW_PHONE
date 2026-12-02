package iuh.fit.www_phone_ver1.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import iuh.fit.www_phone_ver1.repository.*;
import iuh.fit.www_phone_ver1.service.admin.SalesReportService;
import java.math.BigDecimal;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:realisticdata;MODE=MariaDB;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
      "app.realistic-data.enabled=true",
      "app.payments.expiry-enabled=false"
    })
@ActiveProfiles("demo")
class RealisticTestDataInitializerTests {

  @Autowired UserRepository users;
  @Autowired OrderRepository orders;
  @Autowired ReviewRepository reviews;
  @Autowired SupportRequestRepository support;
  @Autowired ConsultationRepository consultations;
  @Autowired RefundRepository refunds;
  @Autowired CampaignBannerRepository banners;
  @Autowired SalesReportService sales;

  @Test
  void realisticSeedPopulatesDiverseEntitiesWithoutErrors() {
    assertTrue(users.findByEmail("minh.anh@ptvmobile.vn").isPresent());
    assertTrue(orders.count() >= 18);
    assertTrue(reviews.count() >= 6);
    assertTrue(support.count() >= 2);
    assertTrue(consultations.count() >= 2);
    assertTrue(refunds.count() >= 2);
    assertTrue(banners.count() >= 2);

    var report = sales.report(YearMonth.now());
    assertTrue(report.gross().compareTo(BigDecimal.ZERO) > 0);
    assertTrue(report.refunded().compareTo(BigDecimal.ZERO) > 0);
    assertTrue(report.values().stream().allMatch(v -> v.compareTo(BigDecimal.ZERO) > 0));
  }
}
