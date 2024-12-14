package com.bazaratech.seabaas.util;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class DateTimeUtil {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");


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
        return utcDateTime.format(DATE_TIME_FORMATTER);
    }

    public static String getUTCDateTimeStamp(Timestamp timestamp) {

        return timestamp.toLocalDateTime().format(DATE_TIME_FORMATTER);
    }

    public static String getUTCDateTimeStampAt2AM(){
        ZonedDateTime zonedDateTime = ZonedDateTime.now(ZoneOffset.UTC)
                .withHour(2)
                .withMinute(0)
                .withSecond(0)
                .withNano(0);
        return zonedDateTime.format(DATE_TIME_FORMATTER);
    }
}
