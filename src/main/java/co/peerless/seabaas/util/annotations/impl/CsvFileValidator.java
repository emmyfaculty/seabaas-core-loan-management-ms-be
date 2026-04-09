package co.peerless.seabaas.util.annotations.impl;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.io.Reader;
import java.util.Map;
import java.util.Objects;
import co.peerless.seabaas.util.annotations.ValidCsvFile;


public class CsvFileValidator implements ConstraintValidator<ValidCsvFile, MultipartFile> {
    @Override
    public boolean isValid(MultipartFile file, ConstraintValidatorContext context) {

        try {
            if (file == null || file.isEmpty()) {
                buildMessage(context, "File is empty");
                return false;
            }

            if (!Objects.requireNonNull(file.getOriginalFilename())
                    .toLowerCase().endsWith(".csv")) {
                buildMessage(context, "Invalid file format. Only CSV allowed");
                return false;
            }

            CSVFormat format = CSVFormat.DEFAULT.builder()
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreHeaderCase(true)
                    .setTrim(true)
                    .build();

            try (
                    Reader reader = new InputStreamReader(file.getInputStream());
                    CSVParser parser = new CSVParser(reader, format)
            ) {

                Map<String, Integer> headers = parser.getHeaderMap();

                if (!headers.containsKey("Loan Account") || !headers.containsKey("Interest Rate") || !headers.containsKey("New Interest Rate")) {
                    buildMessage(context, "Missing required columns: Loan Account, Interest Rate, New Interest Rate");
                    return false;
                }
            }

        } catch (Exception e) {
            buildMessage(context, "Error processing CSV file");
            return false;
        }

        return true;
    }

    private void buildMessage(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message)
                .addConstraintViolation();
    }
}
