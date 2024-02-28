package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.mapper.SystemEventsAuditMapper;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.SystemEventsAuditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class SystemEventsAuditService {
    @Autowired
    SystemEventsAuditRepository systemEventsAuditRepository;

    SystemEventsAuditMapper systemEventsAuditMapper;

    /*@Autowired
    public LoanService(LoanRepository loanRepository, LoanMapper loanMapper, ProductMapper productMapper) {
        this.loanRepository = loanRepository;
        this.loanMapper = loanMapper;
        this.productMapper = productMapper;
    }
     */
    public SystemEventsAuditDto createEvent(SystemEventsAuditDto newEvent){
        SystemEventsAuditModel event = systemEventsAuditMapper.systemEventsDtoToSystemEvents(newEvent);

        // to be updated with actual creator details
        event.setCreatedBy("");
        event.setDateCreated(getCurrentTimestamp());

        SystemEventsAuditModel savedEvent = systemEventsAuditRepository.save(event);
        return systemEventsAuditMapper.systemEventsToSystemEventsDto(savedEvent);
    }

    public List<SystemEventsAuditDto> filterLoansEvents(UUID loanId) {
        if (loanId != null) {
            return systemEventsAuditMapper.systemEventsListToSystemEventsDtoList(systemEventsAuditRepository.findById(loanId).stream().toList());
        } else {
            return systemEventsAuditMapper.systemEventsListToSystemEventsDtoList(systemEventsAuditRepository.findAll());
        }
    }

    public Page<SystemEventsAuditModel> getAllEvents(Pageable pageable){
        return systemEventsAuditRepository.findAll(pageable);
    }

    private LocalDateTime getCurrentTimestamp(){
        return LocalDateTime.now();
    }
}
