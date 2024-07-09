package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class PerfomanceConfigurationDto {

    private String name;
    private String description;
    private Integer startDPD;
    private Integer endDPD;
    private PerfomanceConfigurationEnum perfomanceCategory;

}

