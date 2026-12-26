package com.example.urlshortener.url;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;


public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    Optional<UrlMapping> findByShortCode(String shortCode);

    boolean existsByShortCodeAndOwnerId(String shortCode, Long ownerId);

    @Modifying
    @Transactional
    @Query("""
        UPDATE UrlMapping u SET u.active = false
        WHERE u.shortCode = :code AND u.ownerId = :ownerId AND u.active = true
        """)
    int deactivate(@Param("code") String code, @Param("ownerId") Long ownerId);
}