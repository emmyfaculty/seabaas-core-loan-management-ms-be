package com.bazaratech.seabaas.client.account.retriever;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Feign;
import feign.FeignException;
import feign.codec.DecodeException;
import feign.codec.Decoder;
import feign.Response;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.lang.reflect.Type;
import java.math.BigDecimal;

/**
 * The creation of this custom feign decoder is to address the update to CAMS service that was executed without due notification
 * to the loan management squad
 * This uninformed update invalidated all loan/overdraft computations that relied on the cleared account balance returned from CAMS
 * The CAMS team updated to return this balance as a negative value for asset accounts where-as all our computation relied on CAMS
 * to return a positive balance
 *
 * By converting the balance back to negative in this filter for asset balances, we hope to avoid modifying computation logic
 * with the code base...
 */

public class AccountRetrieverDecoder implements Decoder {

    private final ObjectMapper objectMapper;

    public AccountRetrieverDecoder() {
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Object decode(Response response, Type type) throws IOException, FeignException {


        AccountRetrieverResponseDto accountRetrieverResponseDto = objectMapper.readValue(response.body().asInputStream(), AccountRetrieverResponseDto.class);

        if(accountRetrieverResponseDto.getValue() != null && "ASSETS".equalsIgnoreCase(accountRetrieverResponseDto.getValue().getAccountType())) {
            AccountRetrieverResponseDto.AccountValue account = accountRetrieverResponseDto.getValue();

            account.setClearedBalance(account.getClearedBalance()
                    .multiply(BigDecimal.ZERO
                    .subtract(BigDecimal.ONE)));

            account.setAvailableBalance(account.getAvailableBalance()
                    .multiply(BigDecimal.ZERO
                    .subtract(BigDecimal.ONE)));

        }

        // Create a new response with the modified body
        Response modifiedResponse = Response.builder()
                .request(response.request())
                .status(response.status())
                .headers(response.headers())
                .body(objectMapper.writeValueAsString(accountRetrieverResponseDto).getBytes())
                .build();

        // Decode the modified response using the original decoder
        //return objectMapper.readValue(modifiedResponse.body().asInputStream(), objectMapper.constructType(type));

        return new ResponseEntity<>(
                objectMapper.readValue(modifiedResponse.body().asInputStream(), AccountRetrieverResponseDto.class),
                HttpStatus.valueOf(response.status())
        );
    }
}
