package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.dto.response.WaiverRequestResponseDto;
import com.bazaratech.seabaas.model.lms.WaiverRequestModel;
import com.bazaratech.seabaas.repository.lms.WaiverRequestRepository;

import com.bazaratech.seabaas.util.LoggerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WaiverRequestService {

    private final WaiverRequestRepository waiverRequestRepository;
    private final ModelMapper modelMapper;
//    @Autowired
//    private LoggerUtil log;

    public ResponseBodyWrapperDto<WaiverRequestResponseDto> fetchByRequestId(UUID requestId) {

        WaiverRequestModel waiverRequestModel = waiverRequestRepository.findByRequestId(requestId).orElse(null);
        if (waiverRequestModel != null) {
            WaiverRequestResponseDto response = modelMapper.map(waiverRequestModel, WaiverRequestResponseDto.class);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);
        }
         return new ResponseBodyWrapperDto<>(createResponseStatusDto(), null);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
