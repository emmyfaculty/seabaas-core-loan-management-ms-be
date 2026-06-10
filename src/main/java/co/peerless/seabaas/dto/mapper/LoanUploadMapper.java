package co.peerless.seabaas.dto.mapper;

import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.ProfileDto;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TranchMethodEnum;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.util.CommonUtil;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static co.peerless.seabaas.util.LoanUploadUtil.getCellValue;
import static co.peerless.seabaas.util.LoanUploadUtil.parseBoolean;
import static co.peerless.seabaas.util.LoanUploadUtil.parseDouble;
import static co.peerless.seabaas.util.LoanUploadUtil.parseInteger;
import static co.peerless.seabaas.util.LoanUploadUtil.parseUUID;


@Component
public class LoanUploadMapper {


    private final CommonUtil commonUtil;

    DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    public LoanUploadMapper(CommonUtil commonUtil) {
        this.commonUtil = commonUtil;
    }

    public Map<String, Integer> createHeaderMap(Row headerRow) {
        Map<String, Integer> headerMap = new HashMap<>();
        if (headerRow != null) {
            for (int i = 0; i < headerRow.getLastCellNum(); i++) {
                String header = getCellValue(headerRow.getCell(i));
                if (header != null) {
                    headerMap.put(header.trim(), i);
                }
            }
        }
        return headerMap;
    }

    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        DateTimeFormatter[] formatters = {
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"),
                DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
                DateTimeFormatter.ISO_LOCAL_DATE_TIME
        };

        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDateTime.parse(value, formatter);
            } catch (DateTimeParseException e) {
                // Continue to next formatter
            }
        }
        throw new DateTimeParseException("Unable to parse date: " + value, value, 0);
    }

    public void setCustomerDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setCustomerId(parseUUID(getCellValue(getCell(row, headerMap, "customer_id"))));
        loan.setAcctNo(getCellValue(getCell(row, headerMap, "acct_no")));
        loan.setRelationshipOfficer(parseUUID(getCellValue(getCell(row, headerMap, "relationship_officer"))));
    }

    public void setLoanRequestDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setProductPurpose(getCellValue(getCell(row, headerMap, "product_purpose")));
        loan.setPrincipal(parseDouble(getCellValue(getCell(row, headerMap, "principal"))));
        loan.setInterestRate(parseDouble(getCellValue(getCell(row, headerMap, "interest_rate"))));
        loan.setInitialInterestRate(parseDouble(getCellValue(getCell(row, headerMap, "initial_interest_rate"))));
        loan.setTenorPeriod(getCellValue(getCell(row, headerMap, "tenor_period")));
        loan.setInitialInterestRateDuration(parseInteger(getCellValue(getCell(row, headerMap, "rate_change_effective_schedule_number"))));
        loan.setCustomTenor(parseInteger(getCellValue(getCell(row, headerMap, "custom_tenor"))));
        loan.setCustomTenorDuration(getCellValue(getCell(row, headerMap, "custom_tenor_duration")));
    }

    public void setMoratoriumDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setIsMoratoriumReq(parseBoolean(getCellValue(getCell(row, headerMap, "is_moratorium_req"))));
        loan.setMoratoriumValue(parseInteger(getCellValue(getCell(row, headerMap, "moratorium_value"))));
        loan.setMoratoriumPeriod(getCellValue(getCell(row, headerMap, "moratorium_period")));
        loan.setMoratoriumDuration(getCellValue(getCell(row, headerMap, "moratorium_duration")));
    }

    public void setDisbursementDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setDisburseMethod(getCellValue(getCell(row, headerMap, "disburse_method")));
        loan.setDisburseAcct(getCellValue(getCell(row, headerMap, "disburse_acct")));
        loan.setDisburseDate(getCellValue(getCell(row, headerMap, "disburse_date")));
        loan.setIsDisburseNotReq(parseBoolean(getCellValue(getCell(row, headerMap, "is_disburse_not_req"))));
        loan.setDisbursementAccountSource(getCellValue(getCell(row, headerMap, "disbursement_account_source")));
    }

    public void setRepaymentDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setRepaymentSource(getCellValue(getCell(row, headerMap, "repayment_source")));
        loan.setRepaymentAcct(getCellValue(getCell(row, headerMap, "repayment_acct")));
        loan.setEquityContribution(parseInteger(getCellValue(getCell(row, headerMap, "equity_contribution"))));
        loan.setRepaymentFrequency(getCellValue(getCell(row, headerMap, "repayment_frequency")));
        loan.setRepaymentPattern(getCellValue(getCell(row, headerMap, "repayment_pattern")));
        loan.setEndDate(parseDateTime(getCellValue(getCell(row, headerMap, "end_date"))).toLocalDate());
        loan.setPaidRepaymentCount(parseInteger(getCellValue(getCell(row, headerMap, "paid_repayment_count"))));
        loan.setBulletType(getCellValue(getCell(row, headerMap, "bullet_type")));
        LocalDateTime dateTime = parseDateTime(getCellValue(getCell(row, headerMap, "repayment_start_date")));
        loan.setRepaymentStartDate(dateTime.toLocalDate());
    }

    public void setProductDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setInterestAccrualOption(getCellValue(getCell(row, headerMap, "interest_accrual_option")));
        loan.setProductId(parseUUID(getCellValue(getCell(row, headerMap, "product_id"))));
    }

    public void setDateDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setInterestValueEffectiveDate(getCellValue(getCell(row, headerMap, "interest_value_effective_date")));
        loan.setInterestValueScheduledDate(getCellValue(getCell(row, headerMap, "interest_value_scheduled_date")));
        loan.setBookingDate(getCellValue(getCell(row, headerMap, "booking_date")));
    }


    public void setLoanCustomerDetails(LoanRequestModel loanRequestModel, CustomerEnquiriesProfileResponseDto.CustomerProfileDto customerProfileResponseDto) {
        loanRequestModel.setCustomerId(customerProfileResponseDto.getCustomerId());
        
        if (customerProfileResponseDto.getCustomer_profiles() == null || customerProfileResponseDto.getCustomer_profiles().isEmpty()) {
            throw new IllegalArgumentException("Customer profile data is missing or empty");
        }
        
        CustomerEnquiriesProfileResponseDto.CustomerProfileDetailDto profileDetail = customerProfileResponseDto.getCustomer_profiles().get(0);
        
        // Set customer name - use company name for corporate, or firstName + surname for individual
        String customerName = profileDetail.getCompanyNameBusiness();
        if (customerName == null || customerName.isEmpty()) {
            // For individual customers, combine firstName and surname
            StringBuilder nameBuilder = new StringBuilder();
            if (profileDetail.getFirstName() != null) {
                nameBuilder.append(profileDetail.getFirstName());
            }
            if (profileDetail.getSurname() != null) {
                if (nameBuilder.length() > 0) {
                    nameBuilder.append(" ");
                }
                nameBuilder.append(profileDetail.getSurname());
            }
            customerName = nameBuilder.length() > 0 ? nameBuilder.toString() : null;
        }
        loanRequestModel.setCustomerName(customerName);
        
        // Use customerNumber if available, otherwise use mobileNumber
        String customerNumber = profileDetail.getCustomerNumber();
        if (customerNumber == null || customerNumber.isEmpty()) {
            customerNumber = profileDetail.getMobileNumber();
        }
        loanRequestModel.setCustomerNumber(customerNumber);
        
        loanRequestModel.setCustomerBranch(customerProfileResponseDto.getBranch());
        loanRequestModel.setCustomerCategory(customerProfileResponseDto.getCategoryOfCustomer());
        loanRequestModel.setSkipCustomerKYCValidation(false);
        
        // Use emailAddress from profileDetail, or check customerProfileData if available
        String email = profileDetail.getEmailAddress();
        if ((email == null || email.isEmpty()) && profileDetail.getCustomerProfileData() != null) {
            email = profileDetail.getCustomerProfileData().getEmail();
            if (email == null || email.isEmpty()) {
                email = profileDetail.getCustomerProfileData().getEmailAddress();
            }
        }
        loanRequestModel.setEmails(email);
        
        // Set BVN - check profileDetail first, then customerProfileData
        String bvn = profileDetail.getBvn();
        if ((bvn == null || bvn.isEmpty()) && profileDetail.getCustomerProfileData() != null) {
            bvn = profileDetail.getCustomerProfileData().getBvn();
        }
        loanRequestModel.setBvn(bvn != null ? bvn : "");
    }

    public void setLoanProductDetails(LoanRequestModel loanRequestModel, ProductResponseDto product) {
        loanRequestModel.setProductId(product.getResponseData().getId());
        loanRequestModel.setProductName(product.getResponseData().getName());
        loanRequestModel.setProductType(product.getResponseData().getProductTypeId());
        loanRequestModel.setProductTypeName(product.getResponseData().getProductTypeName());
        loanRequestModel.setProductCategoryName(product.getResponseData().getProductCategoryName());
        loanRequestModel.setApplyDefaultProductFees(false);
        loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
        loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
        if (product.getResponseData().isHasPenalty()) {
            loanRequestModel.setPenalInterest(BigDecimal.valueOf(product.getResponseData().getChargeAndTaxResponse().getInterestRate()));
        }else {
            loanRequestModel.setPenalInterest(BigDecimal.ZERO);
        }
    }





    public void seAccountDetails(LoanRequestModel loanRequestModel, LoanUploadModel uploadModel,
                                 AccountRetrieverResponseDto.AccountValue accountValue,
                                 CustomerEnquiriesProfileResponseDto.CustomerProfileDto  customerProfileResponseDto,
                                    List<String> errors
    ) {
        loanRequestModel.setAcctNo(uploadModel.getAcctNo());
        try {
            if (customerProfileResponseDto.getCustomer_profiles() == null || customerProfileResponseDto.getCustomer_profiles().isEmpty()) {
                errors.add("Customer profile data is missing or empty for account number: " + loanRequestModel.getAcctNo());
                return;
            }

            // Validate that customerId from accountValue matches the customerId from customer profile
            String customerId = customerProfileResponseDto.getCustomerId();
            if (customerId != null && accountValue.getCustomerId() != null) {
                if (!accountValue.getCustomerId().toString().equals(customerId)) {
                    errors.add("Account number " + loanRequestModel.getAcctNo() + " does not belong to customer " + customerId);
                }
            }
            
            CustomerEnquiriesProfileResponseDto.CustomerProfileDetailDto profileDetail = customerProfileResponseDto.getCustomer_profiles().get(0);
            loanRequestModel.setCurrency(accountValue.getCurrencyCode());
            Optional<String> branchCode =  commonUtil.getAccountNumberFromAccountTable(loanRequestModel.getAcctNo(), accountValue.getBranchCode());
            loanRequestModel.setCustomerBranch(branchCode.orElseGet(accountValue::getBranchCode));
            
            // Set customer name based on account group
            if (accountValue.getAccountGroup() != null && accountValue.getAccountGroup().equalsIgnoreCase("Corporate")) {
                String companyName = profileDetail.getCompanyNameBusiness();
                loanRequestModel.setCustomerName(companyName != null ? companyName : "");
            } else {
                // For individual customers, combine firstName and surname
                StringBuilder nameBuilder = new StringBuilder();
                if (profileDetail.getFirstName() != null) {
                    nameBuilder.append(profileDetail.getFirstName());
                }
                if (profileDetail.getSurname() != null) {
                    if (nameBuilder.length() > 0) {
                        nameBuilder.append(" ");
                    }
                    nameBuilder.append(profileDetail.getSurname());
                }
                loanRequestModel.setCustomerName(nameBuilder.length() > 0 ? nameBuilder.toString() : "");
            }
        } catch (Exception ex) {
            errors.add("Error setting account details for account number: " + loanRequestModel.getAcctNo() + " - " + ex.getMessage());
        }

    }


    public void setLoanRequestDetails(LoanRequestModel loanRequestModel, LoanUploadModel uploadModel, EocDateChangeResponse.Value businessData) {
        loanRequestModel.setTranchedDisbursementEnabled(false);
        loanRequestModel.setIsDisburseNotificationReq(false);
        loanRequestModel.setInterestRateSpread(BigDecimal.ZERO);
        loanRequestModel.setBaseInterestRate(BigDecimal.ZERO);
        loanRequestModel.setInitiateDisbursement(false);
        loanRequestModel.setInterestRateType(InterestRateTypeEnum.FIXED);
        loanRequestModel.setRepaymentChannel("Direct Debit");
        loanRequestModel.setDisburseAmount(BigDecimal.ZERO);
        loanRequestModel.setGraceValue(0);
        loanRequestModel.setPrincipalBeforeEquity(BigDecimal.valueOf(uploadModel.getPrincipal()));
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setIsLoanRecord(false);
        loanRequestModel.setLoanAccount(null);
        loanRequestModel.setIsLoanDraft(false);
        loanRequestModel.setIsGraceReq(false);
        loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
        loanRequestModel.setPrincipal(BigDecimal.valueOf(uploadModel.getPrincipal()));
        loanRequestModel.setPreviousPrincipal(BigDecimal.valueOf(uploadModel.getPrincipal()));
        loanRequestModel.setInterestRate(BigDecimal.valueOf(uploadModel.getInterestRate()));
        loanRequestModel.setTenorValue(uploadModel.getTenorValue());
        loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(uploadModel.getTenorPeriod()));
        loanRequestModel.setCustomTenor(uploadModel.getCustomTenor());
        loanRequestModel.setCustomTenorDuration(LoanCustomTenorPeriod.valueOf(uploadModel.getCustomTenorDuration()));
        loanRequestModel.setIsMoratoriumReq(uploadModel.getIsMoratoriumReq());
        loanRequestModel.setMoratoriumValue(uploadModel.getMoratoriumValue());
        loanRequestModel.setMoratoriumPeriod(uploadModel.getMoratoriumPeriod());
        loanRequestModel.setMoratoriumDuration(MoratoriumDuration.valueOf(uploadModel.getMoratoriumDuration()));
        loanRequestModel.setDisburseMethod(DisbursementMethodEnum.valueOf(uploadModel.getDisburseMethod()));
        loanRequestModel.setDisburseAcct(uploadModel.getDisburseAcct());
        loanRequestModel.setLoanPurpose(uploadModel.getProductPurpose());


        if (Objects.nonNull(uploadModel.getDisburseDate())) {
            loanRequestModel.setDisburseDate(Timestamp.valueOf(uploadModel.getDisburseDate()));
        }
        loanRequestModel.setDisbursementAccountSource(DisbursementAccountSourceEnum.valueOf(uploadModel.getDisbursementAccountSource()));
        loanRequestModel.setRepaymentSource(RepaymentAccountSourceEnum.valueOf(uploadModel.getRepaymentSource()));
        loanRequestModel.setRepaymentAcct(uploadModel.getRepaymentAcct());
        loanRequestModel.setEquityContribution(BigInteger.valueOf(uploadModel.getEquityContribution()));
        loanRequestModel.setRepaymentFrequency(LoanRepaymentFrequency.valueOf(uploadModel.getRepaymentFrequency()));
        loanRequestModel.setRepaymentPattern(LoanRepaymentPattern.valueOf(uploadModel.getRepaymentPattern()));
        loanRequestModel.setBulletType(BulletType.valueOf(uploadModel.getBulletType()));
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDate localDate = LocalDate.parse(businessData.getDate(), formatter);
        Timestamp timestamp = Timestamp.valueOf(localDate.atStartOfDay());
        if (Objects.nonNull(uploadModel.getRepaymentStartDate())) {
            loanRequestModel.setRepaymentStartDate(uploadModel.getRepaymentStartDate());
        }
        loanRequestModel.setInterestAccrualOption(InterestAccrualOptionEnum.valueOf(uploadModel.getInterestAccrualOption()));
        if (Objects.nonNull(uploadModel.getInterestValueEffectiveDate())) {
            loanRequestModel.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.valueOf(uploadModel.getInterestValueEffectiveDate()));
        }
        if (Objects.nonNull(uploadModel.getInterestValueScheduledDate())) {
            loanRequestModel.setInterestValueScheduledDate(Timestamp.valueOf(uploadModel.getInterestValueScheduledDate()));
        } else {
            loanRequestModel.setInterestValueScheduledDate(timestamp);
        }
        if (Objects.nonNull(uploadModel.getBookingDate())) {
            loanRequestModel.setBookingDate(Timestamp.valueOf(uploadModel.getBookingDate()));
            loanRequestModel.setDisburseDate(Timestamp.valueOf(uploadModel.getBookingDate()));
        } else {
            loanRequestModel.setBookingDate(timestamp);
            loanRequestModel.setDisburseDate(timestamp);

        }
        if (uploadModel.getIsMoratoriumReq() && uploadModel.getMoratoriumValue() <= 0) {
            loanRequestModel.setMoratoriumValue(1);
        }
        loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
        loanRequestModel.setTransactionSubSource(4);
        loanRequestModel.setLoanRequestType(LoanRequestType.BOOKING);
        loanRequestModel.setEquityContribution(BigInteger.valueOf(uploadModel.getEquityContribution()));
        loanRequestModel.setApplicationStage(LoanActivityState.INITIATED);
        loanRequestModel.setStaff(false);
        loanRequestModel.setIsInsiderLoan(false);
        loanRequestModel.setPlacement(false);
        loanRequestModel.setEarningDuration(0);
        loanRequestModel.setApplicableTranchMethod(TranchMethodEnum.AdhocTranche);
        loanRequestModel.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
        loanRequestModel.setMoratoriumDuration(MoratoriumDuration.valueOf(uploadModel.getMoratoriumDuration()));
        loanRequestModel.setIsGraceReq(false);
    }

    public void setLoanUserDetails(LoanRequestModel loanRequestModel, UserProfileDto userProfile) {
        loanRequestModel.setSuperUser(userProfile.getIs_superuser());
        loanRequestModel.setTenantId(userProfile.getTenant_id());
        loanRequestModel.setCreatedById(userProfile.getId());
        loanRequestModel.setCreatedBy(userProfile.getFirstname() + " " + userProfile.getLastname());
        loanRequestModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanRequestModel.setLastModifiedById(userProfile.getId());
        loanRequestModel.setLastModifiedBy(userProfile.getFirstname() + " " + userProfile.getFirstname());
        loanRequestModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
        loanRequestModel.setInitiatorBranch(userProfile.getBranch());
        loanRequestModel.setReviewerBranch(userProfile.getBranch());
        loanRequestModel.setReviewer(userProfile.getFirstname() + " " + userProfile.getFirstname());
    }

    private Cell getCell(Row row, Map<String, Integer> headerMap, String headerName) {
        Integer columnIndex = headerMap.get(headerName);
        return columnIndex != null ? row.getCell(columnIndex) : null;
    }

    /**
     * Maps BulkLoanRequestModel to LoanModel for bulk loan approval processing
     * 
     * @param bulkLoanRequest The bulk loan request to map
     * @param loanAccountNumber The generated unique loan account number
     * @param comment Optional reviewer comment
     * @return Populated LoanModel ready for saving
     */
    public LoanModel mapBulkLoanRequestToLoanModel(
            co.peerless.seabaas.model.lms.BulkLoanRequestModel bulkLoanRequest,
            String loanAccountNumber,
            String comment,
            LocalDate businessDate) {
        
        LoanModel loanModel = new LoanModel();
        org.springframework.beans.BeanUtils.copyProperties(bulkLoanRequest, loanModel);
        
        // Set loan account number
        loanModel.setLoanAccount(loanAccountNumber);
        
        // Set loan status and type flags
        loanModel.setStatus(LoanStatus.PENDING);
        loanModel.setBatchId(bulkLoanRequest.getBatchId());
        loanModel.setLoanBookingType("BULK");
        loanModel.setRequestId(bulkLoanRequest.getRequestId());
        loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setIsLoanRecord(true);
        loanModel.setIsLoanRequest(false);
        loanModel.setInterestValueScheduledDate(Timestamp.valueOf(businessDate.atStartOfDay()));

        // Set reviewer details
        loanModel.setReviewedBy(loanModel.getCreatedBy());
        loanModel.setReviewedById(loanModel.getCreatedById());
        loanModel.setBookingDate(Timestamp.valueOf(businessDate.atStartOfDay()));
        loanModel.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.ON_APPROVAL);
        loanModel.setReviewedDate(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setReviewerBranch(CommonUtil.resolveBranchCodeWithDefault(loanModel.getCustomerBranch()));
        loanModel.setReviewerComment(comment != null && !comment.trim().isEmpty() 
                ? comment : "Bulk loan upload approved");
        
        // Set last modified details
        loanModel.setLastModifiedBy(loanModel.getCreatedBy());
        loanModel.setLastModifiedById(loanModel.getCreatedById());
        loanModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setDisburseDate(Timestamp.valueOf(businessDate.atStartOfDay()));
        loanModel.setTransactionSubSource(4);
        loanModel.setRepaymentPattern(LoanRepaymentPattern.valueOf(bulkLoanRequest.getRepaymentPattern()));
        if (LoanRepaymentPattern.BULLET.name().equals(bulkLoanRequest.getRepaymentPattern())) {
            loanModel.setBulletType(bulkLoanRequest.getBulletType() != null
                    ? bulkLoanRequest.getBulletType()
                    : BulletType.NO_REPAYMENT);
        }

        return loanModel;
    }


}
