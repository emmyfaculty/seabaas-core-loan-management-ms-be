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
    private String assetId;
    @Basic(optional = false)
    @Column(name = "asset_name")
    private String assetName;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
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

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}
