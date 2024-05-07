package com.bazaratech.seabaas.corporate.utils;

import com.bazaratech.seabaas.util.EnumToStringConverter;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;

public class CorporateModelMapperUtil {

    private static final ModelMapper modelMapper = new ModelMapper();

    static {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);

        // Register custom converters
        modelMapper.addConverter(new EnumToStringConverter());
    }
    public static ModelMapper getModelMapper() {
        return modelMapper;
    }
}

