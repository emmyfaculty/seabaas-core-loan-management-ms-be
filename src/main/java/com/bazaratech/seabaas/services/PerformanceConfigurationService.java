package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.bazaratech.seabaas.util.CommonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.PricingConfigurationDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.PerfomanceConfigurationDto;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.PerformanceConfigurationModel;
import com.bazaratech.seabaas.repository.PerfomanceConfigurationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import jakarta.validation.Valid;

import static com.bazaratech.seabaas.util.CommonUtil.extractBranchCode;
import static com.bazaratech.seabaas.util.Constants.*;

@Service
public class PerformanceConfigurationService {
    private final static Logger log = LoggerFactory.getLogger(PerformanceConfigurationService.class);
    private final ObjectMapper objectMapper;
    private final String branchCode = "HQ";
    private final String SYSTEM_NAME = "loan management service";
    private final PerfomanceConfigurationRepository performanceConfigurationRepository;

    @Autowired
    public PerformanceConfigurationService(ObjectMapper objectMapper,
            PerfomanceConfigurationRepository performanceConfigurationRepository) {
        this.objectMapper = objectMapper;
        this.performanceConfigurationRepository = performanceConfigurationRepository;
    }

    @Secured("SUPER_ADMIN") //Only a super admin should be able to update or create performance criteria
    public PerformanceConfigurationModel createPerfomanceConfiguration(
            PerfomanceConfigurationDto perfomanceConfigurationDto) {

        PerformanceConfigurationModel performanceConfigurationModel = new PerformanceConfigurationModel();
        performanceConfigurationModel.setLm_id(UUID.randomUUID());
        performanceConfigurationModel.setLm_name(perfomanceConfigurationDto.getName());
        performanceConfigurationModel.setLm_description(perfomanceConfigurationDto.getName());
        performanceConfigurationModel.setLm_startDpd(perfomanceConfigurationDto.getStartDPD());
        performanceConfigurationModel.setLm_endDpd(perfomanceConfigurationDto.getEndDPD());
        performanceConfigurationModel.setLm_performanceClassification(perfomanceConfigurationDto.getPerfomanceCategory());

        return performanceConfigurationRepository.save(performanceConfigurationModel);

    }

    public List<PerformanceConfigurationModel> getPerformanceConfigurations() {
        return performanceConfigurationRepository.findAll();
    }

    public void deletePerformanceConfiguration(UUID id) {
        performanceConfigurationRepository.deleteById(id);
    }

    public Object updatePerformanceConfiguration(UUID id, @Valid PerfomanceConfigurationDto perfomanceConfigurationDto) {

            PerformanceConfigurationModel performanceConfigurationModel = performanceConfigurationRepository.findById(id).get();

            if(performanceConfigurationModel == null) {
                return ResponseEntity.notFound().build();
            } else {
                performanceConfigurationModel.setLm_name(perfomanceConfigurationDto.getName());
                performanceConfigurationModel.setLm_description(perfomanceConfigurationDto.getName());
                performanceConfigurationModel.setLm_startDpd(perfomanceConfigurationDto.getStartDPD());
                performanceConfigurationModel.setLm_endDpd(perfomanceConfigurationDto.getEndDPD());
                performanceConfigurationRepository.save(performanceConfigurationModel);
                return ResponseEntity.ok(performanceConfigurationModel);
            }
    }

}
