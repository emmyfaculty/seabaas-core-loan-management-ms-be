package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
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

