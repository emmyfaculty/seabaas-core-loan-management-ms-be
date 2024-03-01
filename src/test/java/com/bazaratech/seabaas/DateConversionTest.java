package com.bazaratech.seabaas;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

public class DateConversionTest {
    public static void main(String[] args) {
        // Assuming you have a java.util.Date object
        Date date = new Date();

        // Convert Date to LocalDateTime
        LocalDateTime localDateTime = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();

        // Now you have LocalDateTime
        System.out.println("Original Date: " + date);
        System.out.println("Converted LocalDateTime: " + localDateTime);
    }
}
