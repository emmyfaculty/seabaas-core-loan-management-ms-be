package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.lms.OverdraftContractModel;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftContractRepository extends JpaRepository<OverdraftContractModel, UUID> {

        List<OverdraftContractModel> findByAccountUUIDOrderByDateUpdatedDesc(UUID accountUUID);

        Optional<OverdraftContractModel> findByAccountUUIDAndStatus(UUID accountUUID, OverdraftContractStatus status);


        List<OverdraftContractModel> findByAccountUUIDAndStatusIn(UUID accountUUID, List<OverdraftContractStatus> statuses);


        List<OverdraftContractModel> findAllByCustomerId(UUID customerId, Pageable pageable);

        List<OverdraftContractModel> findAllByCustomerId(UUID customerId);

        List<OverdraftContractModel> findByAccountNumberOrderByDateUpdatedDesc(String accountNumber);

        Optional<OverdraftContractModel> findByAccountNumberAndStatus(String accountNumber, String status);

        Page<OverdraftContractModel> findAll(Specification<OverdraftContractModel> spec, Pageable pageable);

        List<OverdraftContractModel> findAllByStatus(OverdraftContractStatus overdraftContractStatus);

        List<OverdraftContractModel> findAllByStatusIn(List<OverdraftContractStatus> statuses);

        List<OverdraftContractModel> findAllByInitiatedById(UUID id, Pageable pageable);

        List<OverdraftContractModel> findAllByApprovedById(UUID id, Pageable pageable);

        long countByStatus(OverdraftContractStatus overdraftContractStatus);

        long countAllByStatus(OverdraftContractStatus active);

        long countAllByStatusIn(List<OverdraftContractStatus> statuses);

}
