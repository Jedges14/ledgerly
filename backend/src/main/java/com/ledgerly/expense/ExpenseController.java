package com.ledgerly.expense;

import com.ledgerly.auth.CurrentUser;
import com.ledgerly.common.OpenApiConfig;
import com.ledgerly.common.PageResponse;
import com.ledgerly.expense.dto.CategoryResponse;
import com.ledgerly.expense.dto.ExpenseRequest;
import com.ledgerly.expense.dto.ExpenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Expenses", description = "The current user's expenses and the expense categories")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping("/expense-categories")
    @Operation(summary = "List expense categories")
    public List<CategoryResponse> categories() {
        return expenseService.categories();
    }

    @GetMapping("/expenses")
    @Operation(summary = "List expenses",
            description = "Newest first. Optional filters: categoryId, from and to (inclusive ISO dates). "
                    + "Max page size 100.")
    public PageResponse<ExpenseResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return expenseService.list(CurrentUser.id(jwt), categoryId, from, to, page, size);
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an expense")
    @ApiResponse(responseCode = "201", description = "Expense created")
    @ApiResponse(responseCode = "400", description = "Invalid input, unknown category or receipt")
    public ExpenseResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExpenseRequest request) {
        return expenseService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping("/expenses/{id}")
    @Operation(summary = "Get an expense")
    @ApiResponse(responseCode = "404", description = "No such expense for this user")
    public ExpenseResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return expenseService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/expenses/{id}")
    @Operation(summary = "Update an expense")
    @ApiResponse(responseCode = "404", description = "No such expense for this user")
    public ExpenseResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody ExpenseRequest request) {
        return expenseService.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/expenses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an expense")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        expenseService.delete(CurrentUser.id(jwt), id);
    }
}
