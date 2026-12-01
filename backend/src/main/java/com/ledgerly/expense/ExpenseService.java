package com.ledgerly.expense;

import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.common.PageResponse;
import com.ledgerly.expense.dto.CategoryResponse;
import com.ledgerly.expense.dto.ExpenseRequest;
import com.ledgerly.expense.dto.ExpenseResponse;
import com.ledgerly.receipt.ReceiptRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

    static final int MAX_PAGE_SIZE = 100;

    private final ExpenseRepository expenses;
    private final CategoryRepository categories;
    private final ReceiptRepository receipts;
    private final Clock clock;

    public ExpenseService(ExpenseRepository expenses, CategoryRepository categories, ReceiptRepository receipts,
                          Clock clock) {
        this.expenses = expenses;
        this.categories = categories;
        this.receipts = receipts;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        return categories.findAll(Sort.by("name")).stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public ExpenseResponse create(Long userId, ExpenseRequest request) {
        Expense expense = new Expense(userId, Instant.now(clock));
        apply(userId, expense, request);
        return ExpenseResponse.from(expenses.save(expense));
    }

    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> list(Long userId, Long categoryId, LocalDate from, LocalDate to,
                                              int page, int size) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new BadRequestException("to", "'to' must be on or after 'from'");
        }
        Specification<Expense> spec = (root, query, cb) -> cb.equal(root.get("userId"), userId);
        if (categoryId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("expenseDate"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("expenseDate"), to));
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("expenseDate"), Sort.Order.desc("id")));
        return PageResponse.of(expenses.findAll(spec, pageable), ExpenseResponse::from);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(Long userId, Long id) {
        return ExpenseResponse.from(findOwned(userId, id));
    }

    @Transactional
    public ExpenseResponse update(Long userId, Long id, ExpenseRequest request) {
        Expense expense = findOwned(userId, id);
        apply(userId, expense, request);
        return ExpenseResponse.from(expense);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        expenses.delete(findOwned(userId, id));
    }

    private Expense findOwned(Long userId, Long id) {
        return expenses.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Expense", id));
    }

    private void apply(Long userId, Expense expense, ExpenseRequest request) {
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new BadRequestException("categoryId", "Unknown category"));
        if (request.receiptId() != null && receipts.findByIdAndUserId(request.receiptId(), userId).isEmpty()) {
            throw new BadRequestException("receiptId", "Unknown receipt");
        }
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        expense.update(category, request.vendor().trim(), request.amount(), request.expenseDate(), notes,
                request.receiptId());
    }
}
