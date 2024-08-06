package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.repository.FloatingInterestDetailsRepository;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;

import java.util.Collection;

@Service
public class FloatingInterestService {
    private final FloatingInterestDetailsRepository floatingInterestDetailsRepository;

    public FloatingInterestService(FloatingInterestDetailsRepository floatingInterestDetailsRepository) {
        this.floatingInterestDetailsRepository = floatingInterestDetailsRepository;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<ResponseStatusDto> createInterestRecord(Collection<FloatingInterestDetailsModel> request){
        try {
            floatingInterestDetailsRepository.saveAll(request);
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc("0");
            statusDto.setStatusCode("Success");

            return new ResponseBodyWrapperDto<>(statusDto,null);
        }catch (Exception e){
            throw new BadRequestException("An Error occurred: "+e.getLocalizedMessage());
        }

    }
}
