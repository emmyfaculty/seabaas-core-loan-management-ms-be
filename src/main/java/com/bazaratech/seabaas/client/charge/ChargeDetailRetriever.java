package com.bazaratech.seabaas.client.charge;

import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class ChargeDetailRetriever {

    private final ChargeFeignClient chargeFeignClient;

    public ChargeDetailRetriever(ChargeFeignClient chargeFeignClient) {
        this.chargeFeignClient = chargeFeignClient;
    }

    public ChargeResponseBodyDto retrieveChargeDetails(String chargeId, String token) {


        ResponseEntity<ChargeResponseBodyDto> response = chargeFeignClient.fetchChargeDetails(chargeId, token);

        if (response.getStatusCode().is2xxSuccessful()) {
            if (response.getBody().getData() != null && response.getBody().getData().getCharge_value().size() > 0
                    && response.getBody().getData().getCharge_impacted_ledgers().size() > 0) {
                return response.getBody();
            } else {
                log.error("Charges are not configured for this charge [id={}]. Please configure this charge properly and try again", chargeId);
                throw new UnProcessableEntityException("Charges are not configured for this charge [id=" + chargeId + "]." +
                        "Please configure this charge properly and try again");
            }
        } else if (response.getStatusCode().is4xxClientError()) {
            log.error("Charge with chargeId : {} not found", chargeId);
            throw new NotFoundException("Charge with chargeId : " + chargeId + " not found");
        } else {
            throw new InternalErrorException("An error occurred while fetching charge");
        }
    }
}
