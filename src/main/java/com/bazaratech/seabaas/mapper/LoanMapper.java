package com.bazaratech.seabaas.mapper;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.LoanModel;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface LoanMapper {
    LoanMapper INSTANCE = Mappers.getMapper(LoanMapper.class);
    @BeanMapping(ignoreByDefault = true)
    LoanModel loanDtoToLoan(LoanDto loanDto);

    @BeanMapping(ignoreByDefault = true)
    LoanDto loanToLoanDto(LoanModel loan);

    @BeanMapping(ignoreByDefault = true)
    void updateLoanFromDto(LoanDto updatedLoanDto, @MappingTarget LoanModel existingLoan);
    @BeanMapping(ignoreByDefault = true)
    List<LoanDto> loanListToLoanDtoList(List<LoanModel> loans);
}
