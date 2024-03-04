package com.bazaratech.seabaas.util;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class LoanAccountNumberGenerator {
    public static String generateLoanAccountNumber(Date loanCreationDate, String customerNumber, BigDecimal loanPrincipal, String currency, UUID productId) {
        try {
            String uuidPart = productId.toString().replaceAll("-", "");
            String customerIdPart = customerNumber.replaceAll("[^a-zA-Z0-9]", "");
            String principalPart = loanPrincipal.toString().replaceAll("[^0-9]", "");
            String datePart = new SimpleDateFormat("yyyyMMdd").format(loanCreationDate);
            String currencyPart = currency.replaceAll("[^a-zA-Z]", "");

            // Combine the extracted parts
            StringBuilder combinedString = new StringBuilder(uuidPart + customerIdPart + principalPart + datePart + currencyPart);

            // Ensure the combined string is exactly 12 characters
            if (combinedString.length() > 12) {
                combinedString = new StringBuilder(combinedString.substring(0, 12));
            } else if (combinedString.length() < 12) {
                while (combinedString.length() < 12) {
                    combinedString.append("0");
                }
            }

            return combinedString.toString();
        } catch (Exception e) {
            // Handle any exceptions or return a default value
            System.err.println("Error generating loan account number: " + e.getMessage());
            return "000000000000"; // or throw an exception, return a default value, etc.
        }
    }
}

