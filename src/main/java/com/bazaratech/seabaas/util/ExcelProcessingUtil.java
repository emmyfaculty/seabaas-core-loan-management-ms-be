package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.dto.LoanInterestRateDto;
import com.bazaratech.seabaas.exceptions.ExcelProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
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
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rows = sheet.iterator();
            if (!rows.hasNext()) {
                throw new IllegalArgumentException("The Excel file has no rows to process.");
            }

            // Read headers
            Row headerRow = rows.next();
            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) {
                headers.add(cell.getStringCellValue().trim());
            }

            if (!new HashSet<>(headers).containsAll(List.of("loanAccount", "interestRate"))) {
                throw new IllegalArgumentException("Missing required columns: 'loanAccount', 'interestRate'.");
            }

            int loanAccountIndex = headers.indexOf("loanAccount");
            int interestRateIndex = headers.indexOf("interestRate");

            // Map rows to LoanInterestRateDto
            List<LoanInterestRateDto> result = new ArrayList<>();
            rows.forEachRemaining(row -> {
                String loanAccount = Optional.ofNullable(row.getCell(loanAccountIndex, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL))
                        .map(Cell::getStringCellValue)
                        .orElse("")
                        .trim();

                BigDecimal interestRate = Optional.ofNullable(row.getCell(interestRateIndex, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL))
                        .map(Cell::getNumericCellValue)
                        .map(BigDecimal::valueOf)
                        .orElse(BigDecimal.ZERO);

                if (!loanAccount.isEmpty() && interestRate.compareTo(BigDecimal.ZERO) > 0) {
                    result.add(new LoanInterestRateDto(loanAccount, interestRate));
                }
            });

            return result;
        }catch (Exception e){
            log.error("Could not process excel file, try again: " + e.getMessage());
            throw new ExcelProcessingException("Excel failed to process: " + e.getMessage());
        }
    }

}
