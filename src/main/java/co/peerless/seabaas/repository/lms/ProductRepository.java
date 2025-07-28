package co.peerless.seabaas.repository.lms;


import co.peerless.seabaas.model.lms.ProductModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<ProductModel, UUID> {
    @Query(value = "SELECT * FROM \"cf_Product\" WHERE \"Id\" = :productId AND \"IsActive\" = true", nativeQuery = true)
    Optional<ProductModel> findByIdAndIsActive(@Param("productId") UUID productId);
}
