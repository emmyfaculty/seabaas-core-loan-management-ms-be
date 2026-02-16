package co.peerless.seabaas.client.product;

import co.peerless.seabaas.dto.IndividualObligorResponse;
import co.peerless.seabaas.dto.ObligorLimitResponseDto;
import co.peerless.seabaas.dto.ProductByCodeResponseDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.UnProcessableEntityException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Service
public class RetrieveProductCreditFactoryDetails {

    private final ProductRetrieverClient productRetrieverClient;
    private final ProductByCodeRetrieverClient productByCodeRetrieverClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ObjectMapper objectMapper;


    public RetrieveProductCreditFactoryDetails(ProductRetrieverClient productRetrieverClient,
                                               ProductByCodeRetrieverClient productByCodeRetrieverClient,
                                               ObjectMapper objectMapper) {
        this.productRetrieverClient = productRetrieverClient;
        this.productByCodeRetrieverClient = productByCodeRetrieverClient;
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
     * Retrieves product details by product code
     *
     * @param productCode The product code to fetch
     * @return ProductResponseDto containing product details
     * @throws NotFoundException if product not found
     * @throws UnProcessableEntityException if product configuration is incomplete
     * @throws InternalErrorException for other errors
     */
    public ProductResponseDto retrieveProductDetailsByCode(String productCode) {
        try {
            log.debug("Retrieving product details by code: {}", productCode);

            ResponseEntity<ProductByCodeResponseDto> response = productByCodeRetrieverClient.fetchProductByProductCode(productCode);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                ProductByCodeResponseDto productByCodeResponse = response.getBody();

                if (productByCodeResponse.getData() == null) {
                    throw new NotFoundException("Product with product code: " + productCode + " not found");
                }

                // Map ProductByCodeResponseDto to ProductResponseDto
                ProductResponseDto productResponse = mapToProductResponseDto(productByCodeResponse);

                // Validate product configuration (same as retrieveProductDetails)
                if (productResponse.getResponseData().getAccountingEntries() == null ||
                    productResponse.getResponseData().getAccountingEntries().isEmpty()) {
                    throw new UnProcessableEntityException("Accounting Entries are not configured on the Product [code=" + productCode + "]. " +
                            "Please link the product to required accounting entries and try again.");
                }
                if (productResponse.getResponseData().getProductEligibilityCriteria() == null) {
                    throw new UnProcessableEntityException("Product Eligibility Criteria is not configured on the Product [code=" + productCode + "]. " +
                            "Please ensure that Eligibility criteria is configured and try again.");
                }

                log.debug("Successfully retrieved product details for code: {}", productCode);
                return productResponse;
            } else if (response.getStatusCode().is4xxClientError()) {
                throw new NotFoundException("Product with product code: " + productCode + " not found");
            } else {
                throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
            }
        } catch (NotFoundException | UnProcessableEntityException ex) {
            throw ex;
        } catch (Exception ex) {
            ex.printStackTrace();
            log.error("Error retrieving product details by code: {}", productCode, ex);
            throw new InternalErrorException("Exception occurred trying to retrieve the product [productCode=" + productCode + "] from loan-credit-factory: " +
                    ex.getLocalizedMessage());
        }
    }

    /**
     * Maps ProductByCodeResponseDto to ProductResponseDto for compatibility with existing code
     */
    private ProductResponseDto mapToProductResponseDto(ProductByCodeResponseDto productByCodeResponse) {
        ProductResponseDto productResponse = new ProductResponseDto();
        productResponse.setStatus(productByCodeResponse.getStatus() != null && productByCodeResponse.getStatus().equals("success"));
        productResponse.setResponseCode(200);
        productResponse.setResponseMessage(productByCodeResponse.getMessage());

        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        ProductByCodeResponseDto.ProductData sourceData = productByCodeResponse.getData();

        if (sourceData != null) {
            productData.setId(sourceData.getProductId());
            productData.setName(sourceData.getName());
            productData.setCode(sourceData.getCode());
            productData.setDescription(sourceData.getDescription());
            productData.setCurrency(sourceData.getCurrency());
            productData.setCurrencyId(sourceData.getCurrencyId());
            productData.setProductCategoryId(sourceData.getProductCategoryId());
            productData.setProductCategoryName(sourceData.getProductCategory());
            productData.setProductTypeId(sourceData.getProductTypeId());
            productData.setProductTypeName(sourceData.getProductTypeName());
            productData.setDateCreated(sourceData.getCreatedAt());
            productData.setLastModifiedDate(sourceData.getUpdatedAt());

            // Note: Some fields from ProductByCodeResponseDto are not directly mapped as they don't exist in ProductResponseDto
            // The existing code may need to be updated if these fields are required
        }

        productResponse.setResponseData(productData);
        return productResponse;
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
