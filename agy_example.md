*(Note: Assuming you mean the **Saga** pattern—often misspelled "Sage"—for managing distributed transactions across microservices.)*

---

### 1. The Problem: Distributed Transactions
In a single database, you can use `BEGIN ... COMMIT / ROLLBACK` so that either **everything** succeeds or **nothing** changes.

In microservices (e.g., separate **Order**, **Payment**, **Inventory**, and **Shipping** services with separate databases), you cannot use a single database transaction. If **Payment** succeeds and **Shipping** fails, you are left with a charged customer and no shipment.

### 2. What is the Saga Pattern?
A **Saga** breaks one big distributed transaction into a sequence of small, local transactions.  
For every forward action, you define a **compensating action** (an "undo" step):

| Step | Forward Action | Compensating Action (Undo) |
| :--- | :--- | :--- |
| 1 | Reserve Inventory | Release Inventory |
| 2 | Charge Payment | Refund Payment |
| 3 | Schedule Shipping | Cancel Shipping |

In **Saga Orchestration**, one central coordinator (the **orchestrator**) tells each service what to do next and triggers the undo steps in **reverse order** if something fails.

---

### 3. What is Temporal, and Why Use It Here?
**Temporal** is a **durable execution** platform. Think of it as a crash-proof workflow runner:
* **It remembers state automatically:** If your orchestrator server crashes halfway through an order, Temporal restarts the workflow on another machine and resumes from the exact step it left off.
* **Built-in retries & timeouts:** If the Payment API is temporarily down, Temporal automatically retries it with backoff—without you writing retry queues or cron jobs.
* **Saga as normal code:** Instead of maintaining complex database state machines or Kafka event chains, you write a regular function (a **Temporal Workflow**) with `try / catch`.

---

### 4. Step-by-Step Example: Placing an Order

Imagine a customer buys a laptop. Here is how Temporal orchestrates the Saga step by step.

#### Step 1: Define the Steps (Temporal Activities)
Each microservice operation is wrapped as a Temporal **Activity** (a single unit of work), along with its compensation:
1. `reserveInventory(order)` / `releaseInventory(order)`
2. `chargePayment(order)` / `refundPayment(order)`
3. `scheduleShipping(order)` / `cancelShipping(order)`

#### Step 2: Create the Orchestrator (Temporal Workflow)
You write a Workflow function that maintains a list of `compensations` to run if anything fails:

```python
# Conceptual Python-style Temporal Workflow
async def order_saga_workflow(order):
    compensations = []

    try:
        # Step 1: Reserve Inventory
        compensations.append(lambda: release_inventory(order))
        await execute_activity(reserve_inventory, order)

        # Step 2: Charge Payment
        compensations.append(lambda: refund_payment(order))
        await execute_activity(charge_payment, order)

        # Step 3: Schedule Shipping
        await execute_activity(schedule_shipping, order)

        return "Order Completed!"

    except Exception as err:
        # Something failed! Run compensations in REVERSE order
        for undo in reversed(compensations):
            await execute_activity(undo)
        return f"Order Failed & Rolled Back: {err}"
```

*(Note: Adding the compensation **before** or right as you call the activity ensures you also clean up if the activity timed out in an uncertain state—provided your undo activity is safe to run even if the forward step didn't finish.)*

#### Step 3: Trace the Happy Path
1. Workflow starts and registers `release_inventory`.
2. Calls `reserve_inventory` -> **Success**.
3. Registers `refund_payment`.
4. Calls `charge_payment` -> **Success**.
5. Calls `schedule_shipping` -> **Success**.
6. Workflow finishes and returns `"Order Completed!"`.

#### Step 4: Trace a Failure Path (Rollback)
Suppose **Inventory** and **Payment** succeed, but **Shipping** fails (e.g., invalid address or out of delivery zone):
1. `reserve_inventory` -> **Success** (`compensations = [release_inventory]`).
2. `charge_payment` -> **Success** (`compensations = [release_inventory, refund_payment]`).
3. `schedule_shipping` -> Temporal retries a few times if configured, then throws a permanent **Failure**.
4. Execution jumps to `except`:
   * Runs `refund_payment` (undoes Step 2).
   * Runs `release_inventory` (undoes Step 1).
5. All services are back in a consistent state.

#### Step 5: What if the Server Crashes Mid-Rollback?
Suppose the worker running `order_saga_workflow` loses power right after `refund_payment` finishes, before `release_inventory` runs:
1. Temporal's server sees the worker stopped responding.
2. Another worker picks up the workflow and **replays** its event history.
3. Temporal sees `reserve_inventory`, `charge_payment`, `schedule_shipping (failed)`, and `refund_payment (done)` already happened—so it **does not** re-charge or re-refund the customer.
4. It immediately executes `release_inventory` and finishes cleanly.

---

### 5. Three Golden Rules for Temporal Sagas
1. **Make Activities Idempotent:** Because Temporal may retry an activity on network timeouts, `charge_payment(order_id="123")` must not double-charge if called twice (use an idempotency key like `order_id`).
2. **Compensations Must Never Give Up Easily:** Forward steps might fail permanently (e.g., "insufficient funds"), but compensations (e.g., "refund") should be retried aggressively until they succeed.
3. **Distinguish Retryable vs. Non-Retryable Errors:** A network glitch should be retried; a `"Card Declined"` error should fail immediately and trigger the Saga rollback.


Here is a complete, idiomatic **Java + Spring Boot + Temporal** implementation of the Order Saga.

The Temporal Java SDK actually includes a built-in **`Saga`** helper class (`io.temporal.workflow.Saga`) that handles reverse-order compensation for you.

---

### 1. Dependencies (`pom.xml`)
Use the official Spring Boot starter for Temporal (check Maven Central for the latest `temporal-sdk` / `temporal-spring-boot-starter` version):

```xml
<dependency>
    <groupId>io.temporal</groupId>
    <artifactId>temporal-spring-boot-starter</artifactId>
    <version>1.25.2</version> <!-- or latest -->
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
```

---

### 2. Configuration (`application.yml`)
Point Spring Boot to your local Temporal server (e.g., started via `temporal server start-dev`):

```yaml
spring:
  temporal:
    namespace: default
    connection:
      target: 127.0.0.1:7233
    workers:
      - task-queue: order-saga-queue
```

---

### 3. Shared Data Model (`OrderRequest.java`)

```java
public record OrderRequest(String orderId, String itemId, int quantity, double amount) {}
```

---

### 4. Activities (Forward + Compensation Steps)

#### `OrderActivities.java`
```java
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface OrderActivities {
    @ActivityMethod void reserveInventory(OrderRequest order);
    @ActivityMethod void releaseInventory(OrderRequest order);

    @ActivityMethod void chargePayment(OrderRequest order);
    @ActivityMethod void refundPayment(OrderRequest order);

    @ActivityMethod void scheduleShipping(OrderRequest order);
    @ActivityMethod void cancelShipping(OrderRequest order);
}
```

#### `OrderActivitiesImpl.java`
Notice how we use `Activity.getExecutionContext().getInfo()` and SLF4J `MDC` so your Spring Boot console logs include the exact `workflowId`, `activityId`, and retry `attempt` shown in the Temporal UI.

```java
import io.temporal.activity.Activity;
import io.temporal.activity.ActivityInfo;
import io.temporal.failure.ApplicationFailure;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
@ActivityImpl(taskQueues = "order-saga-queue")
public class OrderActivitiesImpl implements OrderActivities {

    private static final Logger log = LoggerFactory.getLogger(OrderActivitiesImpl.class);

    @Override
    public void reserveInventory(OrderRequest order) {
        withTracingContext(order, () -> {
            log.info("Reserving inventory for item={} qty={}", order.itemId(), order.quantity());
            // Call Inventory Service / DB (idempotent by orderId)
        });
    }

    @Override
    public void releaseInventory(OrderRequest order) {
        withTracingContext(order, () -> {
            log.warn("COMPENSATION: Releasing inventory for item={}", order.itemId());
            // Undo inventory reservation
        });
    }

    @Override
    public void chargePayment(OrderRequest order) {
        withTracingContext(order, () -> {
            log.info("Charging payment amount={}", order.amount());
            // Call Payment Gateway
        });
    }

    @Override
    public void refundPayment(OrderRequest order) {
        withTracingContext(order, () -> {
            log.warn("COMPENSATION: Refunding payment amount={}", order.amount());
            // Refund Payment Gateway
        });
    }

    @Override
    public void scheduleShipping(OrderRequest order) {
        withTracingContext(order, () -> {
            log.info("Scheduling shipping for order={}", order.orderId());
            // Simulate a non-retryable business failure to test Saga rollback:
            if (order.amount() > 1000) {
                throw ApplicationFailure.newNonRetryableFailure(
                    "Shipping address validation failed for high-value order",
                    "ShippingValidationError"
                );
            }
        });
    }

    @Override
    public void cancelShipping(OrderRequest order) {
        withTracingContext(order, () -> {
            log.warn("COMPENSATION: Cancelling shipping for order={}", order.orderId());
        });
    }

    // Helper to attach Temporal trace IDs to Spring Boot logs
    private void withTracingContext(OrderRequest order, Runnable action) {
        ActivityInfo info = Activity.getExecutionContext().getInfo();
        try (var ignored1 = MDC.putCloseable("workflowId", info.getWorkflowId());
             var ignored2 = MDC.putCloseable("activityId", info.getActivityId());
             var ignored3 = MDC.putCloseable("attempt", String.valueOf(info.getAttempt()));
             var ignored4 = MDC.putCloseable("orderId", order.orderId())) {
            action.run();
        }
    }
}
```

---

### 5. Workflow (The Saga Orchestrator)

#### `OrderSagaWorkflow.java`
```java
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface OrderSagaWorkflow {
    @WorkflowMethod
    String processOrder(OrderRequest order);
}
```

#### `OrderSagaWorkflowImpl.java`
* Always use **`Workflow.getLogger(...)`** inside a Workflow (it automatically suppresses duplicate logs when Temporal replays history).
* Use **`Saga`** to register each compensation right before/after its forward step, and call `saga.compensate()` in the `catch` block.

```java
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.spring.boot.WorkflowImpl;
import io.temporal.workflow.Saga;
import io.temporal.workflow.Workflow;
import org.slf4j.Logger;

import java.time.Duration;

@WorkflowImpl(taskQueues = "order-saga-queue")
public class OrderSagaWorkflowImpl implements OrderSagaWorkflow {

    // Replay-safe logger
    private static final Logger log = Workflow.getLogger(OrderSagaWorkflowImpl.class);

    private final OrderActivities activities = Workflow.newActivityStub(
        OrderActivities.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(10))
            .setRetryOptions(RetryOptions.newBuilder()
                .setMaximumAttempts(3)
                .setInitialInterval(Duration.ofSeconds(1))
                .build())
            .build()
    );

    @Override
    public String processOrder(OrderRequest order) {
        // parallelCompensation=false ensures undo runs in strict reverse order
        Saga.Options sagaOptions = new Saga.Options.Builder()
            .setParallelCompensation(false)
            .build();
        Saga saga = new Saga(sagaOptions);

        try {
            log.info("Starting Order Saga for orderId={}", order.orderId());

            // Step 1: Inventory
            saga.addCompensation(activities::releaseInventory, order);
            activities.reserveInventory(order);

            // Step 2: Payment
            saga.addCompensation(activities::refundPayment, order);
            activities.chargePayment(order);

            // Step 3: Shipping
            saga.addCompensation(activities::cancelShipping, order);
            activities.scheduleShipping(order);

            log.info("Order Saga completed successfully for orderId={}", order.orderId());
            return "COMPLETED";

        } catch (ActivityFailure e) {
            log.error("Order Saga failed at step [{}], triggering compensations...",
                e.getActivityType(), e);
            saga.compensate();
            // Rethrow or return status depending on whether you want the UI to show Failed vs Completed
            throw e;
        }
    }
}
```

---

### 6. REST Controller (Asynchronous Trigger)
Use `WorkflowClient.start(...)` so the HTTP request returns `202 Accepted` immediately while Temporal runs the Saga in the background.

```java
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final WorkflowClient workflowClient;

    public OrderController(WorkflowClient workflowClient) {
        this.workflowClient = workflowClient;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> placeOrder(@RequestBody OrderRequest order) {
        String workflowId = "order-saga-" + order.orderId();

        OrderSagaWorkflow workflow = workflowClient.newWorkflowStub(
            OrderSagaWorkflow.class,
            WorkflowOptions.newBuilder()
                .setTaskQueue("order-saga-queue")
                .setWorkflowId(workflowId) // Meaningful ID for Temporal UI search!
                .build()
        );

        // Starts asynchronously (non-blocking)
        WorkflowClient.start(workflow::processOrder, order);

        return ResponseEntity.accepted().body(Map.of(
            "orderId", order.orderId(),
            "workflowId", workflowId,
            "status", "PROCESSING"
        ));
    }
}
```

---

### 7. How to Trace Activities in the Temporal UI

When you run Temporal locally (`temporal server start-dev`), open **`http://localhost:8233`**:

1. **Find the Execution by Business ID:**
   Because we set `.setWorkflowId("order-saga-" + order.orderId())`, you can search directly by `order-saga-123` in the Workflows list.
2. **Event History & Timeline View:**
   Click into the workflow to see every step in chronological order:
   * `ActivityTaskScheduled` → shows the **Activity Type** (`ReserveInventory`, `ChargePayment`, `ScheduleShipping`, `RefundPayment`, `ReleaseInventory`) and the exact JSON input payload.
   * `ActivityTaskStarted` → shows which worker picked it up and the attempt number.
   * `ActivityTaskCompleted` / `ActivityTaskFailed` → shows the result, or if it failed, the **exact Java stack trace** and `ApplicationFailure` message (`ShippingValidationError`).
   * **Timeline tab** → gives a Gantt-chart view showing how long each activity took, retries, and when the compensation steps (`CancelShipping` → `RefundPayment` → `ReleaseInventory`) ran.
3. **Correlating Temporal UI with Spring Boot Logs:**
   Add `MDC` fields to your `application.yml` logging pattern:
   ```yaml
   logging:
     pattern:
       console: "%d{HH:mm:ss.SSS} [%thread] %-5level [wf=%X{workflowId} act=%X{activityId} try=%X{attempt}] %logger{36} - %msg%n"
   ```
   Now every Spring Boot log line prints `[wf=order-saga-123 act=17 try=1]`, matching the exact `WorkflowId` and `ActivityId` shown in the Temporal UI Event History.
4. *(Optional)* **Full Distributed Tracing (OpenTelemetry / Jaeger):**
   If your activities call downstream microservices over HTTP/gRPC, add `temporal-opentracing` or OpenTelemetry context propagation in Temporal's `ClientInterceptor` / `WorkerInterceptor` so the trace ID flows from the REST controller → Temporal Workflow → Activity → Downstream Microservice.