package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.DisbursementAccountSourceDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.model.DisbursementAccountSourceModel;
import com.bazaratech.seabaas.repository.DisbursementAccountSourceRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DisbursementAccountSourceService {
    private final DisbursementAccountSourceRepository disbursementAccountSourceRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
@Autowired
    public DisbursementAccountSourceService(DisbursementAccountSourceRepository disbursementAccountSourceRepository, ModelMapper modelMapper) {
        this.disbursementAccountSourceRepository = disbursementAccountSourceRepository;
        this.modelMapper = modelMapper;
    }

    public ResponseBodyWrapperDto<List<DisbursementAccountSourceDto>> getAllDisbursementSources(){
        List<DisbursementAccountSourceDto> disbursementAccountSourceDto = disbursementAccountSourceRepository.findAll()
                .stream()
                .map(this::convertModelToDto)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatus(),
                disbursementAccountSourceDto);
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public DisbursementAccountSourceDto convertModelToDto(DisbursementAccountSourceModel disbursementAccountSourceModel) {
        return modelMapper.map(disbursementAccountSourceModel, DisbursementAccountSourceDto.class);
    }
}
