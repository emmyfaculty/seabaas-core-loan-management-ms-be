package com.bazaratech.seabaas.corporate.dto.request;



import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoanLiquidationDto {
    private String id;
    private String created_at;
    private String updated_at;
    private String name;
    private String description;
    private String display_name;
    private String submodule;
    private String sub_module_process;
    
}
