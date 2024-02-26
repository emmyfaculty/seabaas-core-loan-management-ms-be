package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "loanasset")
@Getter
@Setter
public class LoanAssetModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Basic(optional = false)
    @Lob
    @Column(name = "AssetId")
    private String assetId;
    @Basic(optional = false)
    @Column(name = "AssetName")
    private String assetName;
    @Basic(optional = false)
    @Column(name = "AssetValue")
    private BigDecimal assetValue;
    @Column(name = "Address")
    private String address;
    @Column(name = "FileName")
    private String fileName;
    @Basic(optional = false)
    @Column(name = "FileUrl")
    private String fileUrl;
    @JoinColumn(name = "LoanId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}
