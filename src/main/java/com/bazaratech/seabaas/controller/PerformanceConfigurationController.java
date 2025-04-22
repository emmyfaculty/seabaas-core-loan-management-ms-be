package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.PerfomanceConfigurationDto;
import com.bazaratech.seabaas.model.lms.PerformanceConfigurationModel;
import com.bazaratech.seabaas.services.PerformanceConfigurationService;
import com.bazaratech.seabaas.util.CommonUtil;

import com.bazaratech.seabaas.util.LoggerUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Defines an API for Performance configurations
 */
@Tag(name = "Performance configuration", description = "Performance configuration services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/perfomance-configuration")
public class PerformanceConfigurationController {

    private final PerformanceConfigurationService performanceConfigurationService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
//    @Autowired
//    private LoggerUtil log;
    public PerformanceConfigurationController(PerformanceConfigurationService performanceConfigurationService,RetrieveUserDetailsService retrieveUserDetailsService) {
        this.performanceConfigurationService = performanceConfigurationService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }


    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    @PostMapping(value = "/create-perfomance-configuration", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerformanceConfigurationModel> createPerfomanceConfiguration(
            @RequestBody @Valid PerfomanceConfigurationDto perfomanceConfigurationDto,
            HttpServletRequest httpServletRequest) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        
        return ResponseEntity.ok(performanceConfigurationService.createPerfomanceConfiguration(perfomanceConfigurationDto));
                   
    }

    /**
     * Defines an endpoint to retrieve the list of performance configurations.
     * This endpoint retrieves all the performance configurations available in the system.
     *
     * @return A {@link ResponseEntity} containing a list of {@link PerformanceConfigurationModel} objects, each representing
     *         a performance configuration.
     **/
    @GetMapping(value = "/get-perfomance-configurations", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PerformanceConfigurationModel>> getPerformanceConfigurations() {

        return ResponseEntity.ok(performanceConfigurationService.getPerformanceConfigurations());
    }

    /**
     * Defines an endpoint to update a performance configuration by its ID.
     * This endpoint allows clients to update an existing performance configuration identified by its unique ID.
     *
     * @param id The unique identifier (UUID) of the performance configuration to be updated.
     * @param perfomanceConfigurationDto A {@link PerfomanceConfigurationDto} object containing the updated configuration details.
     *
     * @return A {@link ResponseEntity} indicating the result of the operation
     **/
    @PutMapping(value = "/update-perfomance-configuration/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> updatePerformanceConfiguration(
            @PathVariable("id") UUID id,
            @RequestBody @Valid PerfomanceConfigurationDto perfomanceConfigurationDto) {

        return ResponseEntity.ok(performanceConfigurationService.updatePerformanceConfiguration(id, perfomanceConfigurationDto));
    }

    /**
     * Defines an endpoint to delete a performance configuration by its ID.
     * This endpoint allows clients to delete a performance configuration identified by its unique ID.
     *
     * @param id The unique identifier (UUID) of the performance configuration to be deleted.
     **/
    @DeleteMapping(value = "/delete-perfomance-configuration/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> deletePerformanceConfiguration(@PathVariable("id") UUID id) {

        performanceConfigurationService.deletePerformanceConfiguration(id);
        return ResponseEntity.ok("Performance configuration deleted successfully");
    }
    
}
