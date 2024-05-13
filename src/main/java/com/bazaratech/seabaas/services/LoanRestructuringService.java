package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.repository.TempLoanModelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class LoanRestructuringService {
    private final TempLoanModelRepository loanRepository;


}
