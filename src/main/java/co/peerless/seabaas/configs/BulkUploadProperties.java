package co.peerless.seabaas.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "bulk-upload")
@Getter
@Setter
public class BulkUploadProperties {
    private int batchSize;
}
