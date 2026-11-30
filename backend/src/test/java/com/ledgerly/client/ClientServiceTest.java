package com.ledgerly.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerly.client.dto.ClientRequest;
import com.ledgerly.client.dto.ClientResponse;
import com.ledgerly.common.ConflictException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.invoice.InvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class ClientServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T20:00:00Z");

    private ClientRepository repository;
    private InvoiceRepository invoices;
    private ClientService service;

    @BeforeEach
    void setUp() {
        repository = mock(ClientRepository.class);
        invoices = mock(InvoiceRepository.class);
        service = new ClientService(repository, invoices, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createAssignsOwnerAndCleansBlankFields() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ClientResponse response = service.create(5L, new ClientRequest("  Northwind ", " ", ""));

        ArgumentCaptor<Client> saved = ArgumentCaptor.forClass(Client.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("Northwind");
        assertThat(response.email()).isNull();
        assertThat(response.address()).isNull();
        assertThat(response.createdAt()).isEqualTo(NOW);
    }

    @Test
    void getOtherUsersClientIsNotFound() {
        when(repository.findByIdAndUserId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(5L, 9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void updateChangesFieldsOfOwnedClient() {
        Client client = new Client(5L, "Old", null, null, NOW);
        when(repository.findByIdAndUserId(1L, 5L)).thenReturn(Optional.of(client));

        ClientResponse response = service.update(5L, 1L, new ClientRequest("New", "a@b.co", "Addr"));

        assertThat(response.name()).isEqualTo("New");
        assertThat(response.email()).isEqualTo("a@b.co");
        assertThat(response.address()).isEqualTo("Addr");
    }

    @Test
    void deleteOfMissingClientDoesNotDeleteAnything() {
        when(repository.findByIdAndUserId(1L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(5L, 1L)).isInstanceOf(NotFoundException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void listClampsPageSizeToMaximum() {
        when(repository.findAllByUserId(eq(5L), any())).thenReturn(Page.empty());

        service.list(5L, -3, 10_000);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAllByUserId(eq(5L), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(ClientService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getPageNumber()).isZero();
    }

    @Test
    void listMapsPageMetadata() {
        Client client = new Client(5L, "A", null, null, NOW);
        when(repository.findAllByUserId(eq(5L), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(client), org.springframework.data.domain.PageRequest.of(0, 20), 1));

        var page = service.list(5L, 0, 20);

        assertThat(page.content()).extracting(ClientResponse::name).containsExactly("A");
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void deleteIsBlockedWhenClientHasInvoices() {
        Client client = new Client(5L, "A", null, null, NOW);
        org.springframework.test.util.ReflectionTestUtils.setField(client, "id", 1L);
        when(repository.findByIdAndUserId(1L, 5L)).thenReturn(Optional.of(client));
        when(invoices.existsByClientId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(5L, 1L)).isInstanceOf(ConflictException.class);
        verify(repository, never()).delete(any());
    }
}
