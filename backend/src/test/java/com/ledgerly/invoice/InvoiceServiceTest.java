package com.ledgerly.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerly.client.Client;
import com.ledgerly.client.ClientRepository;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.invoice.dto.InvoiceRequest;
import com.ledgerly.invoice.dto.InvoiceResponse;
import com.ledgerly.invoice.dto.LineItemRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

class InvoiceServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T20:00:00Z");
    private static final Long USER = 5L;

    private InvoiceRepository invoices;
    private ClientRepository clients;
    private InvoiceService service;
    private Client client;

    @BeforeEach
    void setUp() {
        invoices = mock(InvoiceRepository.class);
        clients = mock(ClientRepository.class);
        service = new InvoiceService(invoices, clients, Clock.fixed(NOW, ZoneOffset.UTC));
        client = new Client(USER, "Northwind", null, null, NOW);
        ReflectionTestUtils.setField(client, "id", 10L);
        when(clients.findByIdAndUserId(10L, USER)).thenReturn(Optional.of(client));
        when(invoices.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static InvoiceRequest request(LocalDate issue, LocalDate due, String taxRate, List<LineItemRequest> lines) {
        return new InvoiceRequest(10L, issue, due, new BigDecimal(taxRate), "  Thanks!  ", lines);
    }

    private static InvoiceRequest validRequest() {
        return request(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 29), "10",
                List.of(new LineItemRequest(" Design ", new BigDecimal("2"), new BigDecimal("150.00")),
                        new LineItemRequest("Hosting", new BigDecimal("1"), new BigDecimal("20.00"))));
    }

    private Invoice existing(InvoiceStatus status) {
        Invoice invoice = new Invoice(USER, "INV-00001", NOW);
        invoice.edit(client, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), BigDecimal.ZERO, null,
                List.of(new LineItem("Work", BigDecimal.ONE, BigDecimal.TEN, 0)), NOW);
        ReflectionTestUtils.setField(invoice, "status", status);
        when(invoices.findByIdAndUserId(1L, USER)).thenReturn(Optional.of(invoice));
        return invoice;
    }

    @Test
    void createBuildsDraftWithNumberLinesAndTotals() {
        when(invoices.countByUserId(USER)).thenReturn(0L);

        InvoiceResponse response = service.create(USER, validRequest());

        assertThat(response.number()).isEqualTo("INV-00001");
        assertThat(response.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(response.allowedTransitions()).containsExactly(InvoiceStatus.SENT);
        assertThat(response.clientName()).isEqualTo("Northwind");
        assertThat(response.notes()).isEqualTo("Thanks!");
        assertThat(response.lineItems()).extracting(l -> l.description()).containsExactly("Design", "Hosting");
        assertThat(response.subtotal()).isEqualByComparingTo("320.00");
        assertThat(response.tax()).isEqualByComparingTo("32.00");
        assertThat(response.total()).isEqualByComparingTo("352.00");
    }

    @Test
    void invoiceNumberSkipsNumbersAlreadyTaken() {
        when(invoices.countByUserId(USER)).thenReturn(2L);
        when(invoices.existsByUserIdAndNumber(USER, "INV-00003")).thenReturn(true);
        when(invoices.existsByUserIdAndNumber(USER, "INV-00004")).thenReturn(false);

        assertThat(service.nextNumber(USER)).isEqualTo("INV-00004");
    }

    @Test
    void createRejectsDueDateBeforeIssueDate() {
        InvoiceRequest request = request(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 30), "0",
                validRequest().lineItems());

        assertThatThrownBy(() -> service.create(USER, request))
                .isInstanceOf(BadRequestException.class)
                .extracting("field").isEqualTo("dueDate");
        verify(invoices, never()).save(any());
    }

    @Test
    void createRejectsClientOwnedBySomeoneElse() {
        when(clients.findByIdAndUserId(10L, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(USER, validRequest()))
                .isInstanceOf(BadRequestException.class)
                .extracting("field").isEqualTo("clientId");
    }

    @Test
    void updateReplacesLinesOfDraft() {
        existing(InvoiceStatus.DRAFT);

        InvoiceResponse response = service.update(USER, 1L, validRequest());

        assertThat(response.lineItems()).hasSize(2);
        assertThat(response.total()).isEqualByComparingTo("352.00");
    }

    @Test
    void updateOfSentInvoiceIsRejected() {
        existing(InvoiceStatus.SENT);

        assertThatThrownBy(() -> service.update(USER, 1L, validRequest()))
                .isInstanceOf(InvoiceNotEditableException.class);
    }

    @Test
    void changeStatusUsesTheStateMachine() {
        existing(InvoiceStatus.DRAFT);

        assertThat(service.changeStatus(USER, 1L, InvoiceStatus.SENT).status()).isEqualTo(InvoiceStatus.SENT);
        assertThatThrownBy(() -> service.changeStatus(USER, 1L, InvoiceStatus.DRAFT))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void deleteOnlyAllowedForDrafts() {
        Invoice draft = existing(InvoiceStatus.DRAFT);
        service.delete(USER, 1L);
        verify(invoices).delete(draft);

        existing(InvoiceStatus.PAID);
        assertThatThrownBy(() -> service.delete(USER, 1L)).isInstanceOf(InvoiceNotEditableException.class);
    }

    @Test
    void getUnknownInvoiceIsNotFound() {
        when(invoices.findByIdAndUserId(anyLong(), eq(USER))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(USER, 99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listClampsPageSize() {
        when(invoices.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.list(USER, InvoiceStatus.SENT, 10L, -1, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(invoices).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(InvoiceService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getPageNumber()).isZero();
    }
}
