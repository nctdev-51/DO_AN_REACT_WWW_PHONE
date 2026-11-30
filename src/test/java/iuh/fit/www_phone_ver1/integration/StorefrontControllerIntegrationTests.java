package iuh.fit.www_phone_ver1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import iuh.fit.www_phone_ver1.dto.cart.Cart;
import iuh.fit.www_phone_ver1.entity.Product;
import iuh.fit.www_phone_ver1.entity.ProductVariant;
import iuh.fit.www_phone_ver1.repository.ProductRepository;
import iuh.fit.www_phone_ver1.repository.ProductVariantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "app.payments.expiry-enabled=false")
@ActiveProfiles("demo")
@Transactional
@SuppressWarnings("SpellCheckingInspection")
class StorefrontControllerIntegrationTests {

  @Autowired private WebApplicationContext context;
  @Autowired private ProductRepository products;
  @Autowired private ProductVariantRepository variants;

  private MockMvc mvc;
  private Product sampleProduct;
  private ProductVariant sampleVariant;

  @BeforeEach
  void setUp() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    sampleVariant = variants.findAll().stream()
        .filter(ProductVariant::isActive)
        .findFirst()
        .orElse(null);
    if (sampleVariant != null) {
      sampleProduct = sampleVariant.getProduct();
    }
  }

  @Test
  @DisplayName("GET / : returns 200 OK and storefront home view")
  void homePage_returns200() throws Exception {
    mvc.perform(get("/"))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("GET /products : returns 200 OK with catalog model attributes")
  void catalogList_returns200AndModel() throws Exception {
    mvc.perform(get("/products"))
        .andExpect(status().isOk())
        .andExpect(view().name("store/catalog/list"))
        .andExpect(model().attributeExists("products"))
        .andExpect(model().attributeExists("brands"))
        .andExpect(model().attributeExists("categories"));
  }

  @Test
  @DisplayName("GET /products?keyword=phone : filters products by keyword")
  void catalogList_withKeyword_returns200() throws Exception {
    mvc.perform(get("/products").param("keyword", "phone"))
        .andExpect(status().isOk())
        .andExpect(view().name("store/catalog/list"))
        .andExpect(model().attribute("keyword", "phone"));
  }

  @Test
  @DisplayName("GET /products with inverted price range : handles gracefully and adds error message")
  void catalogList_invertedPrice_addsErrorMsg() throws Exception {
    mvc.perform(get("/products")
            .param("minPrice", "20000000")
            .param("maxPrice", "10000000"))
        .andExpect(status().isOk())
        .andExpect(model().attributeExists("errorMsg"));
  }

  @Test
  @DisplayName("GET /products/{id} : returns 200 OK and detail view for active product")
  void productDetail_existingProduct_returns200() throws Exception {
    if (sampleProduct != null) {
      mvc.perform(get("/products/" + sampleProduct.getId()))
          .andExpect(status().isOk())
          .andExpect(view().name("store/catalog/detail"))
          .andExpect(model().attributeExists("product"))
          .andExpect(model().attributeExists("variants"));
    }
  }

  @Test
  @DisplayName("GET /products/{id} : non-existent product redirects to /products")
  void productDetail_nonExistent_redirectsToCatalog() throws Exception {
    mvc.perform(get("/products/999999"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/products"));
  }

  @Test
  @DisplayName("GET /cart : returns 200 OK and shopping cart view")
  void cart_returns200() throws Exception {
    mvc.perform(get("/cart"))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("POST /cart/add : adds variant to session cart and redirects back")
  void addToCart_validVariant_redirectsAndUpdatesSession() throws Exception {
    if (sampleVariant != null) {
      MockHttpSession session = new MockHttpSession();
      mvc.perform(post("/cart/add")
              .session(session)
              .param("variantId", sampleVariant.getId().toString())
              .param("quantity", "1")
              .with(csrf()))
          .andExpect(status().is3xxRedirection());

      Cart cart = (Cart) session.getAttribute("cart");
      assertThat(cart).isNotNull();
      assertThat(cart.getItemList()).isNotEmpty();
    }
  }

  @Test
  @DisplayName("GET /checkout : unauthenticated user is redirected to login page")
  void checkout_unauthenticated_redirectsToLogin() throws Exception {
    mvc.perform(get("/checkout"))
        .andExpect(status().is3xxRedirection())
        .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/login")));
  }

  @Test
  @DisplayName("POST /api/ai/chat : returns 400 Bad Request when message is blank")
  void aiChat_blankMessage_returns400() throws Exception {
    mvc.perform(post("/api/ai/chat")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"message\":\"   \"}")
            .with(csrf()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Nội dung tin nhắn không được để trống."));
  }

  @Test
  @DisplayName("POST /api/ai/chat : returns 400 Bad Request when message exceeds 500 characters")
  void aiChat_messageTooLong_returns400() throws Exception {
    String longMsg = "a".repeat(501);
    mvc.perform(post("/api/ai/chat")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"message\":\"" + longMsg + "\"}")
            .with(csrf()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Tin nhắn vượt quá giới hạn 500 ký tự."));
  }

  @Test
  @DisplayName("GET /api/ai/description/{id} : returns 404 Not Found for non-existent product")
  void aiDescription_nonExistent_returns404() throws Exception {
    mvc.perform(get("/api/ai/description/999999"))
        .andExpect(status().isNotFound());
  }
}
