package co.peerless.seabaas.dto.mapper;

import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.ProfileDto;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static co.peerless.seabaas.util.LoanUploadUtil.getCellValue;
import static co.peerless.seabaas.util.LoanUploadUtil.parseBoolean;
import static co.peerless.seabaas.util.LoanUploadUtil.parseDouble;
import static co.peerless.seabaas.util.LoanUploadUtil.parseInteger;
import static co.peerless.seabaas.util.LoanUploadUtil.parseUUID;


@Component
public class LoanUploadMapper {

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

    public void setCustomerDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setCustomerId(parseUUID(getCellValue(getCell(row, headerMap, "customer_id"))));
        loan.setAcctNo(getCellValue(getCell(row, headerMap, "acct_no")));
        loan.setRelationshipOfficer(parseUUID(getCellValue(getCell(row, headerMap, "relationship_officer"))));
    }

    public void setLoanDetails(LoanUploadModel loan, Row row, Map<String, Integer> headerMap) {
        loan.setProductPurpose(getCellValue(getCell(row, headerMap, "product_purpose")));
        loan.setPrincipal(parseDouble(getCellValue(getCell(row, headerMap, "principal"))));
        loan.setInterestRate(parseDouble(getCellValue(getCell(row, headerMap, "interest_rate"))));
        loan.setTenorValue(parseInteger(getCellValue(getCell(row, headerMap, "tenor_value"))));
        loan.setTenorPeriod(getCellValue(getCell(row, headerMap, "tenor_period")));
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
        loan.setBulletType(getCellValue(getCell(row, headerMap, "bullet_type")));
        loan.setRepaymentStartDate(getCellValue(getCell(row, headerMap, "repayment_start_date")));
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


    public  void setLoanCustomerDetails(LoanRequestModel loanRequestModel,  CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto) {
        loanRequestModel.setCustomerId(customerProfileResponseDto.getCustomerId());
        ProfileDto profileDtos = customerProfileResponseDto.getCustomer_profiles().getFirst();
        loanRequestModel.setCustomerName(profileDtos.getFirstName() + " " + profileDtos.getSurname());
        loanRequestModel.setCustomerNumber(profileDtos.getMobileNumber());
        loanRequestModel.setCustomerBranch(profileDtos.getBranch());
        loanRequestModel.setCustomerName(profileDtos.getOtherNames());
        loanRequestModel.setCustomerCategory(customerProfileResponseDto.getCategoryOfCustomer());
        loanRequestModel.setSkipCustomerKYCValidation(false);
        loanRequestModel.setEmails(profileDtos.getEmail());
    }

    public void setLoanProductDetails(LoanRequestModel loanRequestModel, ProductResponseDto product) {
        loanRequestModel.setProductId(product.getResponseData().getId());
        loanRequestModel.setProductName(product.getResponseData().getName());
        loanRequestModel.setProductType(product.getResponseData().getProductTypeId());
        loanRequestModel.setProductTypeName(product.getResponseData().getProductTypeName());
        loanRequestModel.setProductCategoryName(product.getResponseData().getProductCategoryName());
        loanRequestModel.setApplyDefaultProductFees(false);
    }


    public void setLoanDetails(LoanRequestModel loanRequestModel, LoanUploadModel uploadModel) {
        loanRequestModel.setPrincipal(BigDecimal.valueOf(uploadModel.getPrincipal()));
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
        if (Objects.nonNull(uploadModel.getRepaymentStartDate())) {
            loanRequestModel.setRepaymentStartDate(LocalDate.parse(uploadModel.getRepaymentStartDate()));
        }
        loanRequestModel.setInterestAccrualOption(InterestAccrualOptionEnum.valueOf(uploadModel.getInterestAccrualOption()));
        if (Objects.nonNull(uploadModel.getInterestValueEffectiveDate())) {
            loanRequestModel.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.valueOf(uploadModel.getInterestValueEffectiveDate()));
        }
        if (Objects.nonNull(uploadModel.getInterestValueScheduledDate())) {
            loanRequestModel.setInterestValueScheduledDate(Timestamp.valueOf(uploadModel.getInterestValueScheduledDate()));
        }
        if (Objects.nonNull(uploadModel.getBookingDate())) {
            loanRequestModel.setBookingDate(Timestamp.valueOf(uploadModel.getBookingDate()));
        }
    }


    public void setLoanUserDetails(LoanRequestModel loanRequestModel, UserProfileDto userProfile) {
        loanRequestModel.setCreatedBy(String.valueOf(userProfile.getId()));
        loanRequestModel.setCreatedBy(userProfile.getFirstname() + " " + userProfile.getLastname());
        loanRequestModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanRequestModel.setLastModifiedBy(String.valueOf(userProfile.getId()));
        loanRequestModel.setLastModifiedBy(userProfile.getFirstname() + " " + userProfile.getFirstname());
        loanRequestModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
    }

    private Cell getCell(Row row, Map<String, Integer> headerMap, String headerName) {
        Integer columnIndex = headerMap.get(headerName);
        return columnIndex != null ? row.getCell(columnIndex) : null;
    }


}