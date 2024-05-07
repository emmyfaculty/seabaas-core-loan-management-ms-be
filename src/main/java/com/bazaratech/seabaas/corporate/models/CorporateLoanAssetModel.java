package com.bazaratech.seabaas.corporate.models;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "corporate_loans_asset")
@Getter
@Setter
public class CorporateLoanAssetModel implements Serializable {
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
    @Column(name = "loan_id")
    private UUID loanId;
    @Column(name = "document_content")
    private String documentContent;
    @Column(name = "collateral_Id")
    private UUID collateralId;
    @Column(name = "collateral_type")
    private String collateralType;

}
