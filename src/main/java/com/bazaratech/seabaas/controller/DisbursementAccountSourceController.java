package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.DisbursementAccountSourceDto;
import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.DisbursementAccountSourceService;
import com.bazaratech.seabaas.services.DisbursementMethodService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans/disbursement-account-source")
public class DisbursementAccountSourceController {
    private final DisbursementAccountSourceService disbursementAccountSourceService;

    public DisbursementAccountSourceController(DisbursementAccountSourceService disbursementAccountSourceService) {
        this.disbursementAccountSourceService = disbursementAccountSourceService;
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<DisbursementAccountSourceDto>>> getAllDisbursementSources(){

            return ResponseEntity.ok(disbursementAccountSourceService.getAllDisbursementSources());
    }
}
