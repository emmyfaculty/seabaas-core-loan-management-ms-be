package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Paginated response containing bulk upload summaries")
public class BulkLoanPageResponse {

    @Schema(description = "Paginated list of bulk upload summaries")
    private Page<BulkUploadSummaryModel> items;
}
