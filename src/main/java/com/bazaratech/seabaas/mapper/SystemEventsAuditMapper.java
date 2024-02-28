package com.bazaratech.seabaas.mapper;

import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface SystemEventsAuditMapper {
    SystemEventsAuditMapper INSTANCE = Mappers.getMapper(SystemEventsAuditMapper.class);
    @BeanMapping(ignoreByDefault = true)
    SystemEventsAuditModel systemEventsDtoToSystemEvents(SystemEventsAuditDto systemEventsAuditDto);

    @BeanMapping(ignoreByDefault = true)
    SystemEventsAuditDto systemEventsToSystemEventsDto(SystemEventsAuditModel systemEventsAudit);
    @BeanMapping(ignoreByDefault = true)
    List<SystemEventsAuditDto> systemEventsListToSystemEventsDtoList(List<SystemEventsAuditModel> product);
}
