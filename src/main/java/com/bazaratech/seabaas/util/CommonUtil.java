package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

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
}
