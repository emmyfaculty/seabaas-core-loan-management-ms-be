package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class RetrieveProductDetails {

    private final ProductRetrieverClient productRetrieverClient;

    public RetrieveProductDetails(ProductRetrieverClient productRetrieverClient) {
        this.productRetrieverClient = productRetrieverClient;
    }

    public ProductResponseDto retrieveProductDetails(UUID productId, String token){
        ResponseEntity<ProductResponseDto> response = productRetrieverClient.fetchProductDetails(productId,token);

        if (response.getStatusCode().is2xxSuccessful())
            return response.getBody();
        else if (response.getStatusCode().is4xxClientError()){
            throw new NotFoundException("Product with product id: "+productId+ " not found");
        }else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}
