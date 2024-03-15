package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.SystemEventsAuditRepository;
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

    public List<SystemEventsAuditDto> filterLoansEvents(UUID loanId, RequestBodyWrapperDto requestBodyWrapperDto) {

            return systemEventsAuditRepository.findByLoanIdOrderByDateCreatedDesc(loanId)
                    .stream().map(this::convertModelToDto).collect(Collectors.toList());
    }

    public Page<SystemEventsAuditModel> getAllEvents(Pageable pageable, RequestBodyWrapperDto requestBodyWrapperDto){
        return systemEventsAuditRepository.findAll(pageable);
    }
    public SystemEventsAuditDto convertModelToDto(SystemEventsAuditModel systemEventsAuditModel) {
        return modelMapper.map(systemEventsAuditModel, SystemEventsAuditDto.class);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
}
