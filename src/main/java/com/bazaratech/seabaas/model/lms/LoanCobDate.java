package com.bazaratech.seabaas.model.lms;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;

/**
 *
 * @author Uchechukwu
 */
@Entity
@Table(name = "lm_cob_date")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanCobDate {

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_cob_date")
    private LocalDate cobDate;

    @Column(name = "lm_created_at")
    private Timestamp created_at;

    @Column(name = "lm_updated_at")
    private Timestamp updated_at;


}
