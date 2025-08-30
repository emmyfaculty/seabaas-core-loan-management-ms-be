package co.peerless.seabaas.util.converters;

import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.postgresql.util.PGobject;

import java.sql.SQLException;
import java.util.List;

@Converter
public class CustomDateRangeListConverter implements AttributeConverter<List<CustomRepaymentDateRange>, PGobject> {


    private static final ObjectMapper objectMapper = new ObjectMapper();

    static {
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Override
    public PGobject convertToDatabaseColumn(List<CustomRepaymentDateRange> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return null;
        }

        PGobject jsonObject = new PGobject();
        jsonObject.setType("jsonb");

        try {
            jsonObject.setValue(objectMapper.writeValueAsString(attribute));
            return jsonObject;
        } catch (SQLException | JsonProcessingException e) {
            throw new RuntimeException("Error converting to JSONB", e);
        }
    }

    @Override
    public List<CustomRepaymentDateRange> convertToEntityAttribute(PGobject dbData) {
        if (dbData == null || dbData.getValue() == null) {
            return null;
        }

        try {
            return objectMapper.readValue(dbData.getValue(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, CustomRepaymentDateRange.class));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error converting from JSONB", e);
        }
    }

}