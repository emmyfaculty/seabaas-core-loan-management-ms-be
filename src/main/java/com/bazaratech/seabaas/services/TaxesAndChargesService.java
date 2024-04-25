package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.ChargeAndTaxDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.repository.ChargesAndTaxesRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.getUserDetails;

@Service
@Slf4j
public class TaxesAndChargesService {

    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final LoanService loanService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    @Autowired
    public TaxesAndChargesService(final ChargesAndTaxesRepository chargesAndTaxesRepository,
                                  final LoanService loanService, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
        this.loanService = loanService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @Transactional
    public ResponseBodyWrapperDto<List<ChargeAndTaxDto>> retrieveChargesAndTaxesByLoanId(UUID loanId, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        UserProfileDto userProfile = getUserDetails(retrieveUserDetailsService, token);

        if (loanService.getLoanByLoanIdIfPresent(loanId).isPresent()) {
            List<ChargeAndTaxDto> existingLoan = chargesAndTaxesRepository.findByLoanId(loanService.getLoanByLoanIdIfPresent(loanId).get())
                    .stream().map(model -> {
                        loanService.recordSystemsAuditEvent(request, userProfile,"retrieveChargesAndTaxesByLoanId", model.getId(), LoanActivityState.RETRIEVE, httpServletRequest);

                        return ChargeAndTaxDto.builder()
                                .id(model.getId())
                                .loanId(model.getLoanId().getLoanId().toString())
                                .chargeType(model.getChargeType())
                                .charge(model.getCharge())
                                .chargeAmountType(model.getChargeAmountType())
                                .percentCharge(model.getPercentCharge())
                                .name(model.getName())
                                .description(model.getDescription())
                                .chargeTaxRequestJson(model.getChargeTaxRequestJson())
                                .chargeTaxResponseJson(model.getChargeTaxResponseJson())
                                .ledger(model.getLedger())
                                .createdBy(model.getCreatedBy())
                                .dateCreated(model.getDateCreated())
                                .lastModifiedBy(model.getLastModifiedBy())
                                .lastModifiedDate(model.getLastModifiedDate())
                                .isJournalPosted(model.isJournalPosted())
                                .transactionReversed(model.isTransactionReversed())
                                .transactionResponseBody(model.getTransactionResponseBody())
                                .approvedBy(model.getApprovedBy())
                                .build();
                    }).toList();


            if (existingLoan.isEmpty())
                throw new NotFoundException("Charges or Taxes charged on loan id: " + loanId + " not found");

            return new ResponseBodyWrapperDto<>(loanService.createResponseStatusDto(), existingLoan);
        } else {
            throw new NotFoundException("Loan with loan id: " + loanId + " not found");
        }
    }
}
