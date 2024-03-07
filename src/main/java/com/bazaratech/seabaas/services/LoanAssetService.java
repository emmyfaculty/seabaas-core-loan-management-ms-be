package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.bazaratech.seabaas.repository.LoanAssetRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.google.gson.Gson;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LoanAssetService {
    private final LoanAssetRepository loanAssetRepository;
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
@Autowired
    public LoanAssetService(LoanAssetRepository loanAssetRepository, LoanRepository loanRepository, ModelMapper modelMapper) {
        this.loanAssetRepository = loanAssetRepository;
    this.loanRepository = loanRepository;
    this.modelMapper = modelMapper;
    }


    public ResponseBodyWrapperDto<LoanAssetDto> saveLoanAssets(UUID loanId,String loanAssets, List<MultipartFile> files){
        loanRepository.findByLoanId(loanId).orElseThrow(
                () ->  new NotFoundException("Loan with loan id: "+loanId+ " not found"));

        LoanAssetDto assets = new Gson().fromJson(loanAssets,LoanAssetDto.class);
        assets.setLoanId(loanId);
        assets.setDocumentContent(convertFilesToBase64(files));

        LoanAssetModel loanAssetModel = loanAssetRepository.save(modelMapper.map(assets, LoanAssetModel.class));

        return new ResponseBodyWrapperDto<>(createResponseStatus(),convertModelToDto(loanAssetModel));
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> getLoanAssets(UUID loanAsset){
        List<LoanAssetDto> loanAssetDto = loanAssetRepository.findAll()
                .stream()
                .map(this::convertModelToDto)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatus(),
                loanAssetDto);
    }

    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public LoanAssetDto convertModelToDto(LoanAssetModel loanAssetModel) {
        return modelMapper.map(loanAssetModel, LoanAssetDto.class);
    }
    private String convertFilesToBase64(List<MultipartFile> files) {
        // Convert each file's content to base64 and collect into a list
        List<String> base64Contents = files.stream()
                .map(this::convertFileToBase64)
                .collect(Collectors.toList());

        // Join the list of base64 contents into a single string
        return String.join(",", base64Contents);
    }

    @SneakyThrows
    private String convertFileToBase64(MultipartFile file) {
        byte[] fileContentBytes = file.getBytes();
        return Base64.getEncoder().encodeToString(fileContentBytes);
    }
}
