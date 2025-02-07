package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.ProductModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;


@Repository
public interface ProductRepository extends JpaRepository<ProductModel, UUID> {

}