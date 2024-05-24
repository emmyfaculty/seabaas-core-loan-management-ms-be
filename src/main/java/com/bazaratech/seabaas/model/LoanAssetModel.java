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
@Table(name = "loan_asset")
@Getter
@Setter
public class LoanAssetModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Lob
    @Column(name = "asset_id")
    private UUID assetId;
    @Basic(optional = false)
    @Column(name = "asset_name")
    private String assetName;
    @Basic(optional = false)
    @Column(name = "asset_value")
    private BigDecimal assetValue;
    @Column(name = "address")
    private String address;
    @Column(name = "file_name")
    private String fileName;
    @Basic(optional = false)
    @Column(name = "file_url")
    private String fileUrl;
    @Column(name = "request_id")
    private UUID requestId;
    @Column(name = "loan_id")
    private UUID loanId;
    @Column(name = "document_content")
    private String documentContent;
    @Column(name = "collateral_Id")
    private UUID collateralId;
    @Column(name = "collateral_type")
    private String collateralType;

}
