package com.coffee.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = {"user"})
    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<Order> findAllByOrderByCreatedAtDescIdDesc();

    /** Own order only: another customer's order is simply "not found". */
    @EntityGraph(attributePaths = {"user"})
    Optional<Order> findByIdAndUserId(Long id, Long userId);
}
