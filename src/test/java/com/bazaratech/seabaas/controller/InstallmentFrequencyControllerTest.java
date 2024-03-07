package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.controller.InstallmentFrequencyController;
import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.InstallmentFrequencyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InstallmentFrequencyController.class)
public class InstallmentFrequencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private InstallmentFrequencyService installmentFrequencyService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    public void testGetAllInstallmentFrequencies() throws Exception {
        // Mock the service response
        List<InstallmentFrequencyDto> frequencyList = Arrays.asList(
                new InstallmentFrequencyDto(UUID.randomUUID(), "weekly"),
                new InstallmentFrequencyDto(UUID.randomUUID(), "monthly"),
                new InstallmentFrequencyDto(UUID.randomUUID(), "quarterly"),
                new InstallmentFrequencyDto(UUID.randomUUID(), "yearly"),
                new InstallmentFrequencyDto(UUID.randomUUID(), "bi-annually"),
                new InstallmentFrequencyDto(UUID.randomUUID(), "annually")
        );

        ResponseBodyWrapperDto<List<InstallmentFrequencyDto>> response = new ResponseBodyWrapperDto<>(
                new ResponseStatusDto("0", "Success"), frequencyList
        );

        Mockito.when(installmentFrequencyService.getAllFrequencies()).thenReturn(response);

        // Expected response
        ResponseBodyWrapperDto<List<InstallmentFrequencyDto>> expectedResponse = new ResponseBodyWrapperDto<>(
                new ResponseStatusDto("0", "Success"), frequencyList
        );

        // Perform the HTTP GET request and verify the response
        mockMvc.perform(get("/api/v1/loans/installment-frequency/all")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().json(objectMapper.writeValueAsString(expectedResponse)));
    }
}
