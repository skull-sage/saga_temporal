package com.saga.orchestrator.infrastructure;

import com.saga.orchestrator.domain.OrderRequest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class DownstreamClients {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
        new ParameterizedTypeReference<>() {};

    private final RestClient inventoryClient;
    private final RestClient paymentClient;
    private final RestClient shipmentClient;
    private final RestClient complianceClient;

    public DownstreamClients(
        @Value("${services.inventory.url:http://localhost:8081}") String inventoryUrl,
        @Value("${services.payment.url:http://localhost:8082}") String paymentUrl,
        @Value("${services.shipment.url:http://localhost:8083}") String shipmentUrl,
        @Value("${services.compliance.url:http://localhost:8084}") String complianceUrl
    ) {
        this.inventoryClient = RestClient.builder().baseUrl(inventoryUrl).build();
        this.paymentClient = RestClient.builder().baseUrl(paymentUrl).build();
        this.shipmentClient = RestClient.builder().baseUrl(shipmentUrl).build();
        this.complianceClient = RestClient.builder().baseUrl(complianceUrl).build();
    }

    public void reserveInventory(OrderRequest order, String workflowId) {
        inventoryClient.post()
            .uri("/inventory/reserve")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of(
                "orderId", order.orderId(),
                "itemId", order.itemId(),
                "quantity", order.quantity()
            ))
            .retrieve()
            .toBodilessEntity();
    }

    public void releaseInventory(OrderRequest order, String workflowId) {
        inventoryClient.post()
            .uri("/inventory/release")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of("orderId", order.orderId()))
            .retrieve()
            .toBodilessEntity();
    }

    public void chargePayment(OrderRequest order, String workflowId) {
        paymentClient.post()
            .uri("/payments/charge")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of(
                "orderId", order.orderId(),
                "customerId", order.customerId(),
                "amount", order.amount()
            ))
            .retrieve()
            .toBodilessEntity();
    }

    public void refundPayment(OrderRequest order, String workflowId) {
        paymentClient.post()
            .uri("/payments/refund")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of("orderId", order.orderId()))
            .retrieve()
            .toBodilessEntity();
    }

    public void scheduleShipping(OrderRequest order, String workflowId) {
        shipmentClient.post()
            .uri("/shipments/schedule")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of(
                "orderId", order.orderId(),
                "itemId", order.itemId(),
                "customerId", order.customerId(),
                "shippingAddress", order.shippingAddress() == null ? "" : order.shippingAddress(),
                "simulateFailure", order.simulateShipmentFailure()
            ))
            .retrieve()
            .toBodilessEntity();
    }

    public void cancelShipping(OrderRequest order, String workflowId) {
        shipmentClient.post()
            .uri("/shipments/cancel")
            .header("X-Workflow-Id", workflowId)
            .body(Map.of("orderId", order.orderId()))
            .retrieve()
            .toBodilessEntity();
    }

    public Map<String, Object> getInventoryState() {
        return inventoryClient.get().uri("/inventory/state").retrieve().body(MAP_TYPE);
    }

    public Map<String, Object> getPaymentState() {
        return paymentClient.get().uri("/payments/state").retrieve().body(MAP_TYPE);
    }

    public Map<String, Object> getShipmentState() {
        return shipmentClient.get().uri("/shipments/state").retrieve().body(MAP_TYPE);
    }

    public Map<String, Object> getComplianceState() {
        return complianceClient.get().uri("/compliance/state").retrieve().body(MAP_TYPE);
    }
}
