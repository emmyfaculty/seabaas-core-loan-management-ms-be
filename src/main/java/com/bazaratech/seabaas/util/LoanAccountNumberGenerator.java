package com.bazaratech.seabaas.util;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class LoanAccountNumberGenerator {

    public String generateLoanAccountNumber(Date loanCreationDate, String customerNumber,
                                                   BigDecimal loanPrincipal, String currency, UUID productId) {
        // Format the date component
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyMMdd");
        String datePart = dateFormat.format(loanCreationDate);

        // Extract a portion of the UUID for the product ID
        String productUuidPart = extractUuidPart(productId);

        // Format the loan principal without decimal points
        String principalPart = loanPrincipal.setScale(0, BigDecimal.ROUND_DOWN).toString();

        // Ensure customer number is 4 digits long
        String formattedCustomerNumber = String.format("%04d", Integer.parseInt(customerNumber));

        // Combine the components to form the account number
        String accountNumber = datePart + formattedCustomerNumber + principalPart + currency + productUuidPart;

        // Ensure the account number is 12 digits long, truncate or pad as needed
        if (accountNumber.length() > 12) {
            accountNumber = accountNumber.substring(0, 12);
        } else if (accountNumber.length() < 12) {
            accountNumber = String.format("%-12s", accountNumber).replace(' ', '0');
        }

        return accountNumber;
    }

    private static String extractUuidPart(UUID uuid) {
        // Extract a portion of the UUID to include in the account number
        String uuidString = uuid.toString();
        return uuidString.substring(0, 4); // Adjust the length as needed
    }

    /*
    public static void main(String[] args) {
        // Example of how to use the method
        Date loanCreationDate = new Date();
        String customerNumber = "123";
        BigDecimal loanPrincipal = new BigDecimal("5000");
        String currency = "USD";
        UUID productId = UUID.randomUUID();

        String loanAccountNumber = generateLoanAccountNumber(loanCreationDate, customerNumber,
                loanPrincipal, currency, productId);
        System.out.println("Generated Loan Account Number: " + loanAccountNumber);
    }

     */
}

