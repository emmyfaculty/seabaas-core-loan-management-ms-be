package co.peerless.seabaas.services;

import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.dto.response.WaiverRequestResponseDto;
import co.peerless.seabaas.model.lms.WaiverRequestModel;
import co.peerless.seabaas.repository.lms.WaiverRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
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
