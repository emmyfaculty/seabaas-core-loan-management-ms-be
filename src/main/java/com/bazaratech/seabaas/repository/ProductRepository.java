package com.bazaratech.seabaas.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.ProductModel;

@Repository
public interface ProductRepository extends JpaRepository<ProductModel, UUID> {
  
}
