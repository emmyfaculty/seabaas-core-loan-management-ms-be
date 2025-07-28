package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.model.lms.UniqueIdentifierModel;
import lombok.*;

import java.util.List;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UniqueIdentifierResponseDto {
    private List<UniqueIdentifierModel> uniqueIdentifiers;
}