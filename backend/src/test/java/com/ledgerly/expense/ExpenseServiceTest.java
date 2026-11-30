package com.ledgerly.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.expense.dto.ExpenseRequest;
import com.ledgerly.expense.dto.ExpenseResponse;
import com.ledgerly.receipt.Receipt;
import com.ledgerly.receipt.ReceiptRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

class ExpenseServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T20:00:00Z");
    private static final Long USER = 5L;

    private ExpenseRepository expenses;
    private CategoryRepository categories;
    private ReceiptRepository receipts;
    private ExpenseService service;
    private Category meals;

    @BeforeEach
    void setUp() {
        expenses = mock(ExpenseRepository.class);
        categories = mock(CategoryRepository.class);
        receipts = mock(ReceiptRepository.class);
        service = new ExpenseService(expenses, categories, receipts, Clock.fixed(NOW, ZoneOffset.UTC));
        meals = new Category();
        ReflectionTestUtils.setField(meals, "id", 3L);
        ReflectionTestUtils.setField(meals, "name", "Meals");
        when(categories.findById(3L)).thenReturn(Optional.of(meals));
        when(expenses.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static ExpenseRequest request(Long receiptId) {
        return new ExpenseRequest(3L, "  Cafe Nero ", new BigDecimal("8.50"), LocalDate.of(2026, 11, 28),
                "  ", receiptId);
    }

    @Test
    void createTrimsAndAssignsOwnerAndCategory() {
        ExpenseResponse response = service.create(USER, request(null));

        assertThat(response.vendor()).isEqualTo("Cafe Nero");
        assertThat(response.categoryName()).isEqualTo("Meals");
        assertThat(response.amount()).isEqualByComparingTo("8.50");
        assertThat(response.notes()).isNull();
        assertThat(response.createdAt()).isEqualTo(NOW);
    }

    @Test
    void unknownCategoryIsABadRequest() {
        ExpenseRequest bad = new ExpenseRequest(99L, "X", BigDecimal.ONE, LocalDate.now(), null, null);

        assertThatThrownBy(() -> service.create(USER, bad))
                .isInstanceOf(BadRequestException.class)
                .extracting("field").isEqualTo("categoryId");
        verify(expenses, never()).save(any());
    }

    @Test
    void receiptMustBelongToTheUser() {
        when(receipts.findByIdAndUserId(7L, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(USER, request(7L)))
                .isInstanceOf(BadRequestException.class)
                .extracting("field").isEqualTo("receiptId");
    }

    @Test
    void ownedReceiptIsLinked() {
        when(receipts.findByIdAndUserId(7L, USER))
                .thenReturn(Optional.of(new Receipt(USER, "k", "image/png", 1, NOW)));

        assertThat(service.create(USER, request(7L)).receiptId()).isEqualTo(7L);
    }

    @Test
    void reversedDateRangeIsRejected() {
        assertThatThrownBy(() -> service.list(USER, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1), 0, 20))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listClampsPageSize() {
        when(expenses.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.list(USER, 3L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), -2, 1000);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(expenses).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(ExpenseService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getPageNumber()).isZero();
    }

    @Test
    void missingExpenseIsNotFound() {
        when(expenses.findByIdAndUserId(1L, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(USER, 1L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(USER, 1L)).isInstanceOf(NotFoundException.class);
    }
}
