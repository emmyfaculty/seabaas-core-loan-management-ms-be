package com.bazaratech.seabaas.util;

import org.modelmapper.AbstractConverter;

public class EnumToStringConverter extends AbstractConverter<Enum<?>, String> {

    @Override
    protected String convert(Enum<?> source) {
        return (source != null) ? source.toString() : null;
    }
}
