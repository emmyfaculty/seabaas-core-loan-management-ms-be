package com.bazaratech.seabaas.enums;

public enum LoanTypesEnum {
    CORPORATE("Corporate"),
    OVERDRAFT("Overdraft"),
    INDIVIDUAL("Individual");

    private final String name;

    LoanTypesEnum(String name) {
        this.name = name;
    }
}
