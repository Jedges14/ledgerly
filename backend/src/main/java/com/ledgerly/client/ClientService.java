package com.ledgerly.client;

import com.ledgerly.client.dto.ClientRequest;
import com.ledgerly.client.dto.ClientResponse;
import com.ledgerly.common.ConflictException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.common.PageResponse;
import com.ledgerly.invoice.InvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    static final int MAX_PAGE_SIZE = 100;

    private final ClientRepository clients;
    private final InvoiceRepository invoices;
    private final Clock clock;

    public ClientService(ClientRepository clients, InvoiceRepository invoices, Clock clock) {
        this.clients = clients;
        this.invoices = invoices;
        this.clock = clock;
    }

    @Transactional
    public ClientResponse create(Long userId, ClientRequest request) {
        Client client = new Client(userId, request.name().trim(), blankToNull(request.email()),
                blankToNull(request.address()), Instant.now(clock));
        return ClientResponse.from(clients.save(client));
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> list(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id")));
        return PageResponse.of(clients.findAllByUserId(userId, pageable), ClientResponse::from);
    }

    @Transactional(readOnly = true)
    public ClientResponse get(Long userId, Long id) {
        return ClientResponse.from(findOwned(userId, id));
    }

    @Transactional
    public ClientResponse update(Long userId, Long id, ClientRequest request) {
        Client client = findOwned(userId, id);
        client.update(request.name().trim(), blankToNull(request.email()), blankToNull(request.address()));
        return ClientResponse.from(client);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Client client = findOwned(userId, id);
        if (invoices.existsByClientId(client.getId())) {
            throw new ConflictException("This client has invoices and cannot be deleted");
        }
        clients.delete(client);
    }

    /** Returns the client only if it belongs to the user; otherwise 404 (never reveal that it exists). */
    public Client findOwned(Long userId, Long id) {
        return clients.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Client", id));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
