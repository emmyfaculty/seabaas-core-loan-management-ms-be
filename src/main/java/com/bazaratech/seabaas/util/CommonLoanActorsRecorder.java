package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.enums.LoanActorTypeEnum;
import com.bazaratech.seabaas.model.LoanActorModel;
import java.util.UUID;

public class CommonLoanActorsRecorder {

    public static LoanActorModel populateLoanActorObject(UserProfileDto user, LoanActorTypeEnum loanActorType, UUID requestId){
        LoanActorModel loanActor = new LoanActorModel();
        loanActor.setUserId(user.getId());
        loanActor.setEmail(user.getEmail());
        loanActor.setLoanActorType(loanActorType);
        loanActor.setImage(user.getImage());
        loanActor.setActive(user.getIs_active());
        loanActor.setFirstname(user.getFirstname());
        loanActor.setLastname(user.getLastname());
        loanActor.setRequestId(requestId);
        loanActor.setUsername(user.getUsername());
        loanActor.setPhone(user.getPhone());
        loanActor.setVerified(user.getVerified());

        return loanActor;
    }
}
