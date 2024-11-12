package com.bazaratech.seabaas.util;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class DateTimeUtil {

    public static Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    public static String getUTCDateTimeStamp() {
        return getUTCDateTimeStamp(0);
    }

    public static String getUTCDateTimeStamp(int hourOffset) {
        ZonedDateTime utcDateTime = ZonedDateTime.now().withZoneSameInstant(java.time.ZoneOffset.UTC);
        utcDateTime = utcDateTime.plusHours(hourOffset);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        return utcDateTime.format(formatter);
    }
}
