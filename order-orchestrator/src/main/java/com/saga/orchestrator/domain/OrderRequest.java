package com.saga.orchestrator.domain;

import java.math.BigDecimal;

public record OrderRequest(
    String orderId,
    String itemId,
    String customerId,
    int quantity,
    BigDecimal amount,
    String shippingAddress,
    boolean simulateShipmentFailure,
    String originCountry,
    String documentRefs
) {
}
