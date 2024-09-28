package com.bazaratech.seabaas;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.repository.OverdraftContractRepository;
import com.bazaratech.seabaas.repository.OverdraftSessionRepository;
import com.bazaratech.seabaas.services.EODOverdraftService;
import com.bazaratech.seabaas.services.OverdraftService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OverdraftCapitalisationTest {

    @InjectMocks
    private EODOverdraftService eodOverdraftService;

    @Mock
    private AccountRetrieverClient accountRetrieverClient;

    @Mock
    private OverdraftSessionRepository overdraftSessionRepository;

    @Mock
    private OverdraftContractRepository overdraftContractRepository;

    @Mock
    private AccountManagementClient accountManagementClient;

    @Mock
    private OverdraftService overdraftService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    private OverdraftContractModel overdraftContractModel;
    private OverdraftSessionModel overdraftSessionModel;

    AccountRetrieverResponseDto.AccountValue value;

    @BeforeEach
    public void setUp() {
        SecurityContextHolder.setContext(securityContext);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getCredentials()).thenReturn("mocked-token");

        overdraftContractModel = new OverdraftContractModel();
        overdraftContractModel.setId(UUID.randomUUID());
        overdraftContractModel.setAccountNumber("1234567890");
        overdraftContractModel.setCustomerId(UUID.randomUUID());
        overdraftContractModel.setMinPrincipalLimit(BigDecimal.valueOf(1000));
        overdraftContractModel.setMaxPrincipalLimit(BigDecimal.valueOf(5000));
        overdraftContractModel.setAccountUUID(UUID.randomUUID());

        overdraftSessionModel = new OverdraftSessionModel();
        overdraftSessionModel.setAccruedInterest(BigDecimal.valueOf(100));
        overdraftSessionModel.setPenalty(BigDecimal.valueOf(50));
        overdraftSessionModel.setTaxesAndCharges(BigDecimal.valueOf(30));
        overdraftSessionModel.setPrincipal(BigDecimal.valueOf(200));
    }

    @Test
    public void testOverdraftCapitalisation_Success() throws JsonProcessingException {
        AccountRetrieverResponseDto mockAccountResponse = new AccountRetrieverResponseDto();

        AccountRetrieverResponseDto.AccountValue value = new AccountRetrieverResponseDto.AccountValue();

        value.setAccountUUID(UUID.randomUUID());
        value.setAccountId(1234567890);
        value.setAccountCategory(10);
        value.setAccountName("TEST ACCOUNT");
        value.setAccountType("CUR");
        value.setAvailableBalance(BigDecimal.valueOf(30000));
        value.setMinBalance(BigDecimal.valueOf(100));
        value.setOverDraftLimit(BigDecimal.valueOf(20000));

        mockAccountResponse.setValue(value);

        ResponseEntity<AccountRetrieverResponseDto> mockResponseEntity = ResponseEntity.ok(mockAccountResponse);

        when(accountRetrieverClient.fetchAccountDetails(anyString(), anyString()))
                .thenReturn(mockResponseEntity);

        when(overdraftSessionRepository.findByOverdraftIdAndStatus(any(UUID.class), anyString()))
                .thenReturn(Optional.of(overdraftSessionModel));

        eodOverdraftService.overdraftCapitalisation(overdraftContractModel, LocalDate.now());

        verify(overdraftContractRepository, times(1)).save(any(OverdraftContractModel.class));

        verify(overdraftService, times(1)).registerOverdraftTransaction(any(OverdraftTransactionDto.class));
    }

    @Test
    public void testOverdraftCapitalisation_NoActiveOverdraftSession() {
        AccountRetrieverResponseDto mockAccountResponse = new AccountRetrieverResponseDto();
        mockAccountResponse.setValue(value);
        ResponseEntity<AccountRetrieverResponseDto> mockResponseEntity = ResponseEntity.ok(mockAccountResponse);
        when(accountRetrieverClient.fetchAccountDetails(anyString(), anyString()))
                .thenReturn(mockResponseEntity);

        assertThrows(NotFoundException.class, () -> eodOverdraftService.overdraftCapitalisation(overdraftContractModel, LocalDate.now()));
    }

    @Test
    public void testOverdraftCapitalisation_AccountNotFound() {
        AccountRetrieverResponseDto mockAccountResponse = new AccountRetrieverResponseDto();
        mockAccountResponse.setValue(null);
        ResponseEntity<AccountRetrieverResponseDto> mockResponseEntity = ResponseEntity.ok(mockAccountResponse);
        when(accountRetrieverClient.fetchAccountDetails(anyString(), anyString()))
                .thenReturn(mockResponseEntity);

        assertThrows(NotFoundException.class, () -> eodOverdraftService.overdraftCapitalisation(overdraftContractModel, LocalDate.now()));
    }
}
