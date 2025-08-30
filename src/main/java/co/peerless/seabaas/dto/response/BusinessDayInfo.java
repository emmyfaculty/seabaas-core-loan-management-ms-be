package co.peerless.seabaas.dto.response;
import lombok.Data;

@Data
public class BusinessDayInfo {
    private boolean success;
    private BusinessData data;
}
