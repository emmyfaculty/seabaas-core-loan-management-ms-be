package co.peerless.seabaas.model.lms;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;


@Entity
@Table(name = "cf_accountingentry")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccountingEntryModel {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "Id", columnDefinition = "BINARY(16)")
    private UUID id;

//    @Enumerated(EnumType.STRING)
    @Column(name = "AccountEvent", nullable = false)
    private int accountEvent;

    @Column(name = "Name")
    private String name;

    @Column(name = "EntryDate", nullable = false)
    private LocalDateTime entryDate = LocalDateTime.now();

    @Column(name = "ProductId", nullable = false)
    private UUID productId;

    @Column(name = "IsDeleted", nullable = false)
    private boolean isDeleted = false;

    @Column(name = "DeletedAt")
    private OffsetDateTime deletedAt;


//        @ManyToOne(fetch = FetchType.LAZY)
//        @JoinColumn(name = "product_id", insertable = false, updatable = false)
//        private Product cfProduct;


//
//    @OneToMany(mappedBy = "AccountingEntry", cascade = CascadeType.ALL, orphanRemoval = true)
//    private List<AccountingEntryLedgerModel> accountingEntryLedgers;
}

