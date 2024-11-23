package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.xml.bind.annotation.XmlRootElement;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

/**
 * Entity representing the mortgage details.
 */
@Entity
@Table(name = "lm_morgage_details")
@XmlRootElement
@Getter
@Setter
public class MortgageDetails {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_mortgage_type")
    private String mortgageType;

    @Column(name = "lm_address")
    private String address;

    @Column(name = "lm_state")
    private String state;

    @Column(name = "lm_lga")
    private String lga;

    @Column(name = "lm_co_expiry_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp coExpiryDate;
    @Column(name = "lm_property_owner_name")
    private String propertyOwnerName;

    @Column(name = "lm_property_type")
    private String propertyType;

    @Column(name = "lm_insurance_company")
    private String insuranceCompany;

    @Column(name = "lm_broker_name")
    private String brokerName;

    @Column(name = "lm_insurance_amount")
    private BigDecimal insuredAmount;

    @Column(name = "lm_insurance_class")
    private String insuranceClass;

    @Column(name = "lm_effective_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp effectiveDate;

    @Column(name = "lm_insurance_premium_amount")
    private BigDecimal insurancePremiumAmount;

    @Column(name = "lm_insurance_expiry_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp insuranceExpiryDate;

    @Column(name = "lm_valuer_date")
    private String valuerName;

    @Column(name = "lm_valuation_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp valuationDate;

    @Column(name = "lm_expiry_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp expiryDate;

    @Column(name = "lm_open_market_value")
    private BigDecimal openMarketValue;

    @Column(name = "lm_forced_market_value")
    private BigDecimal forcedMarketValue;

    @Column(name = "lm_investment_value")
    private BigDecimal investmentValue;

    @Column(name = "lm_physical_inspection_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp physicalInspectionDate;

    @Column(name = "lm_inspection_remark")
    private String inspectionRemark;

    @Column(name = "lm_file_url")
    private String fileUrl;

    @Column(name = "lm_document_expiry_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp documentExpiryDate;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_file_name")
    private String filename;
}

