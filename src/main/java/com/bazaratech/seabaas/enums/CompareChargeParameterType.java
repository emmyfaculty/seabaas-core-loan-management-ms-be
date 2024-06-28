package com.bazaratech.seabaas.enums;

import static com.bazaratech.seabaas.constants.Constants.LARGEST_OF_COMPARE_PARAMETER;
import static com.bazaratech.seabaas.constants.Constants.SMALLEST_OF_COMPARE_PARAMETER;

public enum CompareChargeParameterType {

    SMALLEST_OF(SMALLEST_OF_COMPARE_PARAMETER),
    LARGEST_OF(LARGEST_OF_COMPARE_PARAMETER);

    private final String parameterType;
    CompareChargeParameterType(String parameterType) {
        this.parameterType = parameterType;
    }
}
