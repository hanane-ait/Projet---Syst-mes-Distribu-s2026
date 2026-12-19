package org.example.ebankservice.repository;

import org.example.ebankservice.entities.BankTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BankTransactionRepository
        extends JpaRepository<BankTransaction, String> {

    List<BankTransaction> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<BankTransaction> findByAccountIdOrderByCreatedAtDesc(String accountId);
}