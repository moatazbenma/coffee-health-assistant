package com.coffee.product;

import com.coffee.common.ApiException;
import com.coffee.order.OrderItemRepository;
import com.coffee.product.ProductDtos.ProductDto;
import com.coffee.product.ProductDtos.ProductRequest;
import com.coffee.recommendation.RecommendationHistoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository products;
    private final OrderItemRepository orderItems;
    private final RecommendationHistoryRepository recommendationHistory;

    public ProductService(ProductRepository products, OrderItemRepository orderItems,
                          RecommendationHistoryRepository recommendationHistory) {
        this.products = products;
        this.orderItems = orderItems;
        this.recommendationHistory = recommendationHistory;
    }

    /** Public menu: only available products, sorted by name, optionally one category. */
    @Transactional(readOnly = true)
    public List<ProductDto> listAvailable(Category category) {
        List<Product> found = category == null
                ? products.findByAvailableTrueOrderByNameAsc()
                : products.findByAvailableTrueAndCategoryOrderByNameAsc(category);
        return found.stream().map(ProductDto::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductDto getAvailable(long id) {
        return products.findByIdAndAvailableTrue(id)
                .map(ProductDto::from)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
    }

    @Transactional(readOnly = true)
    public List<ProductDto> listAll() {
        return products.findAllByOrderByNameAsc().stream().map(ProductDto::from).toList();
    }

    @Transactional
    public ProductDto create(ProductRequest request) {
        return ProductDto.from(products.save(new Product(request)));
    }

    /** Old orders keep their own copy of name, price and caffeine, so they do not change. */
    @Transactional
    public ProductDto update(long id, ProductRequest request) {
        Product product = load(id);
        product.update(request);
        return ProductDto.from(product);
    }

    @Transactional
    public ProductDto setAvailable(long id, boolean available) {
        Product product = load(id);
        product.setAvailable(available);
        return ProductDto.from(product);
    }

    /**
     * A product that appears in any order or in recommendation history is never deleted
     * (turn it unavailable instead).
     */
    @Transactional
    public void delete(long id) {
        Product product = load(id);
        if (orderItems.existsByProductId(id) || recommendationHistory.existsByProductId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_HAS_ORDERS",
                    "This product has orders or recommendation history; make it unavailable instead.");
        }
        products.delete(product);
    }

    private Product load(long id) {
        return products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found"));
    }
}
