package org.example.creditservice.controllers;
import jakarta.validation.Valid;
import org.example.creditservice.dto.*;
import org.example.creditservice.entities.RequestSource;
import org.example.creditservice.services.CreditRequestService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.*;
@RestController @RequestMapping("/credit-requests")
public class CreditRequestController {
 private final CreditRequestService service;
 public CreditRequestController(CreditRequestService service){this.service=service;}
 @PostMapping public ResponseEntity<CreditRequestResponse> create(@Valid @RequestBody CreateCreditRequest body,Authentication auth,@RequestParam(defaultValue="ANGULAR") RequestSource source){return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body,auth.getName(),source));}
 @GetMapping("/me") public List<CreditRequestResponse> mine(Authentication auth){return service.mine(auth.getName());}
 @GetMapping public List<CreditRequestResponse> all(){return service.all();}
 @GetMapping("/{reference}") public CreditRequestResponse get(@PathVariable String reference,Authentication auth){return service.getForCustomer(reference,auth.getName());}
 @GetMapping("/advisor/{reference}") public CreditRequestResponse getAdvisor(@PathVariable String reference){return service.get(reference);}
 @PutMapping("/{reference}/decision") public CreditRequestResponse decide(@PathVariable String reference,@Valid @RequestBody DecisionRequest body){return service.decide(reference,body);}
 @GetMapping("/dashboard") public Map<String,Object> dashboard(@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to){
  Instant start=from==null?Instant.EPOCH:from.atStartOfDay(ZoneOffset.UTC).toInstant(); Instant end=to==null?Instant.now():to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusNanos(1);
  var rows=service.all().stream().filter(r->!r.createdAt().isBefore(start)&&!r.createdAt().isAfter(end)).toList();
  long pending=rows.stream().filter(r->r.status().name().equals("PENDING")).count(), accepted=rows.stream().filter(r->r.status().name().equals("ACCEPTED")).count(), rejected=rows.stream().filter(r->r.status().name().equals("REJECTED")).count();
  double avg=rows.stream().filter(r->r.decidedAt()!=null).mapToLong(r->Duration.between(r.createdAt(),r.decidedAt()).toMillis()).average().orElse(0)/60000.0;
  return Map.of("pending",pending,"accepted",accepted,"rejected",rejected,"averageDecisionDelayMinutes",avg,"periodFrom",start.toString(),"periodTo",end.toString());
 }
}
