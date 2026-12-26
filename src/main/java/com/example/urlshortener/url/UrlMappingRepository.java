package com.example.urlshortener.url;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    Optional<UrlMapping> findByShortCode(String shortCode);
}