package com.bazaratech.seabaas;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.LoanService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.modelmapper.ModelMapper;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LoanServiceTest {
    @Mock
    private LoanRepository loanRepository;

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private LoanService loanService;

    @Test
    void testCreateLoan() {
        // Arrange
        LoanDto loan = new LoanDto(); // Set up Loan object

        // Mock the behavior of the loanRepository
        //Mockito.when(loanRepository.save(Mockito.any(LoanModel.class))).thenReturn(loan);

        // Act
        LoanDto createdLoan = loanService.createLoan(loan).getData();

        // Assert
        assertEquals(loan, createdLoan);
    }

    @Test
    void testUpdateLoan() {
        // Arrange
        String loanId = "123e4567-e89b-12d3-a456-426614174000";
        LoanDto existingLoan = null;
        try {
            existingLoan = new ObjectMapper().readValue("{\n" +
                    "    \"id\": \"123e4567-e89b-12d3-a456-426614174000\",\n" +
                    "    \"customerName\": \"John Doe\",\n" +
                    "    \"customerId\": \"456e7890-e12b-34c5-d678-901223450000\",\n" +
                    "    \"acctNo\": \"ACCT123556723\",\n" +
                    "    \"bvn\": \"123456789\",\n" +
                    "    \"productPurpose\": \"Home Loan\",\n" +
                    "    \"principal\": 10000.00,\n" +
                    "    \"interestRate\": 5,\n" +
                    "    \"tenorValue\": 12,\n" +
                    "    \"tenorPeriod\": \"Months\",\n" +
                    "    \"isMoratoriumReq\": true,\n" +
                    "    \"moratoriumValue\": 3,\n" +
                    "    \"moratoriumPeriod\": \"Months\",\n" +
                    "    \"moratoriumDuration\": \"Fixed\",\n" +
                    "    \"isGraceReq\": false,\n" +
                    "    \"graceValue\": 0,\n" +
                    "    \"gracePeriod\": \"Days\",\n" +
                    "    \"disburseMethd\": \"Wire Transfer\",\n" +
                    "    \"disburseAcct\": \"123-456-789\",\n" +
                    "    \"disburseDate\": \"2022-03-01T10:00:00Z\",\n" +
                    "    \"otherAcctNo\": \"OTHERACCT456\",\n" +
                    "    \"isDisburseNotReq\": false,\n" +
                    "    \"notificationChannel\": \"Email\",\n" +
                    "    \"repaymentChannel\": \"Bank Transfer\",\n" +
                    "    \"repaymentSource\": \"Salary Deduction\",\n" +
                    "    \"repaymentAcct\": \"789-123-456\",\n" +
                    "    \"status\": \"Approved\",\n" +
                    "    \"tenantId\": \"tenant-123\",\n" +
                    "    \"createdBy\": \"Admin\",\n" +
                    "    \"createdById\": \"789e0123-456f-789g-012h-345i67890000\",\n" +
                    "    \"dateCreated\": \"2022-03-01T09:45:00Z\",\n" +
                    "    \"lastModifiedById\": \"987i6543-210h-987g-654f-321e01234567\",\n" +
                    "    \"lastModifiedBy\": \"Editor\",\n" +
                    "    \"lastModifiedDate\": \"2022-03-02T11:30:00Z\",\n" +
                    "    \"approvedBy\": \"Supervisor\",\n" +
                    "    \"approvedById\": \"876j5432-109k-876l-543m-210n98765432\",\n" +
                    "    \"approvedDate\": \"2022-03-03T08:15:00Z\",\n" +
                    "    \"deletedDate\": null,\n" +
                    "    \"deletedById\": null,\n" +
                    "    \"deleteBy\": null,\n" +
                    "    \"requestStatus\": \"Active\",\n" +
                    "    \"equityContribution\": 1500,\n" +
                    "    \"repaymentFrequency\": \"Monthly\",\n" +
                    "    \"repaymentFrequencyPeriod\": \"Months\",\n" +
                    "    \"repaymentFrequencyStartDate\": \"2022-03-01\",\n" +
                    "    \"repaymentFrequencyValue\": \"1\",\n" +
                    "    \"repaymentPattern\": \"Fixed\",\n" +
                    "    \"disbursementAccountLedgerId\": \"ledger-789\",\n" +
                    "    \"customerCategory\": \"Regular\",\n" +
                    "    \"loanAccount\": \"LOAN-789\",\n" +
                    "    \"oldData\": null,\n" +
                    "    \"isNotificationEnabled\": true,\n" +
                    "    \"supportingDocument\": \"path/to/document.pdf\",\n" +
                    "    \"loanRepaymentActivityCollection\": [],\n" +
                    "    \"interestAccrualActivityCollection\": [],\n" +
                    "    \"loanAssetCollection\": [],\n" +
                    "    \"productId\": {\n" +
                    "        \"id\": \"98765432-1098-7654-3210-987654321000\",\n" +
                    "        \"productName\": \"Home Loan\",\n" +
                    "        \"productType\": \"Mortgage\"\n" +
                    "    },\n" +
                    "    \"loanDefaulters\": null,\n" +
                    "    \"loanReconciliationActivityCollection\": [],\n" +
                    "    \"loanRepaymentScheduleCollection\": [],\n" +
                    "    \"disburseLoanDetailsCollection\": [],\n" +
                    "    \"loanActivityCollection\": []\n" +
                    "}", LoanDto.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        LoanDto updatedLoan = null;
        try {
            updatedLoan = new ObjectMapper().readValue("{\n" +
                    "    \"id\": \"123e4567-e89b-12d3-a456-426614174000\",\n" +
                    "    \"customerName\": \"John Doe\",\n" +
                    "    \"customerId\": \"456e7890-e12b-34c5-d678-901223450000\",\n" +
                    "    \"acctNo\": \"ACCT123556723\",\n" +
                    "    \"bvn\": \"1234567894\",\n" +
                    "    \"productPurpose\": \"Study Loan\",\n" +
                    "    \"principal\": 10000.00,\n" +
                    "    \"interestRate\": 5,\n" +
                    "    \"tenorValue\": 12,\n" +
                    "    \"tenorPeriod\": \"Months\",\n" +
                    "    \"isMoratoriumReq\": true,\n" +
                    "    \"moratoriumValue\": 4,\n" +
                    "    \"moratoriumPeriod\": \"Months\",\n" +
                    "    \"moratoriumDuration\": \"Fixed\",\n" +
                    "    \"isGraceReq\": false,\n" +
                    "    \"graceValue\": 0,\n" +
                    "    \"gracePeriod\": \"Days\",\n" +
                    "    \"disburseMethd\": \"Wire Transfer\",\n" +
                    "    \"disburseAcct\": \"123-456-789\",\n" +
                    "    \"disburseDate\": \"2022-03-01T10:00:00Z\",\n" +
                    "    \"otherAcctNo\": \"OTHERACCT456\",\n" +
                    "    \"isDisburseNotReq\": false,\n" +
                    "    \"notificationChannel\": \"Email\",\n" +
                    "    \"repaymentChannel\": \"Bank Transfer\",\n" +
                    "    \"repaymentSource\": \"Salary Deduction\",\n" +
                    "    \"repaymentAcct\": \"789-123-456\",\n" +
                    "    \"status\": \"Approved\",\n" +
                    "    \"tenantId\": \"tenant-123\",\n" +
                    "    \"requestStatus\": \"Active\",\n" +
                    "    \"equityContribution\": 1500,\n" +
                    "    \"repaymentFrequency\": \"Monthly\",\n" +
                    "    \"repaymentFrequencyPeriod\": \"Months\",\n" +
                    "    \"repaymentFrequencyStartDate\": \"2022-03-01\",\n" +
                    "    \"repaymentFrequencyValue\": \"1\",\n" +
                    "    \"repaymentPattern\": \"Fixed\",\n" +
                    "    \"disbursementAccountLedgerId\": \"ledger-789\",\n" +
                    "    \"customerCategory\": \"Regular\",\n" +
                    "    \"loanAccount\": \"LOAN-789\",\n" +
                    "    \"oldData\": null,\n" +
                    "    \"isNotificationEnabled\": true,\n" +
                    "    \"supportingDocument\": \"path/to/document.pdf\",\n" +
                    "}", LoanDto.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        // Mock the behavior of the loanRepository
        Mockito.when(loanRepository.findById(UUID.fromString(loanId))).thenReturn(Optional.of(modelMapper.map(existingLoan,LoanModel.class)));
        Mockito.when(loanRepository.save(Mockito.any(LoanModel.class))).thenReturn(modelMapper.map(existingLoan,LoanModel.class));

        // Act
        LoanDto updatedLoanResult = loanService.updateLoan(loanId, updatedLoan).getData();

        // Assert
        assertEquals(existingLoan, updatedLoanResult);

        // Verify that save method was called
        Mockito.verify(loanRepository, Mockito.times(1)).save(Mockito.any(LoanModel.class));
    }

    @Test
    void testUpdateLoanWhenLoanNotFound() {
        // Arrange
        String loanId = "123e4567-e89b-12d3-a456-426614174001";
        LoanModel updatedLoan = new LoanModel(); // Set up your updated Loan object

        // Mock the behavior of the loanRepository
        Mockito.when(loanRepository.findById(UUID.fromString(loanId))).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class, () -> loanService.updateLoan(loanId, modelMapper.map(updatedLoan,LoanDto.class)));
    }
}
