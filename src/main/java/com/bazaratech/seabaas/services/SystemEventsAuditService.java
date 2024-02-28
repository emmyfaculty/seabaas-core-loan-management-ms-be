package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.SystemEventsAuditRepository;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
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

    public SystemEventsAuditDto createEvent(SystemEventsAuditDto newEvent){

        SystemEventsAuditModel event = modelMapper.map(newEvent,SystemEventsAuditModel.class);

        // to be updated with actual creator details
        event.setCreatedBy("");
        event.setDateCreated(getCurrentTimestamp());

        SystemEventsAuditModel savedEvent = systemEventsAuditRepository.save(event);

        return modelMapper.map(savedEvent,SystemEventsAuditDto.class);
    }

    public List<SystemEventsAuditDto> filterLoansEvents(UUID loanId) {
        if (loanId != null) {
            return systemEventsAuditRepository.findById(loanId).stream().map(this::convertModelToDto).collect(Collectors.toList());
        } else {
            return systemEventsAuditRepository.findAll().stream().map(this::convertModelToDto).collect(Collectors.toList());
        }
    }

    public Page<SystemEventsAuditModel> getAllEvents(Pageable pageable){
        return systemEventsAuditRepository.findAll(pageable);
    }
    public SystemEventsAuditDto convertModelToDto(SystemEventsAuditModel systemEventsAuditModel) {
        return modelMapper.map(systemEventsAuditModel, SystemEventsAuditDto.class);
    }
    private LocalDateTime getCurrentTimestamp(){
        return LocalDateTime.now();
    }
}
