package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResponseBodyWrapperDto<T> {
    private ResponseStatusDto status;
    private T data;

    public ResponseBodyWrapperDto(ResponseStatusDto status, T data) {
        this.status = status;
        this.data = data;
    }
}
