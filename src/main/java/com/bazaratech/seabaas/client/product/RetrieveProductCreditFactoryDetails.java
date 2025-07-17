package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.dto.IndividualObligorResponse;
import com.bazaratech.seabaas.dto.ObligorLimitResponseDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Service
public class RetrieveProductCreditFactoryDetails {

    private final ProductRetrieverClient productRetrieverClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ObjectMapper objectMapper;


    public RetrieveProductCreditFactoryDetails(ProductRetrieverClient productRetrieverClient, ObjectMapper objectMapper) {
        this.productRetrieverClient = productRetrieverClient;
        this.objectMapper = objectMapper;
    }

    public ProductResponseDto retrieveProductDetails(UUID productId)  {

        try {

            ResponseEntity<ProductResponseDto> response = productRetrieverClient.fetchProductDetails(productId);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (Objects.requireNonNull(response.getBody()).getResponseData().getAccountingEntries().isEmpty()) {
                    throw new UnProcessableEntityException("Accounting Entries are not configured on the Product [id=" + productId + "]." +
                            "Please link the product to required accounting entries and try again.");
                }
                if (response.getBody().getResponseData().getProductEligibilityCriteria() == null) {
                    throw new UnProcessableEntityException("Product Eligibility Criteria is not configured on the Product [id=" + productId + "]." +
                            "Please ensure that Eligibility criteria is configured and try again.");
                }
                return response.getBody();
            } else if (response.getStatusCode().is4xxClientError()) {
                throw new NotFoundException("Product with product id: " + productId + " not found");
            } else {
                throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
            }
        } catch(Exception ex) {
            ex.printStackTrace();
            log.error("error retrieving ProductDetails", ex.getMessage());
            throw new InternalErrorException("Exception occurred trying to retrieve the product [productId=" + productId + "] from loan-credit-factory : Exception " +
                    ex.getLocalizedMessage());
        }
    }

    /**
     * this method is responsible for fetching the obligor limit. However, if the api call fails with a 400 error, this should not affect
     *
     * @param customerCategory
     * @param token
     * @return
     */
    public BigDecimal retrieveGlobalObligorLimit(String customerCategory, String token){

        try {

            ResponseEntity<ObligorLimitResponseDto> obligorLimitDetails = productRetrieverClient.fetchObligorLimitDetails(customerCategory, token);

            if (obligorLimitDetails.getStatusCode().is2xxSuccessful()) {

                return obligorLimitDetails.getBody().getResponseData() != null ?
                        obligorLimitDetails.getBody().getResponseData().get(0).getAllowedAmount() : null;
            } else if (obligorLimitDetails.getStatusCode().is4xxClientError()) {
                log.error("RetrieveProductCreditFactoryDetails | retrieveGlobalObligorLimit | {} not found", customerCategory);
            } else {
                log.error("RetrieveProductCreditFactoryDetails | retrieveGlobalObligorLimit | {} not found", customerCategory);
            }
        } catch(Exception ex) {
            log.error("RetrieveProductCreditFactoryDetails | retrieveGlobalObligorLimit | {} not found", customerCategory);
        }
        return null;
    }

    /**
     * Fetches individual obligor limit for a specific customer
     */
    public IndividualObligorResponse fetchIndividualObligorLimit(String customerId, String token) {
        try {
            log.debug("Fetching individual obligor limit for customer: {}", customerId);

            ResponseEntity<IndividualObligorResponse> response =
                    productRetrieverClient.fetchIndividualObligorLimitDetails(customerId, token);

            if (response.getStatusCode().is2xxSuccessful()) {
                IndividualObligorResponse responseBody = response.getBody();
                if (responseBody != null && responseBody.isStatus()) {
                    log.debug("Successfully retrieved individual obligor limit for customer: {}", customerId);
                    return responseBody;
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                log.debug("Individual obligor limit not found for customer: {} - Status: {}",
                        customerId, response.getStatusCode());
            } else {
                log.warn("Failed to fetch individual obligor limit for customer: {} - Status: {}",
                        customerId, response.getStatusCode());
            }

        } catch (Exception ex) {
            log.warn("Exception while fetching individual obligor limit for customer: {} - {}",
                    customerId, ex.getMessage());
        }

        return null;
    }
}
