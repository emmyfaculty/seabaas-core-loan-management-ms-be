package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.PerfomanceConfigurationDto;
import com.bazaratech.seabaas.model.PerformanceConfigurationModel;
import com.bazaratech.seabaas.services.PerformanceConfigurationService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.repository.query.Param;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;


@Tag(name = "Performance configuration", description = "Performance configuration services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/perfomance-configuration")
public class PerformanceConfigurationController {

    private final PerformanceConfigurationService performanceConfigurationService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public PerformanceConfigurationController(PerformanceConfigurationService performanceConfigurationService,RetrieveUserDetailsService retrieveUserDetailsService) {
        this.performanceConfigurationService = performanceConfigurationService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PostMapping(value = "/create-perfomance-configuration", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerformanceConfigurationModel> createPerfomanceConfiguration(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid PerfomanceConfigurationDto perfomanceConfigurationDto,
            HttpServletRequest httpServletRequest) {   

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        
        return ResponseEntity.ok(performanceConfigurationService.createPerfomanceConfiguration(perfomanceConfigurationDto));
                   
    }

    @GetMapping(value = "/get-perfomance-configurations", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PerformanceConfigurationModel>> getPerformanceConfigurations( @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(performanceConfigurationService.getPerformanceConfigurations());
    }


    @PutMapping(value = "/update-perfomance-configuration/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)  
    public ResponseEntity<Object> updatePerformanceConfiguration(
            @PathVariable("id") UUID id,
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid PerfomanceConfigurationDto perfomanceConfigurationDto,
            HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(performanceConfigurationService.updatePerformanceConfiguration(id, perfomanceConfigurationDto));
    }


    @DeleteMapping(value = "/delete-perfomance-configuration/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> deletePerformanceConfiguration(@PathVariable("id") UUID id, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        performanceConfigurationService.deletePerformanceConfiguration(id);
        return ResponseEntity.ok("Performance configuration deleted successfully");
    }
    
}
