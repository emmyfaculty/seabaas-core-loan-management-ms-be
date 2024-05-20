package com.bazaratech.seabaas.services;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.enums.ProductTypeEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.repository.OverdraftContactRepository;

@Service
public class OverdraftService {
    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    private final RetrieveProductDetails productDetails;
    private final OverdraftContactRepository overdraftContactRepository;

    @Autowired
    public OverdraftService(RetrieveProductDetails productDetails, OverdraftContactRepository overdraftContactRepository) {
        this.productDetails = productDetails;
        this.overdraftContactRepository = overdraftContactRepository;
    }

    

    public String CreateOverdraftContract(UUID customerID, UUID loanProductId,String AccountNumber, UUID AccountUUID, String token) {

        ProductResponseDto productResponseDto;

        try {
            productResponseDto = productDetails.retrieveProductDetails(loanProductId, token);
        } catch (Exception e) {
            log.info("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error retreving loan product : " + e.getLocalizedMessage());
        }
        
        log.info("Overdraft Product Response: {}", productResponseDto);

        if(!productResponseDto.getResponseData().getProductTypeName().equals(ProductTypeEnum.Overdraft.toString())){
            log.error("Overdraft Create | Exception: product not an overdraft product");
            throw new InternalErrorException("Overdraft Create | Exception: product not an overdraft product");
        }
          
        return token;

    }


    public List<OverdraftContractModel> getOverdraftContracts() {
        return overdraftContactRepository.findAll();
    }

    public OverdraftContractModel getOverdraftContract(UUID AccountUUID) {
        return overdraftContactRepository.findByAccountUUID(AccountUUID).orElse(null);
    }

    
    
}
