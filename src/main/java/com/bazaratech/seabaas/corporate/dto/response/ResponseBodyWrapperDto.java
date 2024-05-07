package com.bazaratech.seabaas.corporate.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseBodyWrapperDto<T> {
    private ResponseStatusDto status;
    private T data;

    public ResponseBodyWrapperDto(ResponseStatusDto status, T data) {
        this.status = status;
        this.data = data;
    }
}
