package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanActorModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanActorsRepository extends JpaRepository<LoanActorModel, UUID> {

    List<LoanActorModel> findAllByRequestId(UUID requestId);
}
