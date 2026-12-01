package iuh.fit.www_phone_ver1.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import iuh.fit.www_phone_ver1.service.tracking.AnalyticsService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "app.payments.expiry-enabled=false")
@ActiveProfiles("demo")
@Transactional
@SuppressWarnings("SpellCheckingInspection")
class AdminControllerIntegrationTests {

  @Autowired private WebApplicationContext context;
  @MockitoBean private AnalyticsService analytics;

  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    Mockito.when(analytics.report(Mockito.any(), Mockito.any(), Mockito.any()))
        .thenReturn(
            new AnalyticsService.Report(
                0L, 0.0, 0L, 0L, 0L, List.of(), List.of(), List.of()));
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  @Nested
  @DisplayName("Security & Access Control")
  class SecurityAccessTests {

    @Test
    @DisplayName("Anonymous user GET /admin : redirects to login")
    void anonymous_getAdmin_redirectsToLogin() throws Exception {
      mvc.perform(get("/admin"))
          .andExpect(status().is3xxRedirection())
          .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/login")));
    }

    @Test
    @DisplayName("Anonymous user GET /admin/products : redirects to login")
    void anonymous_getAdminProducts_redirectsToLogin() throws Exception {
      mvc.perform(get("/admin/products"))
          .andExpect(status().is3xxRedirection())
          .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/login")));
    }

    @Test
    @DisplayName("User with role USER GET /admin : returns 403 Forbidden")
    void regularUser_getAdmin_returns403() throws Exception {
      mvc.perform(get("/admin").with(user("customer").roles("USER")))
          .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("User with role USER GET /admin/products : returns 403 Forbidden")
    void regularUser_getAdminProducts_returns403() throws Exception {
      mvc.perform(get("/admin/products").with(user("customer").roles("USER")))
          .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin with role ADMIN GET /admin : returns 200 OK and dashboard view")
    void adminUser_getAdmin_returns200() throws Exception {
      mvc.perform(get("/admin").with(user("admin").roles("ADMIN")))
          .andExpect(status().isOk())
          .andExpect(view().name("admin/dashboard/index"))
          .andExpect(model().attributeExists("totalOrders"))
          .andExpect(model().attributeExists("totalUsers"));
    }

    @Test
    @DisplayName("Admin with role ADMIN GET /admin/products : returns 200 OK and product management view")
    void adminUser_getAdminProducts_returns200() throws Exception {
      mvc.perform(get("/admin/products").with(user("admin").roles("ADMIN")))
          .andExpect(status().isOk())
          .andExpect(view().name("admin/products/list"))
          .andExpect(model().attributeExists("products"));
    }

    @Test
    @DisplayName("Admin with role ADMIN GET /admin/orders : returns 200 OK and order management view")
    void adminUser_getAdminOrders_returns200() throws Exception {
      mvc.perform(get("/admin/orders").with(user("admin").roles("ADMIN")))
          .andExpect(status().isOk())
          .andExpect(model().attributeExists("orders"));
    }

    @Test
    @DisplayName("Admin with role ADMIN GET /admin/analytics : returns 200 OK")
    void adminUser_getAdminAnalytics_returns200() throws Exception {
      mvc.perform(get("/admin/analytics").with(user("admin").roles("ADMIN")))
          .andExpect(status().isOk());
    }
  }

  @Nested
  @DisplayName("Form Validation & Product Operations")
  class AdminFormValidationTests {

    @Test
    @DisplayName("Admin POST /admin/products/save with invalid data : returns form view with errors")
    void saveProduct_invalidData_returnsFormWithErrors() throws Exception {
      mvc.perform(post("/admin/products/save")
              .with(user("admin").roles("ADMIN"))
              .with(csrf())
              .param("name", "") // Blank name fails @NotBlank
              .param("sku", "")
              .param("price", "-1000"))
          .andExpect(status().isOk())
          .andExpect(view().name("admin/products/form"))
          .andExpect(model().hasErrors());
    }
  }
}
