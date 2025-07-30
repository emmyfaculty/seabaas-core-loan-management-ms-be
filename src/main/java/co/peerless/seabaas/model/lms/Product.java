package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "cf_Product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Product {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "Id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic
    @Column(name = "Name")
    private String name;
    @Basic
    @Column(name = "Description")
    private String description;
    @Basic
    @Column(name = "Code")
    private String code;
    @Basic
    @Column(name = "Currency")
    private String currency;
    @Basic
    @Column(name = "CurrencyId")
    private UUID currencyId;
    @Basic
    @Column(name = "MaxLoanTenure")
    private double maxLoanTenure;
    @Basic
    @Column(name = "MinLoanTenure")
    private double minLoanTenure;
    @Basic
    @Column(name = "MaxLoanTenurePeriod")
    private LoanTenorPeriod maxLoanTenurePeriod;
    @Basic
    @Column(name = "MinLoanTenurePeriod")
    private LoanTenorPeriod minLoanTenurePeriod;
    @Basic
    @Column(name = "MinLoanPrincipal")
    private BigDecimal minLoanPrincipal;
    @Basic
    @Column(name = "MaxLoanPrincipal")
    private BigDecimal maxLoanPrincipal;
    @Basic
    @Column(name = "IsInterestRequired")
    private boolean isInterestRequired;
    @Basic
    @Column(name = "HasPenalty")
    private boolean hasPenalty;
    @Basic
    @Column(name = "MinInterestRate")
    private BigDecimal minInterestRate;
    @Basic
    @Column(name = "MaxInterestRate")
    private BigDecimal maxInterestRate;
    @Basic
    @Column(name = "CustomerCategory")
    private String customerCategory;
    @Basic
    @Column(name = "AllowMultipleReq")
    private boolean allowMultipleReq;
    @Basic
    @Column(name = "IsActive")
    private boolean isActive;
    @Basic
    @Column(name = "ProductCategoryId")
    private UUID productCategoryId;
    @Basic
    @Column(name = "PortfolioLimit")
    private String portfolioLimit;
}
