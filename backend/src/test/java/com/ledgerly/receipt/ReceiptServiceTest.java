package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ledgerly.common.BadRequestException;
import com.ledgerly.common.NotFoundException;
import com.ledgerly.common.TooManyRequestsException;
import com.ledgerly.receipt.dto.ReceiptUploadResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

class ReceiptServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T15:30:00Z");

    private ReceiptRepository receipts;
    private StorageService storage;
    private ApplicationEventPublisher events;
    private ReceiptService service;

    @BeforeEach
    void setUp() {
        receipts = mock(ReceiptRepository.class);
        storage = mock(StorageService.class);
        events = mock(ApplicationEventPublisher.class);
        ReceiptProperties props = new ReceiptProperties("fake", "/tmp", 3,
                new ReceiptProperties.Ollama("http://x", "m", Duration.ofSeconds(1), 0, Duration.ZERO, false, 1600, 8192));
        service = new ReceiptService(receipts, storage, events, props, Clock.fixed(NOW, ZoneOffset.UTC));
        when(storage.store(anyLong(), any(), any())).thenReturn("5/key.png");
        when(receipts.save(any())).thenAnswer(inv -> {
            Receipt r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 99L);
            return r;
        });
    }

    @Test
    void storesFileCreatesPendingReceiptAndQueuesExtraction() {
        ReceiptUploadResponse response = service.upload(5L, TestImages.png());

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.status()).isEqualTo(ReceiptStatus.PENDING);
        verify(storage).store(eq(5L), any(), eq("png"));
        verify(events).publishEvent(new ReceiptUploadedEvent(99L));
    }

    @Test
    void rejectsEmptyAndUnsupportedFilesBeforeStoringAnything() {
        assertThatThrownBy(() -> service.upload(5L, new byte[0])).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.upload(5L, "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("JPEG, PNG or PDF");
        verifyNoInteractions(storage, events);
    }

    @Test
    void rejectsFilesOverTenMegabytes() {
        byte[] big = new byte[(int) ReceiptService.MAX_BYTES + 1];
        System.arraycopy(TestImages.png(), 0, big, 0, 8);

        assertThatThrownBy(() -> service.upload(5L, big)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void enforcesDailyLimitCountedFromUtcMidnight() {
        when(receipts.countByUserIdAndCreatedAtGreaterThanEqual(5L, Instant.parse("2026-11-29T00:00:00Z")))
                .thenReturn(3L);

        assertThatThrownBy(() -> service.upload(5L, TestImages.png()))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("3");
        verify(storage, never()).store(anyLong(), any(), any());
    }

    @Test
    void getOtherUsersReceiptIsNotFound() {
        when(receipts.findByIdAndUserId(1L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(5L, 1L)).isInstanceOf(NotFoundException.class);
    }
}
