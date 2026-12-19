
package org.example.ebankservice.controllers;

import jakarta.validation.Valid;

import org.example.ebankservice.dto.DepositRequest;
import org.example.ebankservice.dto.DepositResponse;
import org.example.ebankservice.service.DepositService;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/deposits")
public class DepositController {

    private final DepositService depositService;

    public DepositController(DepositService depositService) {
        this.depositService = depositService;
    }

    /**
     * Préparer un dépôt.
     * Le client doit être authentifié avec le rôle CLIENT.
     */
    @PostMapping("/prepare")
    @PreAuthorize("hasRole('CLIENT')")
    public DepositResponse prepareDeposit(
            @Valid @RequestBody DepositRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        Long customerId = getCustomerIdFromToken(jwt);

        return depositService.prepareDeposit(request, customerId);
    }

    /**
     * Confirmer explicitement un dépôt précédemment préparé.
     */
    @PostMapping("/{transactionId}/confirm")
    @PreAuthorize("hasRole('CLIENT')")
    public DepositResponse confirmDeposit(
            @PathVariable String transactionId,
            @AuthenticationPrincipal Jwt jwt) {

        Long customerId = getCustomerIdFromToken(jwt);

        return depositService.confirmDeposit(transactionId, customerId);
    }

    /**
     * Récupérer l'identifiant du client depuis le JWT Keycloak.
     */
    private Long getCustomerIdFromToken(Jwt jwt) {

        Object customerIdClaim = jwt.getClaim("customer_id");

        if (customerIdClaim == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Le JWT ne contient pas le claim customer_id"
            );
        }

        try {
            return Long.valueOf(customerIdClaim.toString());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Le claim customer_id doit être un identifiant numérique"
            );
        }
    }
}
