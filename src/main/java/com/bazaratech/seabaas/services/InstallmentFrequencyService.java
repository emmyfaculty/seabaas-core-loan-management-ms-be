package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.model.InstallmentFrequencyModel;
import com.bazaratech.seabaas.repository.InstallmentFrequencyRepository;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InstallmentFrequencyService {
    private final InstallmentFrequencyRepository installmentFrequencyRepository;
    private final ModelMapper modelMapper;

    public InstallmentFrequencyService(InstallmentFrequencyRepository installmentFrequencyRepository, ModelMapper modelMapper) {
        this.installmentFrequencyRepository = installmentFrequencyRepository;
        this.modelMapper = modelMapper;
    }

    public ResponseBodyWrapperDto<List<InstallmentFrequencyDto>> getAllFrequencies(){
        List<InstallmentFrequencyDto> frequencyDtos = installmentFrequencyRepository.findAll()
                .stream()
                .map(this::convertModelToDto)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatus(),
                frequencyDtos);
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public InstallmentFrequencyDto convertModelToDto(InstallmentFrequencyModel installmentFrequencyModel) {
        return modelMapper.map(installmentFrequencyModel, InstallmentFrequencyDto.class);
    }
}
