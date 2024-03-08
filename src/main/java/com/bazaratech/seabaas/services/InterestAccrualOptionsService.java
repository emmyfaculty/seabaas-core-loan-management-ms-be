package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.InterestAccrualOptionsDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.DisbursementMethodModel;
import com.bazaratech.seabaas.model.InterestAccrualOptionsModel;
import com.bazaratech.seabaas.repository.DisbursementMethodRepository;
import com.bazaratech.seabaas.repository.InterestAccrualOptionsRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class InterestAccrualOptionsService {
    private final InterestAccrualOptionsRepository interestAccrualOptionsRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
@Autowired
    public InterestAccrualOptionsService(InterestAccrualOptionsRepository interestAccrualOptionsRepository, ModelMapper modelMapper) {
    this.interestAccrualOptionsRepository = interestAccrualOptionsRepository;
        this.modelMapper = modelMapper;
    }

    public ResponseBodyWrapperDto<List<InterestAccrualOptionsDto>> getAllInterestAccrualOption(){
        List<InterestAccrualOptionsDto> interestAccrualOptionsDto = interestAccrualOptionsRepository.findAll()
                .stream()
                .map(this::convertModelToDto)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatus(),
                interestAccrualOptionsDto);
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public InterestAccrualOptionsDto convertModelToDto(InterestAccrualOptionsModel interestAccrualOptionsModel) {
        return modelMapper.map(interestAccrualOptionsModel, InterestAccrualOptionsDto.class);
    }
    public boolean interestAccrualOptions(UUID interestOptionId){
        Optional<InterestAccrualOptionsModel> interestAccrualOptionsModelOptional = interestAccrualOptionsRepository.findById(interestOptionId);
        if (interestAccrualOptionsModelOptional.isPresent()){
            InterestAccrualOptionsModel inDB = interestAccrualOptionsModelOptional.get();
            return inDB.getAccrualBehaviour() == 1;
        }else{
            throw new NotFoundException("Interest Accrual Option with Id: "+interestOptionId+" not found!");
        }
    }
}
