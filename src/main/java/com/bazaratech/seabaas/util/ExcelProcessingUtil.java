package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.dto.LoanInterestRateDto;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
@Slf4j
public class ExcelProcessingUtil {
    public static List<LoanInterestRateDto> convertExcelRows(MultipartFile file) throws IOException {
        if(file.isEmpty()){
            throw new IllegalArgumentException("File is empty, please populate your excel file");
        }
        if(!Objects.requireNonNull(file.getOriginalFilename()).endsWith(".xlsx") && !file.getOriginalFilename().endsWith(".xls")){
            throw new IllegalArgumentException("Invalid file format. Please upload a .xlsx or .xls file");
        }
        try (XSSFWorkbook workbook = new XSSFWorkbook(file.getInputStream())) {
            int sheetIndex = workbook.getActiveSheetIndex();
            XSSFSheet sheetToProcess = workbook.getSheetAt(sheetIndex);

            // Read headers
            Iterator<Row> rows = sheetToProcess.rowIterator();
            if (!rows.hasNext()) {
                throw new IllegalArgumentException("The Excel file has no rows to process.");
            }

            Row headerRow = rows.next();
            List<String> headers = new ArrayList<>();
            for (Cell headerCell : headerRow) {
                String headerValue = headerCell.getStringCellValue().trim();
                if (!headerValue.isEmpty()) {
                    headers.add(headerValue);
                }
            }

            if (headers.isEmpty()) {
                throw new IllegalArgumentException("No valid headers found in the Excel file.");
            }

            List<LoanInterestRateDto> rowResult = new ArrayList<>();

            // Process rows
            rows.forEachRemaining(row -> {
                Map<String, Object> rowMap = new LinkedHashMap<>();
                boolean isRowValid = false;

                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = row.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    Object cellValue = getCellValue(cell);

                    if (cellValue != null && !(cellValue instanceof String && ((String) cellValue).isBlank())
                            && !(cellValue instanceof Double && (Double) cellValue == 0)) {
                        isRowValid = true;
                    }

                    rowMap.put(headers.get(i), cellValue);
                }

                if (isRowValid) {
                    rowResult.add((LoanInterestRateDto) rowMap);
                }
            });

            return rowResult;
        } catch (IOException e) {
            throw new RuntimeException("Unable to process file. Please try again.", e);
        }
    }

    private static Object getCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }

        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue();
                } else {
                    return cell.getNumericCellValue();
                }
            case BOOLEAN:
                return cell.getBooleanCellValue();
            case FORMULA:
                return cell.getCellFormula();
            case BLANK:
                return null;
            default:
                return null;
        }
    }
}
