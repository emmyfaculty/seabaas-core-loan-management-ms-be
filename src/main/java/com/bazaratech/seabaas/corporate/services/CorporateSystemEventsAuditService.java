package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.CorporateSystemEventsAuditModel;
import com.bazaratech.seabaas.corporate.repository.CorporateSystemEventsAuditRepository;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CorporateSystemEventsAuditService {
    private final CorporateSystemEventsAuditRepository systemEventsAuditRepository;

    private final ModelMapper modelMapper;

    public CorporateSystemEventsAuditService(CorporateSystemEventsAuditRepository systemEventsAuditRepository, ModelMapper modelMapper) {
        this.systemEventsAuditRepository = systemEventsAuditRepository;
        this.modelMapper = modelMapper;
    }

    public void createEvent(CorporateSystemEventsAuditModel event){

        systemEventsAuditRepository.save(event);
    }

    public List<CorporateSystemEventsAuditModel> filterLoansEvents(UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        return systemEventsAuditRepository.findByLoanIdOrderByDateCreatedDesc(loanId).stream().
                peek(model ->
                        persistEvent("filterCorporateLoansEvents", model.getLoanId(), httpServletRequest, userProfile)
                ).collect(Collectors.toList());
    }

    public Page<CorporateSystemEventsAuditModel> getAllEvents(Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile){
        return systemEventsAuditRepository.findAll(pageable).map(model ->{
            persistEvent("getAllEvents",model.getLoanId(), httpServletRequest, userProfile);
            return model;
        });
    }
    public SystemEventsAuditDto convertModelToDto(CorporateSystemEventsAuditModel systemEventsAuditModel) {
        return modelMapper.map(systemEventsAuditModel, SystemEventsAuditDto.class);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
    private void persistEvent(String filterLoansEvents, UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile){
        CorporateSystemEventsAuditModel systemEventsAuditModel = new CorporateSystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(filterLoansEvents);
        systemEventsAuditModel.setEventType(LoanActivityState.RETRIEVE);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson((RequestBodyWrapperDto) null));
        systemEventsAuditModel.setActorId(userProfile.getId());
        systemEventsAuditModel.setActorUsername(userProfile.getEmail());
        systemEventsAuditModel.setCreatedBy(userProfile.getEmail());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditRepository.save(systemEventsAuditModel);

    }
}
