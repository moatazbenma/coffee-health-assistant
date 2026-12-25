package com.coffee.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByAvailableTrueOrderByNameAsc();

    List<Product> findByAvailableTrueAndCategoryOrderByNameAsc(Category category);

    List<Product> findAllByOrderByNameAsc();

    Optional<Product> findByIdAndAvailableTrue(Long id);
}
