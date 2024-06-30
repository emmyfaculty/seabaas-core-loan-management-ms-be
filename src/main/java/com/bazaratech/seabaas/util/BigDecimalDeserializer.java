package com.bazaratech.seabaas.util;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.IOException;
import java.math.BigDecimal;

public class BigDecimalDeserializer extends JsonDeserializer<BigDecimal> {

    @Override
    public BigDecimal deserialize(JsonParser jsonParser, DeserializationContext deserializationContext) throws IOException {
        String valueWithCommas = jsonParser.getValueAsString();
        String valueWithoutCommas = valueWithCommas.replaceAll(",", "");
        return new BigDecimal(valueWithoutCommas);
    }
}