package com.example.urlshortener.url;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    Optional<UrlMapping> findByShortCode(String shortCode);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO url_mapping (short_code, long_url)
            VALUES (:code, :longUrl)
            ON CONFLICT (short_code) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("code") String code, @Param("longUrl") String longUrl);
}