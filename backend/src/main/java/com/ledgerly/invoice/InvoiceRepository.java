package com.ledgerly.invoice;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Callers always include the user id in the query (directly or via a Specification). */
public interface InvoiceRepository extends JpaRepository<Invoice, Long>, JpaSpecificationExecutor<Invoice> {

    @EntityGraph(attributePaths = "client")
    Optional<Invoice> findByIdAndUserId(Long id, Long userId);

    @Override
    @EntityGraph(attributePaths = "client")
    Page<Invoice> findAll(Specification<Invoice> spec, Pageable pageable);

    boolean existsByUserIdAndNumber(Long userId, String number);

    @EntityGraph(attributePaths = "client")
    Optional<Invoice> findByUserIdAndNumberIgnoreCase(Long userId, String number);

    long countByUserId(Long userId);

    boolean existsByClientId(Long clientId);

    @Query("select i from Invoice i where i.userId = :userId and i.status = com.ledgerly.invoice.InvoiceStatus.PAID"
            + " and i.paidAt >= :from and i.paidAt < :to")
    List<Invoice> findPaidBetween(@Param("userId") Long userId, @Param("from") Instant from, @Param("to") Instant to);

    List<Invoice> findByUserIdAndStatusIn(Long userId, Collection<InvoiceStatus> statuses);
}
