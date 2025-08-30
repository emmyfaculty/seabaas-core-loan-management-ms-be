package co.peerless.seabaas.services;

import co.peerless.seabaas.dto.request.PerfomanceConfigurationDto;
import co.peerless.seabaas.model.lms.PerformanceConfigurationModel;
import co.peerless.seabaas.repository.lms.PerfomanceConfigurationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class PerformanceConfigurationService {
    private final static Logger log = LoggerFactory.getLogger(PerformanceConfigurationService.class);

//    @Autowired
//    private LoggerUtil log;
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
