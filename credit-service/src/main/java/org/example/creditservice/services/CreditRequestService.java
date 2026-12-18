
package org.example.creditservice.services;

import org.example.creditservice.dto.*;
import org.example.creditservice.entities.*;
import org.example.creditservice.events.CreditEvent;
import org.example.creditservice.repositories.CreditRequestRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.*;

@Service
public class CreditRequestService {

 private final CreditRequestRepository repository;
 private final ApplicationEventPublisher events;

 public CreditRequestService(
         CreditRequestRepository repository,
         ApplicationEventPublisher events) {
  this.repository = repository;
  this.events = events;
 }

 @Transactional
 public CreditRequestResponse create(
         CreateCreditRequest input,
         String customerId,
         RequestSource source) {

  CreditRequest saved = repository.save(
          new CreditRequest(
                  "CR-" + UUID.randomUUID().toString()
                          .substring(0, 12).toUpperCase(),
                  customerId,
                  input.amount(),
                  input.durationMonths(),
                  source
          )
  );

  publish(saved, "credit.request.created");

  return CreditRequestResponse.from(saved);
 }

 @Transactional(readOnly = true)
 public List<CreditRequestResponse> mine(String customerId) {
  return repository.findByCustomerIdOrderByCreatedAtDesc(customerId)
          .stream()
          .map(CreditRequestResponse::from)
          .toList();
 }

 @Transactional(readOnly = true)
 public List<CreditRequestResponse> all() {
  return repository.findAll()
          .stream()
          .map(CreditRequestResponse::from)
          .toList();
 }

 // Récupérer une demande uniquement si elle appartient au client connecté
 @Transactional(readOnly = true)
 public CreditRequestResponse getForCustomer(
         String reference,
         String customerId) {

  CreditRequest r = find(reference);

  if (!r.getCustomerId().equals(customerId)) {
   throw new AccessDeniedException(
           "Accès interdit à cette demande."
   );
  }

  return CreditRequestResponse.from(r);
 }

 @Transactional(readOnly = true)
 public CreditRequestResponse get(String reference) {
  return CreditRequestResponse.from(find(reference));
 }

 @Transactional
 public CreditRequestResponse decide(
         String reference,
         DecisionRequest input) {

  CreditRequest r = find(reference);

  r.decide(input.decision(), input.reason());

  repository.save(r);

  publish(r, "credit.request.decided");

  return CreditRequestResponse.from(r);
 }

 private CreditRequest find(String ref) {
  return repository.findByReference(ref)
          .orElseThrow(() ->
                  new NoSuchElementException(
                          "Demande introuvable : " + ref
                  )
          );
 }

 private void publish(CreditRequest r, String type) {
  CreditEvent e = new CreditEvent(
          UUID.randomUUID().toString(),
          type,
          r.getReference(),
          r.getCustomerId(),
          r.getAmount(),
          r.getDurationMonths(),
          r.getStatus().name(),
          r.getSource().name(),
          r.getDecisionReason(),
          Instant.now()
  );

  events.publishEvent(e);
 }
}
