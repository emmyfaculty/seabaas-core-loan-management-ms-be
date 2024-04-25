package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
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

    public RetrieveProductDetails(ProductRetrieverClient productRetrieverClient) {
        this.productRetrieverClient = productRetrieverClient;
    }

    public ProductResponseDto retrieveProductDetails(UUID productId, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        ResponseEntity<ProductResponseDto> response = productRetrieverClient.fetchProductDetails(productId, token);

        if (response.getStatusCode().is2xxSuccessful())
            if (!Objects.requireNonNull(response.getBody()).getResponseData().getAccountingEntry().isEmpty()) {
                return response.getBody();
            } else {
                throw new UnProcessableEntityException("Accounting Entries are not configured on the Product [id=" + productId + "]." +
                        "Please link the product to required accounting entries and try again.");
            }
        else if (response.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("Product with product id: " + productId + " not found");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}
