package com.bazaratech.seabaas.corporate.utils;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.CorporateLoanActorModel;
import com.bazaratech.seabaas.enums.LoanActorTypeEnum;
import com.bazaratech.seabaas.model.LoanActorModel;

import java.util.UUID;

public class CorporateLoanActorsUtil {

    public static CorporateLoanActorModel populateLoanActorObject(UserProfileDto user, LoanActorTypeEnum loanActorType, UUID loanId){
        CorporateLoanActorModel loanActor = new CorporateLoanActorModel();
        loanActor.setUserId(user.getId());
        loanActor.setEmail(user.getEmail());
        loanActor.setLoanActorType(loanActorType);
        loanActor.setImage(user.getImage());
        loanActor.setActive(user.getIs_active());
        loanActor.setFirstname(user.getFirstname());
        loanActor.setLastname(user.getLastname());
        loanActor.setLoanId(loanId);
        loanActor.setUsername(user.getUsername());
        loanActor.setPhone(user.getPhone());
        loanActor.setVerified(user.getVerified());

        return loanActor;
    }
}
