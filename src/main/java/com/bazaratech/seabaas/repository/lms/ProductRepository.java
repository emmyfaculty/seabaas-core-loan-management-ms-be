package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {
    @Query("SELECT p FROM Product p WHERE p.id = :uuid AND p.isActive = true")
    Optional<Product> findByIdAndIsActive(@Param("uuid") UUID uuid);
}
