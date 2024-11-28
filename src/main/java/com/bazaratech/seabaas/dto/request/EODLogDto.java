package com.bazaratech.seabaas.dto.request;

import java.time.LocalDateTime;
import java.util.List;

import lombok.*;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString
public class EODLogDto {
    private List<EODLogDataDto> logData;
}

