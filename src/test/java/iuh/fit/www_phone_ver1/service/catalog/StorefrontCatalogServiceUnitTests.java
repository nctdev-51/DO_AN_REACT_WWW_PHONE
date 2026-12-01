package iuh.fit.www_phone_ver1.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import iuh.fit.www_phone_ver1.entity.Category;
import iuh.fit.www_phone_ver1.entity.Product;
import iuh.fit.www_phone_ver1.entity.ProductVariant;
import iuh.fit.www_phone_ver1.entity.Promotion;
import iuh.fit.www_phone_ver1.entity.StorePolicy;
import iuh.fit.www_phone_ver1.repository.CategoryRepository;
import iuh.fit.www_phone_ver1.repository.ProductRepository;
import iuh.fit.www_phone_ver1.repository.ProductVariantRepository;
import iuh.fit.www_phone_ver1.repository.PromotionRepository;
import iuh.fit.www_phone_ver1.repository.StorePolicyRepository;
import iuh.fit.www_phone_ver1.repository.projection.ProductSales;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "SpellCheckingInspection"})
class StorefrontCatalogServiceUnitTests {

  @Mock private ProductRepository products;
  @Mock private CategoryRepository categories;
  @Mock private ProductVariantRepository variants;
  @Mock private PromotionRepository promotions;
  @Mock private StorePolicyRepository policies;
  @Mock private ReviewService reviewService;

  @InjectMocks private StorefrontCatalogService service;

  @Nested
  @DisplayName("Catalog List & Filtering")
  class CatalogListTests {

    @Test
    @DisplayName("listProducts: clamps negative page to 0 and queries repository")
    void listProducts_negativePage_clampedToZero() {
      CatalogFilter filter = new CatalogFilter();
      Page<Product> pageResult = new PageImpl<>(List.of());
      when(products.findAll((Specification<Product>) any(), eq(PageRequest.of(0, 12))))
          .thenReturn(pageResult);

      Page<Product> actual = service.listProducts(filter, "price-asc", -5);

      assertThat(actual).isNotNull();
      verify(products).findAll((Specification<Product>) any(), eq(PageRequest.of(0, 12)));
    }

    @Test
    @DisplayName("listProducts: clamps page exceeding maximum 10,000")
    void listProducts_excessivePage_clampedToMax() {
      CatalogFilter filter = new CatalogFilter();
      Page<Product> pageResult = new PageImpl<>(List.of());
      when(products.findAll((Specification<Product>) any(), eq(PageRequest.of(10_000, 12))))
          .thenReturn(pageResult);

      Page<Product> actual = service.listProducts(filter, "newest", 99_999);

      assertThat(actual).isNotNull();
      verify(products).findAll((Specification<Product>) any(), eq(PageRequest.of(10_000, 12)));
    }

    @Test
    @DisplayName("selectedVariants: maps products to selected variants")
    void selectedVariants_returnsCorrectMapping() {
      Product product = new Product();
      product.setId(10L);
      ProductVariant variant = new ProductVariant();
      variant.setId(101L);
      product.setVariants(List.of(variant));

      CatalogFilter filter = new CatalogFilter();
      Page<Product> page = new PageImpl<>(List.of(product));

      Map<Long, ProductVariant> map = service.selectedVariants(page, filter);

      assertThat(map).hasSize(1);
      assertThat(map.get(10L)).isEqualTo(variant);
    }

    @Test
    @DisplayName("soldQuantitiesForPage: returns empty map when page content is empty without DB query")
    void soldQuantitiesForPage_emptyList_returnsEmptyMap() {
      Page<Product> emptyPage = new PageImpl<>(List.of());

      Map<Long, Long> result = service.soldQuantitiesForPage(emptyPage);

      assertThat(result).isEmpty();
      verify(products, never()).findSalesForProducts(any());
    }

    @Test
    @DisplayName("soldQuantitiesForPage: queries and aggregates sold quantities for page ids")
    void soldQuantitiesForPage_queriesSales() {
      Product p1 = new Product();
      p1.setId(1L);
      Product p2 = new Product();
      p2.setId(2L);
      Page<Product> page = new PageImpl<>(List.of(p1, p2));

      ProductSales sale1 = new ProductSales() {
        @Override public Long getProductId() { return 1L; }
        @Override public Long getSoldQuantity() { return 45L; }
      };
      ProductSales sale2 = new ProductSales() {
        @Override public Long getProductId() { return 2L; }
        @Override public Long getSoldQuantity() { return 12L; }
      };

      when(products.findSalesForProducts(List.of(1L, 2L))).thenReturn(List.of(sale1, sale2));

      Map<Long, Long> result = service.soldQuantitiesForPage(page);

      assertThat(result).containsEntry(1L, 45L).containsEntry(2L, 12L);
    }

    @Test
    @DisplayName("allCategories: delegates to categoryRepository sorted by name")
    void allCategories_delegatesToRepository() {
      Category cat = new Category();
      cat.setName("Smartphone");
      when(categories.findAll(Sort.by("name"))).thenReturn(List.of(cat));

      List<Category> result = service.allCategories();

      assertThat(result).containsExactly(cat);
      verify(categories).findAll(Sort.by("name"));
    }

    @Test
    @DisplayName("availableColors: delegates to variantRepository")
    void availableColors_delegatesToRepository() {
      when(variants.availableColors()).thenReturn(List.of("Đen", "Titan"));

      List<String> colors = service.availableColors();

      assertThat(colors).containsExactly("Đen", "Titan");
      verify(variants).availableColors();
    }
  }

  @Nested
  @DisplayName("Product Details & Recommendations")
  class ProductDetailTests {

    @Test
    @DisplayName("findActiveProduct: returns product if active and present")
    void findActiveProduct_found() {
      Product product = new Product();
      product.setId(1L);
      product.setName("iPhone 15 Pro");
      when(products.findActiveDetailById(1L)).thenReturn(Optional.of(product));

      Optional<Product> result = service.findActiveProduct(1L);

      assertThat(result).isPresent().contains(product);
    }

    @Test
    @DisplayName("findActiveProduct: returns empty if not found")
    void findActiveProduct_notFound() {
      when(products.findActiveDetailById(999L)).thenReturn(Optional.empty());

      Optional<Product> result = service.findActiveProduct(999L);

      assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("relatedProducts: returns empty list when product has null category")
    void relatedProducts_nullCategory_returnsEmpty() {
      Product product = new Product();
      product.setId(1L);
      product.setCategory(null);

      List<Product> related = service.relatedProducts(product);

      assertThat(related).isEmpty();
      verify(products, never()).findTop4ByCategory_IdAndStatusAndIdNot(any(), any(), any());
    }

    @Test
    @DisplayName("relatedProducts: finds top 4 related products by category")
    void relatedProducts_validCategory_queriesTop4() {
      Category category = new Category();
      category.setId(5L);
      Product product = new Product();
      product.setId(1L);
      product.setCategory(category);

      Product relatedP = new Product();
      relatedP.setId(2L);
      when(products.findTop4ByCategory_IdAndStatusAndIdNot(5L, 1, 1L))
          .thenReturn(List.of(relatedP));

      List<Product> result = service.relatedProducts(product);

      assertThat(result).containsExactly(relatedP);
    }

    @Test
    @DisplayName("accessoriesFor: returns empty list for null or blank sku")
    void accessoriesFor_blankSku_returnsEmpty() {
      assertThat(service.accessoriesFor(null)).isEmpty();
      assertThat(service.accessoriesFor("")).isEmpty();
      assertThat(service.accessoriesFor("   ")).isEmpty();
      verify(products, never()).findAccessoriesCompatibleWith(any(), any());
    }

    @Test
    @DisplayName("accessoriesFor: matches SKU in comma-separated compatibleSkus")
    void accessoriesFor_matchesCompatibleSkus() {
      Product acc1 = new Product();
      acc1.setId(10L);
      acc1.setCompatibleSkus("IPHONE-15, IPHONE-15-PRO, IPHONE-14");

      Product acc2 = new Product();
      acc2.setId(11L);
      acc2.setCompatibleSkus("SAMSUNG-S24, GOOGLE-PIXEL");

      when(products.findAccessoriesCompatibleWith(eq("IPHONE-15-PRO"), eq(PageRequest.of(0, 20))))
          .thenReturn(List.of(acc1, acc2));

      List<Product> result = service.accessoriesFor("IPHONE-15-PRO");

      assertThat(result).containsExactly(acc1);
    }

    @Test
    @DisplayName("canReview: delegates to reviewService")
    void canReview_delegatesToService() {
      when(reviewService.canReview("user@ptv.vn", 1L)).thenReturn(true);

      boolean allowed = service.canReview("user@ptv.vn", 1L);

      assertThat(allowed).isTrue();
      verify(reviewService).canReview("user@ptv.vn", 1L);
    }
  }

  @Nested
  @DisplayName("Promotions & Fit Reasons")
  class PromotionAndFitReasonTests {

    @Test
    @DisplayName("applicablePromotions: filters by SKU and Brand correctly")
    void applicablePromotions_filtersMatchingPromotions() {
      Product product = new Product();
      product.setId(1L);
      product.setSku("APL-IP15P");
      product.setBrand("Apple");

      Promotion promoSku = new Promotion();
      promoSku.setId(100L);
      promoSku.setScopeSkus("APL-IP15P, APL-IP15PM");

      Promotion promoBrand = new Promotion();
      promoBrand.setId(101L);
      promoBrand.setScopeBrand("Apple");

      Promotion promoOtherBrand = new Promotion();
      promoOtherBrand.setId(102L);
      promoOtherBrand.setScopeBrand("Samsung");

      Promotion promoUniversal = new Promotion();
      promoUniversal.setId(103L);

      when(promotions.findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanOrderByEndsAtAsc(
              any(LocalDateTime.class), any(LocalDateTime.class)))
          .thenReturn(List.of(promoSku, promoBrand, promoOtherBrand, promoUniversal));

      List<Promotion> result = service.applicablePromotions(product);

      assertThat(result).contains(promoSku, promoBrand, promoUniversal);
      assertThat(result).doesNotContain(promoOtherBrand);
    }

    @Test
    @DisplayName("usageFitReasons: extracts tags when usageTags are present")
    void usageFitReasons_fromUsageTags() {
      Product product = new Product();
      product.setUsageTags("CAMERA,GAMING,BATTERY,COMPACT,EVERYDAY");

      List<String> reasons = service.usageFitReasons(product);

      assertThat(reasons)
          .contains(
              "Chụp ảnh & quay video sắc nét",
              "Chơi game & xử lý tác vụ nặng mượt mà",
              "Ưu tiên pin bền bỉ cho cả ngày dài",
              "Thiết kế gọn nhẹ, thao tác thoải mái một tay",
              "Học tập, làm việc & giải trí hằng ngày");
    }

    @Test
    @DisplayName("usageFitReasons: falls back to specs when usageTags are empty")
    void usageFitReasons_fallbackToSpecs() {
      Product product = new Product();
      product.setUsageTags(null);
      product.setCamera("48 MP OIS");
      product.setChipset("Apple A17 Pro");
      product.setBattery("4422 mAh");

      List<String> reasons = service.usageFitReasons(product);

      assertThat(reasons)
          .contains(
              "Camera 48 MP OIS",
              "Hiệu năng Apple A17 Pro",
              "Pin 4422 mAh");
    }

    @Test
    @DisplayName("storePolicy: returns existing policy or fresh fallback")
    void storePolicy_returnsSingletonOrFresh() {
      StorePolicy policy = new StorePolicy();
      policy.setId(1L);
      policy.setReturnWindowDays(14);
      when(policies.findById(1L)).thenReturn(Optional.of(policy));

      StorePolicy actual = service.storePolicy();

      assertThat(actual.getReturnWindowDays()).isEqualTo(14);

      when(policies.findById(1L)).thenReturn(Optional.empty());
      StorePolicy fallback = service.storePolicy();
      assertThat(fallback).isNotNull();
      assertThat(fallback.getReturnWindowDays()).isEqualTo(7);
    }
  }
}
