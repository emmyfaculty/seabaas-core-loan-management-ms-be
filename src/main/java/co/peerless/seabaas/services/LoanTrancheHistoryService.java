package co.peerless.seabaas.services;

import co.peerless.seabaas.dto.response.LoanTrancheHistoryResponseDto;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class LoanTrancheHistoryService {

    private final LoanTranchRepository loanTranchRepository;
    private final LoanRequestRepository loanRequestRepository;

    public LoanTrancheHistoryService(LoanTranchRepository loanTranchRepository,
                                     LoanRequestRepository loanRequestRepository) {
        this.loanTranchRepository = loanTranchRepository;
        this.loanRequestRepository = loanRequestRepository;
    }

    public LoanTrancheHistoryResponseDto getLoanTrancheHistory(UUID requestId) {
        LoanRequestModel loanRequest = loanRequestRepository.findByRequestId(requestId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Loan request with requestId: " + requestId + " not found"));

        if (!loanRequest.isTranchedDisbursementEnabled()
                || !DisbursementMethodEnum.TRANCHE_DISBURSEMENT.equals(loanRequest.getDisburseMethod())) {
            throw new BadRequestException("Loan tranche history is only available for tranche disbursement requests");
        }

        List<LoanTranchModel> tranches = loanTranchRepository.findAllByRequestIdOrderByTranchIdAsc(requestId);
        List<LoanTrancheHistoryResponseDto.TrancheHistoryItem> trancheItems = new ArrayList<>();
        BigDecimal totalTranchAmount = BigDecimal.ZERO;
        BigDecimal totalDisbursedAmount = BigDecimal.ZERO;

        for (LoanTranchModel tranche : tranches) {
            LoanTrancheHistoryResponseDto.TrancheHistoryItem dto = new LoanTrancheHistoryResponseDto.TrancheHistoryItem();
            BeanUtils.copyProperties(tranche, dto);

            BigDecimal trancheAmount = tranche.getAmount() == null ? BigDecimal.ZERO : tranche.getAmount();
            totalTranchAmount = totalTranchAmount.add(trancheAmount);

            BigDecimal disbursedAmount = isDisbursedTranche(tranche) ? trancheAmount : BigDecimal.ZERO;
            totalDisbursedAmount = totalDisbursedAmount.add(disbursedAmount);

            dto.setDisbursedAmount(disbursedAmount);
            dto.setDisbursed(tranche.isDisbursed());
            dto.setTransactionReversed(tranche.isTransactionReversed());

            trancheItems.add(dto);
        }

        LoanTrancheHistoryResponseDto response = new LoanTrancheHistoryResponseDto();
        response.setTrancheRepaymentStrategy(loanRequest.getTrancheRepaymentStrategy());
        response.setTotalTranchAmount(totalTranchAmount);
        response.setTotalDisbursedAmount(totalDisbursedAmount);
        response.setBalanceAmount(totalTranchAmount.subtract(totalDisbursedAmount));
        response.setTranches(trancheItems);

        return response;
    }

    private boolean isDisbursedTranche(LoanTranchModel tranche) {
        return DisbursementStatusEnum.DISBURSED.equals(tranche.getDisbursementStatus())
                && LoanStatus.APPROVED.equals(tranche.getTranchStatus());
    }
}
