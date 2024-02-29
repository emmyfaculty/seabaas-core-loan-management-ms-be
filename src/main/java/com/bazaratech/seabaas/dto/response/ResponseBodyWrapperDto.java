package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseBodyWrapperDto<T> {
    private ResponseStatusDto status;
    private T data;

}
