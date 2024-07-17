package com.bazaratech.seabaas.client.tax;

import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class TaxDetailRetriever {

    private final TaxFeignClient taxFeignClient;

    public TaxDetailRetriever(TaxFeignClient taxFeignClient) {
        this.taxFeignClient = taxFeignClient;
    }

    public TaxResponseBodyDto retrieveTaxDetails(String taxId, String token) {

        try {
            ResponseEntity<TaxResponseBodyDto> response = taxFeignClient.fetchTaxDetails(taxId, token);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody().getData() != null && response.getBody().getData().getTax_values().size() > 0
                        && response.getBody().getData().getTax_impacted_ledgers().size() > 0) {
                    return response.getBody();
                } else {
                    log.error("Taxes are not configured for this tax [id={}]. Please configure this tax properly and try again", taxId);
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                log.error("TaxDetailRetriever | retrieveTaxDetails | Tax with taxId : {} not found", taxId);
            }
            return null;

        } catch(Exception ex) {
            log.error("TaxDetailRetriever | error retrieving TaxDetails | Tax with taxId : {} {}", taxId, ex.getMessage());

        }
        return null;
    }
}
