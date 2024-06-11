package com.bazaratech.seabaas.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RepaymentDateDto {
        private LocalDate startDate;
        private int remainTenure;
    }