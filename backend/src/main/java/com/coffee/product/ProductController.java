package com.coffee.product;

import com.coffee.product.ProductDtos.ProductDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/** Public menu (no login needed). Only available products are shown. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** An unknown category value gives 400 VALIDATION_ERROR (type mismatch handler). */
    @GetMapping
    public List<ProductDto> list(@RequestParam(required = false) Category category) {
        return productService.listAvailable(category);
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return Arrays.asList(Category.values());
    }

    @GetMapping("/{id}")
    public ProductDto get(@PathVariable long id) {
        return productService.getAvailable(id);
    }
}
