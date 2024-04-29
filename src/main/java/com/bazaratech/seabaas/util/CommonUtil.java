package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.client.user.DecodeDto;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.model.LoanModel;

import org.apache.commons.lang.StringUtils;
import org.springframework.boot.configurationprocessor.json.JSONObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

// Class for all the common utility functions
public class CommonUtil {
    public static final String INVALID_OR_EXPIRED_TOKEN = "Invalid or expired token";
    public CommonUtil(){}

    public static Optional<AccountingEntryDto> findAccountingEntryByEventName(List<AccountingEntryDto> accountingEntries, final AccountEventEnum accountEvent) {
        return accountingEntries.stream()
                .filter(accountingEntry ->
                        accountingEntry.getAccountEvent().name().equalsIgnoreCase(accountEvent.name()))
                .findFirst();
    }

    public static void validateToken(AuthTokenValidatorService authTokenValidatorService,String token){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess(INVALID_OR_EXPIRED_TOKEN);
        }
    }

    public static Pageable pageable(int page, int size){

        Sort sort = Sort.by("dateCreated").descending(); // Sort by DateCreated in descending order
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged(sort);
        } else {
            pageable = PageRequest.of(page,size, sort);
        }
        return pageable;
    }

    public static LoanModel updateGateKeeperFields(UserProfileDto userProfile, LoanModel loanModel){
        String branch = "";
        String username = userProfile.getUsername() == null ? userProfile.getEmail() : userProfile.getUsername();

        if (!userProfile.getBranch_code().isEmpty()){
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }

        String userFullName = String.format("%s %s", userProfile.getFirstname() == null ? "": userProfile.getFirstname(),
                userProfile.getLastname() == null ? "": userProfile.getLastname());
        loanModel.setCreatedById(userProfile.getId());
        loanModel.setCreatedBy(userFullName);
        loanModel.setLastModifiedBy(userFullName);
        loanModel.setLastModifiedById(userProfile.getId());
        loanModel.setLastModifiedDate(getCurrentTimestamp());
        loanModel.setDateCreated(getCurrentTimestamp());
        loanModel.setTenantId(userProfile.getTenant_id());
        loanModel.setInitiatorBranch(branch == null ? "HQ" : branch);

        return loanModel;
    }
    public static UserProfileDto getUserDetails(RetrieveUserDetailsService retrieveUserDetailsService, String token){
        DecodeDto decode = new DecodeDto();
        decode.setToken(token);

        return retrieveUserDetailsService.decodeTokenToUserDetails(decode,token);
    }

    public static String abbreviateBranchCodeString(String branchCode) {

        if(StringUtils.isBlank(branchCode) || branchCode.equals("string")) {
            return "HQ";    
        } else { //Otherwise truncate
            return branchCode.length() > 10 ? StringUtils.left(branchCode, 10) : branchCode;        
        }        
    }
    public static String extractBranchCode(String jsonString) {
        String branchCode = "";
        try {
            JSONObject jsonObject = new JSONObject(jsonString);
            branchCode = jsonObject.getString("code");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return branchCode;
    }

    public static String extractBranchName(String jsonString) {
        String branchName = "";
        try {
            // Parse the JSON string
            JSONObject jsonObject = new JSONObject(jsonString);

            branchName = jsonObject.getString("name");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return branchName;
    }
}
