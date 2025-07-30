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

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "cf_accountingentryledger")
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountingEntryLedgerModel {


    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "Id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "LedgerId", nullable = false)
    private UUID ledgerId;

//    @Enumerated(EnumType.STRING)

    @Column(name = "TransactionType", nullable = false)
    private String  transactionType;

    @Column(name = "Ledger", nullable = false)
    private String ledger;

    @Column(name = "Name", nullable = false)
    private String name;

    @Column(name = "Type", nullable = false)
    private String type;

    @Column(name = "AccountNumber", nullable = false)
    private String accountNumber;

    @Column(name = "AccountUUID", nullable = false)
    private String accountUUID;

    @Column(name = "ParentLedgerId", nullable = false)
    private String parentLedgerId;

    @Column(name = "AccountingEntryId", nullable = false)
    private UUID accountingEntryId;

    @Column(name = "IsDeleted", nullable = false)
    private boolean isDeleted;

    @Column(name = "DeletedAt", nullable = false)
    private OffsetDateTime deletedAt;

//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "accounting_entry_id", insertable = false, updatable = false)
//    private AccountingEntry accountingEntry;

//    @ManyToOne
//    @JoinColumn(name = "accounting_entry_id", referencedColumnName = "id")
//    private AccountingEntryModel accountingEntry;

//    @ManyToOne
//    @JoinColumn(name = "accountingEntry", referencedColumnName = "Id")
//    private AccountingEntryModel accountingEntry;
}
