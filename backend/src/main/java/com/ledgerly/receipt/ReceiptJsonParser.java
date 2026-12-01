package com.ledgerly.receipt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Validates a model's JSON answer and turns it into an {@link ExtractedReceipt}. Never trusts the model:
 * anything missing or out of range becomes a {@link ReceiptExtractionException} with a short reason, and the
 * user fills the expense form manually.
 */
public final class ReceiptJsonParser {

    static final int MAX_VENDOR_LENGTH = 200;
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");
    private static final Pattern DECIMAL = Pattern.compile("\\d{1,10}(\\.\\d{1,4})?");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    private static final LocalDate EARLIEST = LocalDate.of(1990, 1, 1);
    /** Models sometimes ignore the ISO instruction; accept a few unambiguous day-first formats too. */
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/uuuu"),
            DateTimeFormatter.ofPattern("dd-MM-uuuu"),
            DateTimeFormatter.ofPattern("dd.MM.uuuu"),
            DateTimeFormatter.ofPattern("uuuu/MM/dd"));
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ReceiptJsonParser() {
    }

    public static ExtractedReceipt parse(String json, LocalDate today) {
        JsonNode root;
        try {
            root = JSON.readTree(stripCodeFence(json));
        } catch (JacksonException | IllegalArgumentException e) {
            throw new ReceiptExtractionException("Model output was not valid JSON", json, e);
        }
        if (root == null || !root.isObject()) {
            throw new ReceiptExtractionException("Model output was not a JSON object", json);
        }
        return new ExtractedReceipt(
                vendor(root, json),
                date(root, json, today),
                total(root, json),
                currency(root),
                confidence(root));
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        String value = node.isValueNode() ? node.asString().trim() : null;
        return value == null || value.isEmpty() ? null : value;
    }

    private static String vendor(JsonNode root, String raw) {
        String vendor = text(root, "vendor");
        if (vendor == null) {
            throw new ReceiptExtractionException("No vendor found on the receipt", raw);
        }
        vendor = vendor.replaceAll("\\s+", " ");
        return vendor.length() > MAX_VENDOR_LENGTH ? vendor.substring(0, MAX_VENDOR_LENGTH) : vendor;
    }

    private static LocalDate date(JsonNode root, String raw, LocalDate today) {
        String value = text(root, "date");
        if (value == null) {
            throw new ReceiptExtractionException("No date found on the receipt", raw);
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                LocalDate date = LocalDate.parse(value, format);
                if (date.isBefore(EARLIEST) || date.isAfter(today.plusDays(1))) {
                    throw new ReceiptExtractionException("Receipt date " + date + " is out of range", raw);
                }
                return date;
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        throw new ReceiptExtractionException("Could not read the receipt date", raw);
    }

    private static BigDecimal total(JsonNode root, String raw) {
        String value = text(root, "total");
        if (value == null) {
            throw new ReceiptExtractionException("No total found on the receipt", raw);
        }
        if (value.contains("-")) {
            throw new ReceiptExtractionException("Receipt total is out of range", raw);
        }
        // Drop currency symbols/codes, spaces and thousands separators: "RM 1,234.50" -> "1234.50"
        String cleaned = value.replaceAll("[^0-9.,]", "").replace(",", "");
        if (!DECIMAL.matcher(cleaned).matches()) {
            throw new ReceiptExtractionException("Could not read the receipt total", raw);
        }
        BigDecimal total = new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
        if (total.signum() <= 0 || total.compareTo(MAX_TOTAL) > 0) {
            throw new ReceiptExtractionException("Receipt total is out of range", raw);
        }
        return total;
    }

    private static String currency(JsonNode root) {
        String value = text(root, "currency");
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase(Locale.ROOT);
        return CURRENCY.matcher(upper).matches() ? upper : null;
    }

    private static BigDecimal confidence(JsonNode root) {
        JsonNode node = root.get("confidence");
        if (node == null || !node.isNumber()) {
            return null;
        }
        BigDecimal value = node.decimalValue();
        if (value.signum() < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            return null;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Some models wrap JSON in ```json fences even when asked not to. */
    private static String stripCodeFence(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(json)?\\s*", "").replaceFirst("\\s*```$", "");
        }
        return trimmed;
    }
}
