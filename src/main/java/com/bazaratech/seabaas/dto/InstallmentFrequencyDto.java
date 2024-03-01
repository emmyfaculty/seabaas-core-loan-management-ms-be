package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class InstallmentFrequencyDto {
    private UUID id;
    private String frequencyName;

    public InstallmentFrequencyDto(UUID id, String frequencyName) {
        this.id = id;
        this.frequencyName = frequencyName;
    }
    public InstallmentFrequencyDto(){

    }
}
