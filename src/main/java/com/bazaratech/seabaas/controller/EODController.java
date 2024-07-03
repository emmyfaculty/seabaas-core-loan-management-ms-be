package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.model.AccuralRecordModel;
import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.services.AccuralRecordService;
import com.bazaratech.seabaas.services.EODService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/EOD")
public class EODController {
    private final EODService eodService;
    private final AccuralRecordService accuralRecordService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public EODController(EODService eodService, RetrieveUserDetailsService retrieveUserDetailsService, AccuralRecordService accuralRecordService) {
        this.eodService = eodService;
        this.accuralRecordService = accuralRecordService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> runEodSerivce(@RequestHeader("Authorization") String authorizationHeader,
            HttpServletRequest httpServletRequest, @RequestBody @Valid EODRunTriggerDto eodRunTriggerDto) {

       String token = retrieveToken(authorizationHeader);
       UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        Map<String, String> loanMap = new HashMap<>();

        eodService.runEODService(httpServletRequest, token, userProfile,loanMap, eodRunTriggerDto);
        
        return ResponseEntity.ok().build();
    }

    @GetMapping(value = "/getRecords",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<EODRecordModel>> getRecords(
            HttpServletRequest httpServletRequest) {
        return ResponseEntity.ok(eodService.getRecords());
    }

    @GetMapping(value = "/accural_transactions",produces = MediaType.APPLICATION_JSON_VALUE)
        public ResponseEntity<List<AccuralRecordModel>> getAccuralsPerLoan(@RequestParam UUID loanId, @RequestHeader("Authorization") String authorizationHeader) {
                String token = retrieveToken(authorizationHeader);
                return ResponseEntity.ok(accuralRecordService.getAccuralsPerLoan(loanId));
        }


}
