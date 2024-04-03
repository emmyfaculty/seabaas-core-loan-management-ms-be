package com.bazaratech.seabaas.util;

import java.sql.Timestamp;
import java.time.LocalDateTime;

public class DateTimeUtil {

    public static Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
}
