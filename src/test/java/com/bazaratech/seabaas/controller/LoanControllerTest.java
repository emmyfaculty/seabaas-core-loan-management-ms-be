//package com.bazaratech.seabaas.controller;
//
//import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
//import com.bazaratech.seabaas.client.user.DecodeDto;
//import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
//import com.bazaratech.seabaas.client.user.UserProfileDto;
//import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
//import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
//import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
//import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
//import com.bazaratech.seabaas.enums.LoanTypesEnum;
//import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
//import com.bazaratech.seabaas.services.LoanService;
//import jakarta.servlet.http.HttpServletRequest;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.MockitoAnnotations;
//import org.springframework.data.domain.Page;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.validation.BindingResult;
//import org.springframework.validation.ObjectError;
//
//import java.util.Collections;
//import java.util.List;
//import java.util.UUID;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertNotNull;
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.when;
//
//class LoanControllerTest {
//
//    @InjectMocks
//    private LoanController loanController;
//
//    @Mock
//    private LoanService loanService;
//    @Mock
//    private HttpServletRequest httpServletRequest;
//
//    @Mock
//    private AuthTokenValidatorService tokenValidationService;
//
//    @Mock
//    private RetrieveUserDetailsService retrieveUserDetailsService;
//
//    @BeforeEach
//    void setUp() {
//        MockitoAnnotations.openMocks(this);
//    }
//    DecodeDto decodeDto = new DecodeDto();
//
//    //@Test
//    void testCreateLoanWithValidTokenAndValidRequest() {
//        String accessToken = "validToken";
//        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
//        decodeDto.setToken(accessToken);
//        UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto,accessToken);
//
//        //when(tokenValidationService.isTokenInvalid(anyString())).thenReturn(false);
//
//        LoanResponseBodyDto loanResponseBodyDto = new LoanResponseBodyDto();
//        when(loanService.createLoan(request)).thenReturn(new ResponseBodyWrapperDto<>(createResponseStatus(),loanResponseBodyDto));
//
//        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> responseEntity = loanController.create( request, null,LoanTypesEnum.INDIVIDUAL);
//
//        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
//        assertNotNull(responseEntity.getBody());
//        assertEquals(loanResponseBodyDto, responseEntity.getBody().getData());
//    }
//
//    @Test
//    void testCreateLoanWithValidationErrors() {
//        String token = "validToken";
//        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
//        BindingResult result = mock(BindingResult.class);
//        when(result.hasErrors()).thenReturn(true);
//        when(result.getAllErrors()).thenReturn(Collections.singletonList(new ObjectError("", "Validation Error")));
//
//        ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> responseEntity = loanController.create(request, result, LoanTypesEnum.INDIVIDUAL);
//
//        assertNotNull(responseEntity.getBody());
//        assertNotNull(responseEntity.getBody().getStatus());
//        assertEquals("1", responseEntity.getBody().getStatus().getStatusCode());
//        assertNotNull(responseEntity.getBody().getStatus().getStatusDesc());
//    }
//
//
//    @Test
//    void testGetAllLoansWithValidToken() {
//        UUID userId = UUID.randomUUID();
//        String username = "testUser";
//        String accessToken = "validToken";
//        boolean isLoanRecord = true;
//
//        //when(tokenValidationService.isTokenInvalid(anyString())).thenReturn(false);
//        UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto,accessToken);
//        decodeDto.setToken(accessToken);
//
//        ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> responseEntity = loanController.getAllLoans(0, 0, null,isLoanRecord);
//        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
//
//    }
//
//    //@Test
//    void testFilterLoansWithInvalidToken() {
//        UUID loanId = UUID.randomUUID();
//        UUID productId = null;
//        UUID userId = UUID.randomUUID();
//        String username = "testUser";
//        String accessToken = "invalidToken";
//
//        //when(tokenValidationService.isTokenInvalid(anyString())).thenReturn(true);
//
//        assertThrows(UnAuthorizedAccess.class,
//                () -> loanController.filterLoans(loanId, productId,null));
//    }
//
//    @Test
//    void testFilterLoansWithEmptyLoanIdAndProductId() {
//        UUID loanId = null;
//        UUID productId = null;
//        UUID userId = UUID.randomUUID();
//        String username = "testUser";
//        String accessToken = "validToken";
//        decodeDto.setToken(accessToken);
//        //when(tokenValidationService.isTokenInvalid(anyString())).thenReturn(false);
//
//        ResponseEntity<ResponseBodyWrapperDto<List<LoanResponseBodyDto>>> responseEntity = loanController.filterLoans(loanId, productId,null);
//
//        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());
//        assertNotNull(responseEntity.getBody());
//        assertNotNull(responseEntity.getBody().getStatus());
//        assertEquals("1", responseEntity.getBody().getStatus().getStatusCode());
//        assertEquals("Both loanId and productId cannot be empty", responseEntity.getBody().getStatus().getStatusDesc());
//        assertNull(responseEntity.getBody().getData());
//    }
//
//    private ResponseStatusDto createResponseStatus() {
//        ResponseStatusDto statusDto = new ResponseStatusDto();
//        statusDto.setStatusCode("0");
//        statusDto.setStatusDesc("Success");
//
//        return statusDto;
//    }
//
//}
