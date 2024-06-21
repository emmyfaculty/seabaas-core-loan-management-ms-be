package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.dto.ObligorLimitResponseDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Objects;
import java.util.UUID;

@Service
public class RetrieveProductDetails {

    private final ProductRetrieverClient productRetrieverClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ObjectMapper objectMapper;


    public RetrieveProductDetails(ProductRetrieverClient productRetrieverClient, ObjectMapper objectMapper) {
        this.productRetrieverClient = productRetrieverClient;
        this.objectMapper = objectMapper;
    }

    public ProductResponseDto retrieveProductDetails(UUID productId)  {

        ResponseEntity<ProductResponseDto> response = productRetrieverClient.fetchProductDetails(productId);

        if (response.getStatusCode().is2xxSuccessful()) {
            if (Objects.requireNonNull(response.getBody()).getResponseData().getAccountingEntry().isEmpty()) {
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
    }

    public ObligorLimitResponseDto retrieveObligorLimit(String customerCategory, String token){
        ResponseEntity<ObligorLimitResponseDto> obligorLimitDetails = productRetrieverClient.fetchObligorLimitDetails(customerCategory, token);

        if (obligorLimitDetails.getStatusCode().is2xxSuccessful()) {

            return obligorLimitDetails.getBody();
        } else if (obligorLimitDetails.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("Obligor limit for customer category: " + customerCategory + " not found");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}
