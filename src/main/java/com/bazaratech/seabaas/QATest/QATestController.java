package com.bazaratech.seabaas.QATest;

import com.bazaratech.seabaas.client.product.ProductRetrieverClient;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Get-Loan Product Details", description = "API for fetching Loan Product details for QA Tests")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/test/product")
public class QATestController {

    private final ProductsRetrieverClient productsRetrieverClient;
    private final ProductRetrieverClient productRetrieverClient;

    @Autowired
    public QATestController(final ProductsRetrieverClient productsRetrieverClient,
                            final ProductRetrieverClient productRetrieverClient) {
        this.productsRetrieverClient = productsRetrieverClient;
        this.productRetrieverClient = productRetrieverClient;
    }
    @Operation(summary = "Fetch Loan Product By Name")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "400", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ProductResponseDto fetchLoanProductByName(@RequestParam(value = "name", required = true) String productName) {

        ResponseEntity<ProductArrayResponse> response = productsRetrieverClient.fetchProducts(1, 1000);

        if (response.getStatusCode().is2xxSuccessful())
            if (response.getBody().getResponseData().getProducts() != null) {
                Products.ProductDataDto productResponseDto = response.getBody().getResponseData().getProducts().stream()
                        .filter(product -> product.getName().equalsIgnoreCase(productName))
                        .findFirst().get();

                return productRetrieverClient.fetchProductDetails(productResponseDto.getId(), "").getBody();
            } else {
                throw new NotFoundException("No credit product found with the name : " + productName);
            }
        else if (response.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("No credit product found with the name : " + productName);
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }

}
