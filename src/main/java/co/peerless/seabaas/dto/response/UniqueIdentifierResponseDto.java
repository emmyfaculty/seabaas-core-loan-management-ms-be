package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.model.lms.UniqueIdentifierModel;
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