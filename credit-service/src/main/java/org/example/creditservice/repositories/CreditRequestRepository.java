package org.example.creditservice.repositories;
import org.example.creditservice.entities.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
public interface CreditRequestRepository extends JpaRepository<CreditRequest,Long> {
 Optional<CreditRequest> findByReference(String reference);
 List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(String customerId);
 List<CreditRequest> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanEqual(Instant from, Instant to);
}
