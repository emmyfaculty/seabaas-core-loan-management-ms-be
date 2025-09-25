package co.peerless.seabaas.util;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.UUID;


@Component
public class LoanUploadUtil {
    ;
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#.##########");

    private static LoggerUtil staticLogger;

    @Autowired
    public LoanUploadUtil(LoggerUtil logger) {
        LoanUploadUtil.staticLogger = logger;
    }

    public static String getCellValue(Cell cell) {
        DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        if (cell == null) return null;
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    LocalDateTime date = cell.getLocalDateTimeCellValue();
                    return date != null ? inputFormatter.format(date) : null;
                }
                BigDecimal numericValue = BigDecimal.valueOf(cell.getNumericCellValue());
                return DECIMAL_FORMAT.format(numericValue);
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            default:
                return null;
        }
    }

    public static UUID parseUUID(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            staticLogger.debug("Invalid UUID format: {}", value);
            return null;
        }
    }

    public static Double parseDouble(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            staticLogger.debug("Invalid double format: {}", value);
            return null;
        }
    }

    public static Integer parseInteger(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            staticLogger.debug("Invalid integer format: {}", value);
            return null;
        }
    }

    public static Boolean parseBoolean(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return Boolean.parseBoolean(value);
        } catch (Exception e) {
            staticLogger.debug("Invalid boolean format: {}", value);
            return null;
        }
    }
}