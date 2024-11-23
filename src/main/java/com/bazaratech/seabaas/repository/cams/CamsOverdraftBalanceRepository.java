package com.bazaratech.seabaas.repository.cams;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.query.Procedure;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.cams.CamsOverdraftBalanceModel;

import feign.Param;


@Repository
public interface CamsOverdraftBalanceRepository extends JpaRepository<CamsOverdraftBalanceModel, Long> {
    @Procedure(name = "CamsOverdraftBalanceModel.getCamsOverdraftBalance")
    CamsOverdraftBalanceModel getCamsOverdraftBalance(@Param("accountnumber") String accountnumber);

}
