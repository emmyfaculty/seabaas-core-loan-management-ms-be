UPDATE lm_loan AS lm
    SET lm_custom_tenor = 10 WHERE  lm.lm_custom_tenor = 'WEEKS';


UPDATE lm_loan_management_request AS lm2
    SET lm_custom_tenor = 10 WHERE  lm2.lm_custom_tenor = 'WEEKS';