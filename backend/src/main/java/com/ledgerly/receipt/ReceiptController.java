package com.ledgerly.receipt;

import com.ledgerly.auth.CurrentUser;
import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.OpenApiConfig;
import com.ledgerly.receipt.dto.ReceiptResponse;
import com.ledgerly.receipt.dto.ReceiptUploadResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/receipts")
@Tag(name = "Receipts", description = "Receipt upload and automatic extraction of vendor, date and total")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Upload a receipt",
            description = "JPEG, PNG or PDF up to 10 MB (type is checked from the file content). Extraction runs "
                    + "asynchronously; poll GET /receipts/{id} until status is EXTRACTED or FAILED.")
    @ApiResponse(responseCode = "202", description = "Stored; extraction queued (status PENDING)")
    @ApiResponse(responseCode = "400", description = "Empty or unsupported file")
    @ApiResponse(responseCode = "413", description = "File larger than 10 MB")
    @ApiResponse(responseCode = "429", description = "Daily upload limit reached")
    public ReceiptUploadResponse upload(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
        try {
            return receiptService.upload(CurrentUser.id(jwt), file.getBytes());
        } catch (IOException e) {
            throw new BadRequestException("file", "Could not read the uploaded file");
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a receipt's extraction status and fields")
    @ApiResponse(responseCode = "404", description = "No such receipt for this user")
    public ReceiptResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return receiptService.get(CurrentUser.id(jwt), id);
    }
}
