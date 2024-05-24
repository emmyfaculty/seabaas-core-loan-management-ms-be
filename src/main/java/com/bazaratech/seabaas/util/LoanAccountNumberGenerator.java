package com.bazaratech.seabaas.util;

import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;
import java.util.zip.CRC32;
import java.util.zip.Checksum;

public class LoanAccountNumberGenerator {
    public static String generateLoanAccountNumber(Timestamp loanCreationDate, String customerNumber, BigDecimal loanPrincipal, String currency, UUID productId, UUID loanId) {
        return generateChecksum(productId, customerNumber, loanPrincipal,currency,loanCreationDate, loanId);
    }
    public static String generateChecksum(UUID productId, String customerNumber, BigDecimal loanAmount, String currency, Timestamp createdDate, UUID loanId) {
            String concatenatedData = productId.toString() + System.currentTimeMillis() + customerNumber + loanAmount.toString() + currency + formatDate(createdDate) + loanId.toString();
            //check if account does not exists, make loanAccount unique
           //account to be 10 digits long,
            return StringUtils.leftPad(computeCheckSum(concatenatedData).toString(),10, '0');
    }

    public static Long computeCheckSum(String content){
        byte[] bytes = content.getBytes();
        Checksum crc32 = new CRC32();
        crc32.update(bytes, 0, bytes.length);
        return crc32.getValue();
    }

    private static String formatDate(Date date) {
        return System.currentTimeMillis() + date.toInstant().toEpochMilli()+"";
    }
}

