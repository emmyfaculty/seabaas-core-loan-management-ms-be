package com.bazaratech.seabaas.exceptions;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Calendar;
import java.util.Date;

@Getter
public class ErrorResponse {
    // customizing timestamp serialization format
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
    private Date timestamp;
    private final int statusCode;
    private final String statusDesc;
    private final String message;

    public ErrorResponse(HttpStatus httpStatus,String message) {
        this.statusCode = httpStatus.value();
        this.statusDesc = httpStatus.name();
        this.message = message;
        this.timestamp = Calendar.getInstance().getTime();
    }

    public void setTimestamp(Date timestamp) {
        this.timestamp = timestamp;
    }

}

