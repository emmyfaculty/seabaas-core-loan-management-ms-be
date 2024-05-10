package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.SystemEventsAuditRepository;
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
public class SystemEventsAuditService {
    private final SystemEventsAuditRepository systemEventsAuditRepository;

    private final ModelMapper modelMapper;

    public SystemEventsAuditService(SystemEventsAuditRepository systemEventsAuditRepository, ModelMapper modelMapper) {
        this.systemEventsAuditRepository = systemEventsAuditRepository;
        this.modelMapper = modelMapper;
    }

    public void createEvent(SystemEventsAuditModel event){

        systemEventsAuditRepository.save(event);
    }

    public List<SystemEventsAuditModel> filterLoansEvents(UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        return systemEventsAuditRepository.findByLoanIdOrderByDateCreatedDesc(loanId).stream().
                peek(model ->
                        persistEvent(userProfile, "filterLoansEvents", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest)
                ).collect(Collectors.toList());
    }

    public Page<SystemEventsAuditModel> getAllEvents(Pageable pageable, HttpServletRequest httpServletRequest, UserProfileDto userProfile){
        return systemEventsAuditRepository.findAll(pageable).map(model ->{
            persistEvent(userProfile,"getAllEvents",model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return model;
        });
    }
    public SystemEventsAuditDto convertModelToDto(SystemEventsAuditModel systemEventsAuditModel) {
        return modelMapper.map(systemEventsAuditModel, SystemEventsAuditDto.class);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
    private void persistEvent(UserProfileDto userProfile, String filterLoansEvents, UUID loanId, LoanActivityState loanActivityState, HttpServletRequest httpServletRequest){
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(filterLoansEvents);
        systemEventsAuditModel.setEventType(loanActivityState);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails("");
        systemEventsAuditModel.setActorId(userProfile.getId());
        systemEventsAuditModel.setActorUsername(userProfile.getEmail());
        systemEventsAuditModel.setCreatedBy(userProfile.getFirstname()+" "+ userProfile.getLastname());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditRepository.save(systemEventsAuditModel);

    }
}
