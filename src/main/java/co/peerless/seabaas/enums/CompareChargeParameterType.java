package co.peerless.seabaas.enums;

import static co.peerless.seabaas.util.Constants.LARGEST_OF_COMPARE_PARAMETER;
import static co.peerless.seabaas.util.Constants.SMALLEST_OF_COMPARE_PARAMETER;

public enum CompareChargeParameterType {

    SMALLEST_OF(SMALLEST_OF_COMPARE_PARAMETER),
    LARGEST_OF(LARGEST_OF_COMPARE_PARAMETER);

    private final String parameterType;
    CompareChargeParameterType(String parameterType) {
        this.parameterType = parameterType;
    }
}
