package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.LoanActorTypeEnum;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.util.UUID;

@Table
@Entity(name = "loan_actors")
@Getter
@Setter
public class LoanActorModel {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "user_id")
    private UUID userId;
    @Column(name = "firstname")
    private String firstname;
    @Column(name = "lastname")
    private String lastname;
    @Column(name = "email")
    private String email;
    @Column(name = "username")
    private String username;
    @Column(name = "phone")
    private String phone;
    @Column(name = "image")
    private String image;
    @Column(name = "is_active")
    private boolean isActive;
    @Column(name = "verified")
    private boolean verified;
    @Enumerated(EnumType.STRING)
    @Column(name = "loan_actor_type")
    private LoanActorTypeEnum loanActorType;
    @Column(name = "request_Id")
    private UUID requestId;
    @Column(name = "loan_Id")
    private UUID loanId;

}
