package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateChargeAndTaxModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanModel;
import com.bazaratech.seabaas.model.ChargeAndTaxModel;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CorporateChargesAndTaxesRepository extends JpaRepository<CorporateChargeAndTaxModel, UUID> {

    List<CorporateChargeAndTaxModel> findByLoanId(CorporateLoanModel loanId);
}
