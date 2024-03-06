package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.ProductService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans/product")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves all loans.")
    public ResponseEntity<ResponseBodyWrapperDto<List<ProductDto>>> getAllProducts(){

            return ResponseEntity.ok(productService.getAllProducts());
    }
}
