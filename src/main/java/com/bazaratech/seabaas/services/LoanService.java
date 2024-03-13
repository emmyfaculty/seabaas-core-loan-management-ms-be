package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.DisbursementMethodRepository;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.ProductRepository;
import com.bazaratech.seabaas.repository.SystemEventsAuditRepository;
import com.bazaratech.seabaas.util.LoanAccountNumberGenerator;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.google.gson.Gson;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class LoanService {
    private final LoanRepository loanRepository;
    private final ProductRepository productRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
    private final DisbursementMethodService disbursementMethodService;
    private final InterestAccrualOptionsService interestAccrualOptionsService;
    private final SystemEventsAuditService systemEventsAuditService;

    @Autowired
    public LoanService(LoanRepository loanRepository, ProductRepository productRepository, LoanActivityRepository loanActivityRepository, ModelMapper modelMapper, DisbursementMethodService disbursementMethodService, DisbursementMethodRepository disbursementMethodRepository, InterestAccrualOptionsService interestAccrualOptionsService, SystemEventsAuditService systemEventsAuditService, SystemEventsAuditRepository systemEventsAuditRepository) {
        this.loanRepository = loanRepository;
        this.productRepository = productRepository;
        this.loanActivityRepository = loanActivityRepository;
        this.modelMapper = modelMapper;
        this.disbursementMethodService = disbursementMethodService;
        this.interestAccrualOptionsService = interestAccrualOptionsService;
        this.systemEventsAuditService = systemEventsAuditService;
    }

    public ResponseBodyWrapperDto<LoanDto> createLoan(LoanDto newLoan) {
        //retrieving the product to validate all the product related checks before creating the loan
        Optional<ProductModel> productOptional = productRepository.findById(newLoan.getProductId());
        productOptional.orElseThrow(() ->
                new NotFoundException("Product with product Id:" + newLoan.getProductId() + " not found"));

        //check if the loan amount is within the product minimum and maximum loan principal
        if (isPrincipalAmountWithinProductMinAndMax(newLoan, productOptional.get())) {
            //check if the loan tenor is within the product minimum and maximum loan tenor
            if (isLoanTenorWithinProductMinAndMax(newLoan, productOptional.get())) {
                //check if the loan interest rate is within the product minimum and maximum loan interest rate
                if (isInterestRateWithinProductMinAndMax(newLoan, productOptional.get())) {
                    LoanModel loanModel = modelMapper.map(newLoan, LoanModel.class);
                    loanModel.setCreatedById(newLoan.getCreatedById());
                    loanModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(newLoan.getTenorPeriod())));
                    loanModel.setCreatedBy(newLoan.getCreatedBy());
                    loanModel.setDateCreated(getCurrentTimestamp());
                    loanModel.setApplicationStage(LoanActivityState.INITIATION);
                    loanModel.setDisbursementAccountSource(newLoan.getDisbursementAccountSource());
                    //validate disbursement details
                    boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(UUID.fromString(newLoan.getDisburseMethd()));

                    if ((newLoan.getDisburseDate() == null || newLoan.getDisburseDate().toString().isEmpty()) && disbursementStatus){
                        throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                    }

                    if (!productOptional.get().getCurrency().equalsIgnoreCase(newLoan.getCurrency()))
                        throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                    loanModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                    LoanModel res = loanRepository.save(loanModel);

                    //log loan activities
                    logLoanActivities(res, LoanActivityState.INITIATION,"createLoan");
                    recordSystemsAuditEvent(newLoan, "createLoan", res.getLoanId(),LoanActivityState.INITIATION);

                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), convertModelToDto(res));
                } else {
                    throw new BadRequestException("Loan interest rate is outside the range of the product minimum and the product maximum");
                }
            } else {
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    public ResponseBodyWrapperDto<LoanDto> requestLoanApproval(UUID loanId, LoanDto loanDetails){
            LoanModel loan = loanRepository.findByLoanId(loanId)
                    .orElseThrow(() -> new NotFoundException("No loan with loan id: " + loanId + " found"));

            if (loan.getApplicationStage().equals(LoanActivityState.INITIATION)) {
                loan.setApplicationStage(LoanActivityState.PENDING);

                LoanModel result = loanRepository.save(loan);
                logLoanActivities(result, LoanActivityState.PENDING,"requestLoanApproval");
                recordSystemsAuditEvent(loanDetails, "requestLoanApproval", loanId,LoanActivityState.PENDING);

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), convertModelToDto(result));
            }else {
                throw new BadRequestException("No loan with loan id: "+loanId+" in the requested state");
            }
    }

    public ResponseBodyWrapperDto<LoanDto> updateLoan(UUID loanId, LoanDto updatedLoan) {
            Optional<ProductModel> productOptional = productRepository.findById(updatedLoan.getProductId());

            if (productOptional.isEmpty())
                throw new NotFoundException("Product with product Id:" + updatedLoan.getProductId() + " not found");

            Optional<LoanModel> existingLoanOptional = loanRepository.findByLoanId(loanId);

            if (existingLoanOptional.isEmpty())
                throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");

            LoanModel existingLoan = existingLoanOptional.get();
            // Copy non-null properties from updatedLoan to existingLoan
            BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));

            if (updatedLoan.getPrincipal() != null && isPrincipalAmountWithinProductMinAndMax(updatedLoan, productOptional.get())) {
                //check if the loan tenor is within the product minimum and maximum loan tenor
                if (isLoanTenorWithinProductMinAndMax(updatedLoan, productOptional.get())) {
                    //check if the loan interest rate is within the product minimum and maximum loan interest rate
                    if (isInterestRateWithinProductMinAndMax(updatedLoan, productOptional.get())) {

                        //validate disbursement details
                        boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(UUID.fromString(updatedLoan.getDisburseMethd()));

                        if ((updatedLoan.getDisburseDate() == null || updatedLoan.getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                            throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                        }

                        LoanModel updated = loanRepository.save(existingLoan);

                        logLoanActivities(updated, LoanActivityState.UPDATES, "updateLoan");
                        recordSystemsAuditEvent(updatedLoan, "updateLoan", loanId,LoanActivityState.UPDATES);

                        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), convertModelToDto(updated));
                    } else {
                        throw new BadRequestException("Loan interest rate is less than the product minimum or greater than the product maximum");
                    }
                } else {
                    throw new BadRequestException("Loan tenor is less than the product minimum or greater than the product maximum");
                }
            } else {
                throw new BadRequestException("Loan amount is less than the product minimum or greater than the product maximum");
            }
    }

    @Transactional
    public ResponseBodyWrapperDto<LoanDto> approveLoan(UUID loanId, LoanDto loan){
        String loanAccount = LoanAccountNumberGenerator
                .generateLoanAccountNumber(loan.getDateCreated(),
                        loan.getCustomerId(),
                        loan.getPrincipal(),
                        loan.getCurrency(),
                        loan.getProductId(), loanId);

        LoanModel existingLoan = loanRepository.findById(loanId)
                .orElseThrow( ()-> new NotFoundException("Loan with Loan Id:" + loanId+ " not found"));

        if(existingLoan.getApplicationStage().equals(LoanActivityState.PENDING) ) {

            existingLoan.setLoanAccount(loanAccount);
            existingLoan.setApprovedBy(loan.getApprovedBy());
            existingLoan.setApprovedById(loan.getApprovedById()); // update with userId
            existingLoan.setApprovedDate(getCurrentTimestamp());
            existingLoan.setApplicationStage(LoanActivityState.APPROVAL);

            LoanModel updated = loanRepository.save(existingLoan);

            logLoanActivities(updated, LoanActivityState.APPROVAL, "approveLoan");
            recordSystemsAuditEvent(loan, "approveLoan", loanId,LoanActivityState.APPROVAL);
            //check if disbursement is upon approval
            initiateLoanDisbursement(updated);

            initiateInterestAccrual(updated);


            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), convertModelToDto(updated));
        }else{
            throw new NotFoundException("No Loan with Loan Id:" + loanId+ " in pending state");
        }
    }

    public ResponseBodyWrapperDto<Object> deleteLoan(UUID loanId) {
        LoanModel existingLoan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan with loan id: "+loanId+" not found"));
        //log loan activities
        logLoanActivities(existingLoan, LoanActivityState.DELETION,"deleteLoan");
        recordSystemsAuditEvent(convertModelToDto(existingLoan), "deleteLoan", loanId,LoanActivityState.DELETION);
        existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
        loanRepository.save(existingLoan);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),null);
    }

    public ResponseBodyWrapperDto<LoanDto> retrieveLoanByLoanId(UUID loanId){
        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: "+loanId+" not found"));

        logLoanActivities(existingLoan, LoanActivityState.RETRIEVE,"retrieveLoanByLoanId");
        recordSystemsAuditEvent(convertModelToDto(existingLoan), "retrieveLoanByLoanId", loanId,LoanActivityState.RETRIEVE);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),convertModelToDto(existingLoan));
    }

    public ResponseBodyWrapperDto<List<LoanDto>> filterLoans(UUID loanId, UUID product) {
        List<LoanDto> loanList = loanRepository.findByProductIdOrLoanId(product, loanId)
                .stream()
                .map(model ->{
                    logLoanActivities(model, LoanActivityState.RETRIEVE,"filterLoans");
                    recordSystemsAuditEvent(convertModelToDto(model), "filterLoans", loanId,LoanActivityState.RETRIEVE);
                    return convertModelToDto(model);
                })
                .toList();
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanDto>> getAllLoans(Pageable pageable) {
        Page<LoanDto> loan = loanRepository.findAll(pageable)
                .map(model -> {
                    logLoanActivities(model, LoanActivityState.RETRIEVE,"getAllLoans");
                    recordSystemsAuditEvent(convertModelToDto(model), "getAllLoans", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return convertModelToDto(model);
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loan);
    }

    public ResponseBodyWrapperDto<LoanDto> createLoanDraft(LoanDto draftLoan){
        draftLoan.setApplicationStage(LoanActivityState.DRAFT);
        draftLoan.setDateCreated(getCurrentTimestamp());

        LoanModel draft = loanRepository.save(toEntity(draftLoan));
        logLoanActivities(draft,LoanActivityState.DRAFT,"createLoanDraft");
        recordSystemsAuditEvent(draftLoan, "createLoanDraft", draft.getLoanId(),LoanActivityState.DRAFT);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),fromEntity(draft));
    }

    public ResponseBodyWrapperDto<List<LoanDto>> findLoanDraftByUserId(LoanDto loanDto){
        List<LoanDto> loans = loanRepository.findByCreatedBy(loanDto.getCreatedBy())
                .stream().map(model ->{
                    logLoanActivities(model, LoanActivityState.RETRIEVE,"findLoanDraftByUserId");
                    recordSystemsAuditEvent(convertModelToDto(model), "findLoanDraftByUserId", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return convertModelToDto(model);
                }).toList();
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loans);
    }
    public ResponseBodyWrapperDto<Page<LoanDto>> listAllPendingLoans(Pageable pageable){
        Page<LoanDto> loan = loanRepository.findByApplicationStage(LoanActivityState.PENDING, pageable)
                .map(model -> {
                    logLoanActivities(model, LoanActivityState.RETRIEVE, "listAllPendingLoans");
                    recordSystemsAuditEvent(convertModelToDto(model), "listAllPendingLoans", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return convertModelToDto(model);
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loan);
    }
    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
    public LoanDto convertModelToDto(LoanModel loanModel) {
        return fromEntity(loanModel);
    }

    @Async
    protected void logLoanActivities(LoanModel loan, LoanActivityState state, String method){
        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(loan.getCreatedBy());
        loanActivityModel.setLoanId(loan);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(state); //The state depends on the loan approval level
        loanActivityModel.setCreatedById(loan.getCreatedById());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(loan.getTenantId());

        loanActivityRepository.save(loanActivityModel);

    }
    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
    }
    private boolean isLoanTenorWithinProductMinAndMax(LoanDto loan, ProductModel product) {
        return isBetween(BigDecimal.valueOf(loan.getTenorValue()), BigDecimal.valueOf(product.getMinLoanTenure()), BigDecimal.valueOf(product.getMaxLoanTenure()));
    }
    private boolean isPrincipalAmountWithinProductMinAndMax(LoanDto updatedLoan, ProductModel productModel) {
        return isBetween(updatedLoan.getPrincipal(), productModel.getMinLoanPrincipal(), productModel.getMaxLoanPrincipal());
    }
    private boolean isInterestRateWithinProductMinAndMax(LoanDto updatedLoan, ProductModel product) {
        return isBetween(BigDecimal.valueOf(updatedLoan.getInterestRate()), BigDecimal.valueOf(product.getMinInterestRate()), BigDecimal.valueOf(product.getMaxInterestRate()));
    }

    // Helper method to get null property names
    private String[] getNullPropertyNames(Object source) {
        final BeanWrapper src = new BeanWrapperImpl(source);
        java.beans.PropertyDescriptor[] pds = src.getPropertyDescriptors();

        Set<String> emptyNames = new HashSet<>();
        for (java.beans.PropertyDescriptor pd : pds) {
            Object srcValue = src.getPropertyValue(pd.getName());
            if (srcValue == null) emptyNames.add(pd.getName());
        }

        String[] result = new String[emptyNames.size()];
        return emptyNames.toArray(result);
    }
    public static LoanDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanModel, LoanDto.class);
    }

    // Method to convert LoanDto to LoanModel entity
    public LoanModel toEntity(LoanDto loanDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDto, LoanModel.class);
    }

    public ProductModel toProductEntity(ProductDto productDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(productDto, ProductModel.class);
    }
    @Async
    protected void recordSystemsAuditEvent(LoanDto newLoan, String eventName, UUID loanId, LoanActivityState eventType) {
       //String data = new Gson().toJson(newLoan);
        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loan);
        systemEventsAuditModel.setDetails(new Gson().toJson(newLoan));
        systemEventsAuditModel.setActorId(newLoan.getCreatedById());
        systemEventsAuditModel.setCreatedBy(newLoan.getCreatedBy());

        systemEventsAuditService.persistEvents(systemEventsAuditModel);
    }


    @Async
    protected void initiateInterestAccrual(LoanModel loan) {
        //check if interest accrual is on approval
        if (interestAccrualOptionsService.interestAccrualOptions(UUID.fromString(loan.getInterestAccrualOption()))){
            //scheduled date
        }else{
            //on approval
        }
    }

    @Async
    protected void initiateLoanDisbursement(LoanModel loan) {
        if (disbursementMethodService.isDisbursementDateRequired(UUID.fromString(loan.getDisburseMethd()))) {
            //schedule disbursement on a given date
            Timestamp disbursementDate = loan.getDisburseDate();
            String disbursementDebitAccount = loan.getDisbursementAccountSource();
            String disbursementCreditAccount = loan.getDisbursementAccountLedgerId();
        }else{
            //disburse on approval
        }
    }


}
