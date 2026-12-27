package com.tomato_live.tomato_live.repository;

import com.tomato_live.tomato_live.entity.RiderOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RiderOfferRepository extends JpaRepository<RiderOffer, Long> {

    List<RiderOffer> findByRider_IdAndStatusOrderByCreatedAtDesc(
            Long riderId,
            String status
    );

    List<RiderOffer> findByOrder_Id(Long orderId);

    List<RiderOffer> findByStatusAndExpiresAtLessThanEqual(
            String status,
            LocalDateTime now
    );
}