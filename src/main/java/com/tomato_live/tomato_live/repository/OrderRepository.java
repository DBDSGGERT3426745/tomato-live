
package com.tomato_live.tomato_live.repository;

import com.tomato_live.tomato_live.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByCustomerId(Long customerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);
    @EntityGraph(attributePaths = {"items", "restaurant"})
    Optional<Order> findWithItemsById(Long id);
    List<Order> findByRestaurant_Id(Long restaurantId);

    Page<Order> findByCustomerId(Long customerId, Pageable pageable);

    Page<Order> findByRestaurant_Id(Long restaurantId, Pageable pageable);

    Page<Order> findByRider_Account_Id(Long accountId, Pageable pageable);

    Optional<Order> findByIdempotencyKey(String idempotencyKey);
}
