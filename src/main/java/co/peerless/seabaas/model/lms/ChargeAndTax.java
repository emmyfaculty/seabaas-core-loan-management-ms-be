package co.peerless.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "cf_chargeandtax")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeAndTax {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "Id", columnDefinition = "BINARY(16)")
    private UUID id;

    // Maps to: public string Name { get; set; }
    @Column(name = "Name", nullable = false)
    private String name;

    // Maps to: public string BreachPenalty { get; set; }
    @Column(name = "BreachPenalty", nullable = false)
    private String breachPenalty;

    // Maps to: public decimal InterestRate { get; set; }
    @Column(name = "InterestRate", nullable = false)
    private BigDecimal interestRate;

    // Maps to: public Guid ProductId { get; set; }
    @Column(name = "ProductId", nullable = false)
    private UUID productId;

    // Maps to: public int? GracePeriodValue { get; set; } = null;
    @Column(name = "GracePeriodValue")
    private Integer gracePeriodValue;

    // Maps to: public string GracePeriodTenure { get; set; } = null;
    @Column(name = "GracePeriodTenure")
    private String gracePeriodTenure;

    // Maps to: public string GracePeriodCalculation { get; set; } = null;
    @Column(name = "GracePeriodCalculation")
    private String gracePeriodCalculation;

    // Maps to: public bool IsDeleted { get; set; } = false;
    @Column(name = "IsDeleted", nullable = false)
    private boolean isDeleted;

    // Maps to: public DateTimeOffset? DeletedAt { get; set; }
    @Column(name = "DeletedAt")
    private OffsetDateTime deletedAt;

    // Many-to-one relationship with Product.
    // Maps to: public virtual Product cf_product { get; set; }
    // The join column is the same as productId. Marking insertable/updatable false here
    // prevents conflicts between the relationship and the basic productId field.
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "product_id", insertable = false, updatable = false)
//    private Product cfProduct;
//
//    // One-to-many relationship with ChargesTaxesPenalty.
//    // Maps to: public virtual ICollection<ChargesTaxesPenalty> cf_chargestaxespenalties { get; set; } = [];
//    // Adjust the mappedBy value to match the field in ChargesTaxesPenalty that points back to this entity.
//    @OneToMany(mappedBy = "penalty", cascade = CascadeType.ALL, orphanRemoval = true)
//    private List<ChargesTaxesPenalty> cfChargesTaxesPenalties = new ArrayList<>();
}

