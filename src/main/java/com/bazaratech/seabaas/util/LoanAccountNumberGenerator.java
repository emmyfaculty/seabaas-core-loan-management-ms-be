package com.bazaratech.seabaas.util;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class LoanAccountNumberGenerator {
    public static String generateLoanAccountNumber(Timestamp loanCreationDate, String customerNumber, BigDecimal loanPrincipal, String currency, UUID productId, UUID loanId) {
        return generateChecksum(productId, customerNumber, loanPrincipal,currency,loanCreationDate, loanId);
    }
    public static String generateChecksum(UUID productId, String customerNumber, BigDecimal loanAmount, String currency, Timestamp createdDate, UUID loanId) {
            String concatenatedData = productId.toString() + customerNumber + loanAmount.toString() + currency + formatDate(createdDate) + loanId.toString();

            long checksum = 0;
            for (char character : concatenatedData.toCharArray()) {
                checksum += character;
            }

        return "LM"+String.format("%08d", checksum % 100000000L);
    }

    private static String formatDate(Date date) {
        // Format the date as "yyyyMMdd"
        return new SimpleDateFormat("yyyyMMddmmSS").format(date);
    }
}

