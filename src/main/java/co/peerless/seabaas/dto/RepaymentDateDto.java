package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class RepaymentDateDto {
        private LocalDate startDate;
        private int remainTenure;
        private int moratoriumTenure;
        private MoratoriumTypeEnum moratoriumType;
    }