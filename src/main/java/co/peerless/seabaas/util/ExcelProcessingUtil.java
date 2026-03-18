package co.peerless.seabaas.util;

import co.peerless.seabaas.dto.LoanInterestRateDto;
import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.*;

@Slf4j
public class ExcelProcessingUtil {
    public static List<LoanInterestRateDto> convertExcelRows(MultipartFile file) throws IOException {
        if(file.isEmpty()){
            throw new IllegalArgumentException("File is empty, please populate your excel file");
        }
//        if(!Objects.requireNonNull(file.getOriginalFilename()).endsWith(".xlsx") && !file.getOriginalFilename().endsWith(".xls")){
//            throw new IllegalArgumentException("Invalid file format. Please upload a .xlsx or .xls file");
//        }

        if(!Objects.requireNonNull(file.getOriginalFilename()).endsWith(".csv")){
            throw new IllegalArgumentException("Invalid file format. Please upload a .csv file");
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
        }
    }

    public static List<LoanInterestRateDtoV2> convertCSVRows(MultipartFile file) throws IOException {

        List<LoanInterestRateDtoV2> result = new ArrayList<>();
        Set<String> loanAccountsSeen = new HashSet<>();

//        if (file.isEmpty()) {
//            result.add(new LoanInterestRateDtoV2(null, null, false, "fail", "File is empty"));
//            return result;
//        }
//
//        if (!Objects.requireNonNull(file.getOriginalFilename()).toLowerCase().endsWith(".csv")) {
//            result.add(new LoanInterestRateDtoV2(null, null, false, "fail", "Invalid file format. Only CSV allowed"));
//            return result;
//        }

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreHeaderCase(true)
                .setTrim(true)
                .build();

        try (
                Reader reader = new InputStreamReader(file.getInputStream());
                CSVParser csvParser = new CSVParser(reader, format)
        ) {

//            Map<String, Integer> headers = csvParser.getHeaderMap();

//            if (!headers.containsKey("loanAccount") || !headers.containsKey("interestRate")) {
//                result.add(new LoanInterestRateDtoV2(null, null, false, "fail",
//                        "Missing required columns: loanAccount, interestRate"));
//                return result;
//            }

            for (CSVRecord record : csvParser) {

                String loanAccount = trimQuotes(record.get("loanAccount"));
                String rateStr = trimQuotes(record.get("interestRate"));

                BigDecimal interestRate = null;
                String reason = null;

                try {

                    if (loanAccount == null || loanAccount.isEmpty()) {
                        reason = "Loan account is empty";
                    }

                    if (loanAccountsSeen.contains(loanAccount)) {
                        reason = "Duplicate loan account in file";
                    }

                    if (rateStr == null || rateStr.isEmpty()) {
                        reason = "Interest rate is empty";
                    }

                    if (reason == null) {

                        interestRate = new BigDecimal(rateStr);

                        if (interestRate.compareTo(BigDecimal.ZERO) <= 0
                                || interestRate.compareTo(new BigDecimal("100")) > 0) {
                            reason = "Interest rate must be between 0 and 100";
                        }
                    }

                    loanAccountsSeen.add(loanAccount);

                } catch (Exception e) {
                    reason = "Invalid interest rate format";
                }

                boolean valid = reason == null;

                result.add(new LoanInterestRateDtoV2(
                        loanAccount,
                        interestRate,
                        valid,
                        valid ? "pass" : "fail",
                        reason
                ));
            }
        }

        return result;
    }

    private static String trimQuotes(String value) {

        if (value == null) {
            return null;
        }

        value = value.trim();

        if (value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }

        return value.trim();
    }

}
