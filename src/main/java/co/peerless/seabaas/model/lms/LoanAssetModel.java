package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "lm_loan_asset")
@Getter
@Setter
@NoArgsConstructor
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
    @Column(name = "lm_asset_value")
    private BigDecimal assetValue;

    @Basic(optional = false)
    @Column(name = "lm_file_url")
    private String fileUrl;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_document_name")
    private String documentName;

    @Column(name = "lm_document_id")
    private UUID documentId;

    @Column(name = "lm_description")
    private String description;
    @Column(name = "lm_investment_booking_id")
    private UUID cashInvestmentBookingId;
    @Column(name = "lm_is_cash_collateral")
    private Boolean isCashCollateral;

    @Column(name = "lm_document_reference_id")
    private UUID documentReferenceId;
    @Column(name = "lm_contract_id")
    private String contractId;

    @Column(name = "lm_collateral_metadata")
    private String collateralMetadata;

    @Column(name = "lm_is_request")
    private Boolean isRequest;

    @Column(name = "lm_modification_request_data")
    private String modificationRequestData;

    @Column(name = "lm_collateral_expiry_date")
    private Timestamp collateralExpiryDate;
}

