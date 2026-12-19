
package org.example.ebankservice.service;

import java.time.Instant;

import org.example.ebankservice.dto.DepositRequest;
import org.example.ebankservice.dto.DepositResponse;
import org.example.ebankservice.entities.BankAccount;
import org.example.ebankservice.entities.BankTransaction;
import org.example.ebankservice.repository.BankAccountRepository;
import org.example.ebankservice.repository.BankTransactionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepositService {

    private final BankAccountRepository bankAccountRepository;
    private final BankTransactionRepository bankTransactionRepository;

    public DepositService(
            BankAccountRepository bankAccountRepository,
            BankTransactionRepository bankTransactionRepository) {

        this.bankAccountRepository = bankAccountRepository;
        this.bankTransactionRepository = bankTransactionRepository;
    }

    @Transactional
    public DepositResponse prepareDeposit(
            DepositRequest request,
            Long customerId) {

        BankAccount account = bankAccountRepository
                .findById(request.accountId())
                .orElseThrow(() ->
                        new RuntimeException("Compte bancaire introuvable"));

        if (account.getCustomerId() != customerId) {
            throw new RuntimeException(
                    "Ce compte ne vous appartient pas");
        }

        BankTransaction transaction = BankTransaction.builder()
                .accountId(account.getId())
                .customerId(customerId)
                .amount(request.amount())
                .type("DEPOSIT")
                .status("PENDING")
                .createdAt(Instant.now())
                .build();

        BankTransaction savedTransaction =
                bankTransactionRepository.save(transaction);

        return new DepositResponse(
                savedTransaction.getId(),
                savedTransaction.getAccountId(),
                savedTransaction.getAmount(),
                savedTransaction.getStatus(),
                savedTransaction.getCreatedAt(),
                savedTransaction.getConfirmedAt()
        );
    }

    @Transactional
    public DepositResponse confirmDeposit(
            String transactionId,
            Long customerId) {

        BankTransaction transaction = bankTransactionRepository
                .findById(transactionId)
                .orElseThrow(() ->
                        new RuntimeException("Transaction introuvable"));

        if (!transaction.getCustomerId().equals(customerId)) {
            throw new RuntimeException(
                    "Vous n'êtes pas autorisé à confirmer cette transaction");
        }

        // Éviter de créditer deux fois le même dépôt.
        if ("CONFIRMED".equals(transaction.getStatus())) {
            return new DepositResponse(
                    transaction.getId(),
                    transaction.getAccountId(),
                    transaction.getAmount(),
                    transaction.getStatus(),
                    transaction.getCreatedAt(),
                    transaction.getConfirmedAt()
            );
        }

        if (!"PENDING".equals(transaction.getStatus())) {
            throw new RuntimeException(
                    "Cette transaction ne peut pas être confirmée");
        }

        BankAccount account = bankAccountRepository
                .findByIdForUpdate(transaction.getAccountId())
                .orElseThrow(() ->
                        new RuntimeException("Compte bancaire introuvable"));

        if (account.getCustomerId() != customerId) {
            throw new RuntimeException(
                    "Ce compte ne vous appartient pas");
        }

        account.setBalance(
                account.getBalance().add(transaction.getAmount())
        );

        bankAccountRepository.save(account);

        transaction.setStatus("CONFIRMED");
        transaction.setConfirmedAt(Instant.now());

        BankTransaction savedTransaction =
                bankTransactionRepository.save(transaction);

        return new DepositResponse(
                savedTransaction.getId(),
                savedTransaction.getAccountId(),
                savedTransaction.getAmount(),
                savedTransaction.getStatus(),
                savedTransaction.getCreatedAt(),
                savedTransaction.getConfirmedAt()
        );
    }
}
