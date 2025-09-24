package co.peerless.seabaas.util;

import org.apache.poi.ss.usermodel.Cell;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.UUID;


@Component
public class LoanUploadUtil {

    private static LoggerUtil staticLogger;

    @Autowired
    public LoanUploadUtil(LoggerUtil logger) {
        LoanUploadUtil.staticLogger = logger; // assign to static field
    }

    public static String getCellValue(Cell cell) {
        if (cell == null) return null;
      return   cell.getStringCellValue().trim();
//        switch (cell.getCellType()) {
//            case STRING:
//                return cell.getStringCellValue().trim();
//            case NUMERIC:
//                double numericValue = cell.getNumericCellValue();
//                if (numericValue == Math.floor(numericValue)) {
//                    return String.valueOf((int) numericValue);
//                }
//                return String.valueOf(numericValue);
//            case BOOLEAN:
//                return String.valueOf(cell.getBooleanCellValue());
//            default:
//                return null;
//        }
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
