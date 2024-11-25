package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.DisbursementMethodModel;
import com.bazaratech.seabaas.repository.lms.DisbursementMethodRepository;

import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DisbursementMethodService {
    private final DisbursementMethodRepository disbursementMethodRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
@Autowired
    public DisbursementMethodService(DisbursementMethodRepository disbursementMethodRepository, ModelMapper modelMapper) {
        this.disbursementMethodRepository = disbursementMethodRepository;
        this.modelMapper = modelMapper;
    }

    public ResponseBodyWrapperDto<List<DisbursementMethodDto>> getAllDisbursementMethods(){
        List<DisbursementMethodDto> disbursementMethodDto = disbursementMethodRepository.findAll()
                .stream()
                .map(this::convertModelToDto)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatus(),
                disbursementMethodDto);
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public DisbursementMethodDto convertModelToDto(DisbursementMethodModel disbursementMethodModel) {
        return modelMapper.map(disbursementMethodModel, DisbursementMethodDto.class);
    }

    public boolean isDisbursementDateRequired(DisbursementMethodEnum displayName) {
    return displayName.equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE);
    }
}
