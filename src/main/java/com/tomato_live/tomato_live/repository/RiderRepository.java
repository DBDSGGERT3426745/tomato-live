
package com.tomato_live.tomato_live.repository;

import com.tomato_live.tomato_live.entity.Rider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RiderRepository extends JpaRepository<Rider, Long> {

    List<Rider> findByAvailableTrue();

    Optional<Rider> findByAccountId(Long accountId);

    @Query(value = """
            SELECT r.*
            FROM riders r
            WHERE r.available = true
              AND r.latitude IS NOT NULL
              AND r.longitude IS NOT NULL

             AND NOT EXISTS (
                 SELECT 1
                 FROM rider_offers ro
                 WHERE ro.rider_id = r.id
                   AND ro.order_id = :orderId
                   AND (
                       ro.status = 'ACCEPTED'
                       OR (
                           ro.status = 'PENDING'
                           AND ro.expires_at > CURRENT_TIMESTAMP
                       )
                   )
             )

              AND (
                  6371 * 2 * ASIN(
                      SQRT(
                          POWER(SIN(RADIANS(r.latitude - :latitude) / 2), 2)
                          +
                          COS(RADIANS(:latitude))
                          * COS(RADIANS(r.latitude))
                          * POWER(SIN(RADIANS(r.longitude - :longitude) / 2), 2)
                      )
                  )
              ) <= :radiusKm

            ORDER BY (
                6371 * 2 * ASIN(
                    SQRT(
                        POWER(SIN(RADIANS(r.latitude - :latitude) / 2), 2)
                        +
                        COS(RADIANS(:latitude))
                        * COS(RADIANS(r.latitude))
                        * POWER(SIN(RADIANS(r.longitude - :longitude) / 2), 2)
                    )
                )
            )
            LIMIT 1
            """, nativeQuery = true)
    Optional<Rider> findNearestAvailableRider(
            @Param("latitude") Double latitude,
            @Param("longitude") Double longitude,
            @Param("radiusKm") Double radiusKm,
            @Param("orderId") Long orderId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM Rider r
            WHERE r.id = :id
              AND r.available = true
            """)
    Rider findAvailableRiderByIdForUpdate(@Param("id") Long id);
}
