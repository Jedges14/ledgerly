package com.ledgerly.invoice;

import com.ledgerly.auth.CurrentUser;
import com.ledgerly.common.OpenApiConfig;
import com.ledgerly.common.PageResponse;
import com.ledgerly.invoice.dto.InvoiceRequest;
import com.ledgerly.invoice.dto.InvoiceResponse;
import com.ledgerly.invoice.dto.InvoiceSummaryResponse;
import com.ledgerly.invoice.dto.StatusChangeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/invoices")
@Tag(name = "Invoices", description = "Invoices with line items, computed totals and a status lifecycle")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    @Operation(summary = "List invoices",
            description = "Newest first. Optional filters: status, clientId. Max page size 100.")
    public PageResponse<InvoiceSummaryResponse> list(@AuthenticationPrincipal Jwt jwt,
                                                     @RequestParam(required = false) InvoiceStatus status,
                                                     @RequestParam(required = false) Long clientId,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return invoiceService.list(CurrentUser.id(jwt), status, clientId, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a draft invoice", description = "The invoice number is assigned automatically.")
    @ApiResponse(responseCode = "201", description = "Invoice created as DRAFT")
    @ApiResponse(responseCode = "400", description = "Invalid input, unknown client, or due date before issue date")
    public InvoiceResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody InvoiceRequest request) {
        return invoiceService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an invoice with line items and totals")
    @ApiResponse(responseCode = "404", description = "No such invoice for this user")
    public InvoiceResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return invoiceService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a draft invoice")
    @ApiResponse(responseCode = "409", description = "Invoice is not a draft")
    public InvoiceResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody InvoiceRequest request) {
        return invoiceService.update(CurrentUser.id(jwt), id, request);
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Change invoice status",
            description = "Allowed: DRAFT→SENT, SENT→PAID, SENT→OVERDUE, OVERDUE→PAID. Others return 409.")
    @ApiResponse(responseCode = "409", description = "Illegal status transition")
    public InvoiceResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @Valid @RequestBody StatusChangeRequest request) {
        return invoiceService.changeStatus(CurrentUser.id(jwt), id, request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a draft invoice")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "409", description = "Invoice is not a draft")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        invoiceService.delete(CurrentUser.id(jwt), id);
    }
}
