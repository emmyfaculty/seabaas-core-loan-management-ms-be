package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "lm_loan_asset")
@Getter
@Setter
public class LoanAssetModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Lob
    @Column(name = "lm_asset_id")
    private UUID assetId;

    @Basic(optional = false)
    @Column(name = "lm_asset_name")
    private String assetName;

    @Basic(optional = false)
    @Column(name = "lm_asset_value")
    private BigDecimal assetValue;

    @Column(name = "lm_address")
    private String address;

    @Column(name = "lm_file_name")
    private String fileName;

    @Basic(optional = false)
    @Column(name = "lm_file_url")
    private String fileUrl;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_document_content")
    private String documentContent;

    @Column(name = "lm_collateral_Id")
    private UUID collateralId;

    @Column(name = "lm_collateral_type")
    private String collateralType;
    @Column(name = "lm_link_expiry_time")
    private long linkExpiryTime;
    @Column(name = "lm_investment_booking_id")
    private UUID cashInvestmentBookingId;
}

