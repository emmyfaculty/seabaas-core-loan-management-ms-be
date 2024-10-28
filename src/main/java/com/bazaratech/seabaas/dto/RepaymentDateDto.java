package com.bazaratech.seabaas.dto;

import java.time.LocalDate;

import com.bazaratech.seabaas.enums.MoratoriumTypeEnum;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RepaymentDateDto {
        private LocalDate startDate;
        private int remainTenure;
        private int moratoriumTenure;
        private MoratoriumTypeEnum moratoriumType;
    }