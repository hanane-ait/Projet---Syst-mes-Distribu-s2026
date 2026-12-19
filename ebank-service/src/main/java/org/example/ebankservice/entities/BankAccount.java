package org.example.ebankservice.entities;

import jakarta.persistence.*;
import lombok.*;
import org.example.ebankservice.model.Customer;

import java.math.BigDecimal;
import java.util.Date;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankAccount {

    @Id
    private String id;

    private Date createdAt;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    private String type;

    private long customerId;

    @Version
    private Long version;

    @Transient
    private Customer customer;
}