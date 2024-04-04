package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class LoanRoutingDto{
    String username;
    String emailAddress;
    String branchCode;
    String routingComment;
    UUID userId;
}
