package com.ledgerly.client;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Every query is scoped by userId so one user can never reach another user's clients. */
public interface ClientRepository extends JpaRepository<Client, Long> {

    Page<Client> findAllByUserId(Long userId, Pageable pageable);

    Optional<Client> findByIdAndUserId(Long id, Long userId);

    Optional<Client> findFirstByUserIdAndNameIgnoreCase(Long userId, String name);
}
