package com.ledgerly.client;

import com.ledgerly.auth.CurrentUser;
import com.ledgerly.client.dto.ClientRequest;
import com.ledgerly.client.dto.ClientResponse;
import com.ledgerly.common.OpenApiConfig;
import com.ledgerly.common.PageResponse;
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
@RequestMapping("/api/v1/clients")
@Tag(name = "Clients", description = "The current user's clients")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping
    @Operation(summary = "List clients", description = "Paginated, sorted by name. Max page size 100.")
    public PageResponse<ClientResponse> list(@AuthenticationPrincipal Jwt jwt,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return clientService.list(CurrentUser.id(jwt), page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a client")
    @ApiResponse(responseCode = "201", description = "Client created")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    public ClientResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ClientRequest request) {
        return clientService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a client")
    @ApiResponse(responseCode = "404", description = "No such client for this user")
    public ClientResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return clientService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a client")
    @ApiResponse(responseCode = "404", description = "No such client for this user")
    public ClientResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                 @Valid @RequestBody ClientRequest request) {
        return clientService.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a client")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "No such client for this user")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        clientService.delete(CurrentUser.id(jwt), id);
    }
}
