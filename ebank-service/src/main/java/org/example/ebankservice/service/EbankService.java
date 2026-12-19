
package org.example.ebankservice.service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.example.ebankservice.entities.BankAccount;
import org.example.ebankservice.feign.CustomerRestClient;
import org.example.ebankservice.model.Customer;
import org.example.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class EbankService {

    private final BankAccountRepository accountRepository;
    private final CustomerRestClient customerRestClient;

    public EbankService(
            BankAccountRepository accountRepository,
            CustomerRestClient customerRestClient) {
        this.accountRepository = accountRepository;
        this.customerRestClient = customerRestClient;
    }

    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "Get all Bank accounts")
    public List<BankAccount> getAllBankAccounts() {
        return accountRepository.findAll();
    }

    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "Get a Bank account by id")
    public BankAccount getBankAccountById(
            @McpToolParam(description = "The bank account id") String id) {

        BankAccount bankAccount = accountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));

        bankAccount.setCustomer(
                customerRestClient.getCustomerById(bankAccount.getCustomerId())
        );

        return bankAccount;
    }

    /**
     * Méthode interne utilisée pour initialiser les comptes
     * au démarrage de l'application.
     *
     * Elle n'est pas protégée par @PreAuthorize,
     * car le CommandLineRunner ne possède pas d'utilisateur connecté.
     */
    public BankAccount saveInternal(BankAccount bankAccount) {

        Customer customer =
                customerRestClient.getCustomerById(bankAccount.getCustomerId());

        bankAccount.setId(UUID.randomUUID().toString());
        bankAccount.setCreatedAt(new Date());

        return accountRepository.save(bankAccount);
    }

    /**
     * Outil MCP sécurisé : réservé au conseiller.
     */
    @PreAuthorize("hasRole('CONSEILLER')")
    @McpTool(description = "Save a new bank account")
    public BankAccount save(
            @McpToolParam(description = "The bank account to save")
            BankAccount bankAccount) {

        return saveInternal(bankAccount);
    }
}
