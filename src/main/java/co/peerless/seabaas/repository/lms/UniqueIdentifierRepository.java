package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.UniqueIdentifierModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UniqueIdentifierRepository extends JpaRepository<UniqueIdentifierModel, UUID> {
}