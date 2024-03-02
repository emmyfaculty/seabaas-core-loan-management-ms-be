package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Getter
@Setter
public class LookupInfoDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String name;
    private String type;

}
