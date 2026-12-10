# Observing Saga Workflows in the Temporal UI

## 1. Seeded Reference Data
Each microservice starts with pre-populated contextual records so you can track state changes before and after a Saga runs via `GET http://localhost:8080/orders/state`:

| Domain | Table / Field | Seeded Record IDs | Initial Values |
| :--- | :--- | :--- | :--- |
| **Inventory** | `inventory_items.itemId` | `ITEM-LAPTOP-001` | `availableQuantity: 10`, `reservedQuantity: 0` |
| **Inventory** | `inventory_items.itemId` | `ITEM-PHONE-002` | `availableQuantity: 25`, `reservedQuantity: 0` |
| **Payment** | `payment_accounts.customerId` | `CUST-1001` | `Alice Rahman`, `balance: 5000.00` |
| **Payment** | `payment_accounts.customerId` | `CUST-1002` | `Bob Karim`, `balance: 2000.00` |
| **Shipment** | `shipments.orderId` | `ORD-SEED-000` | `status: SCHEDULED`, `Dhaka, Bangladesh` |
| **Order Orchestrator** | `orders.orderId` | `ORD-SEED-000` | `workflowId: order-saga-ORD-SEED-000`, `status: COMPLETED` |

---

## 2. Opening Temporal UI
After running `./run_saga.sh` (or `run_saga.bat`), open:
- **Temporal UI:** `http://localhost:8233`

---

## 3. Finding a Workflow by Business ID
`order-orchestrator` assigns deterministic workflow IDs:
- Regular happy case (`POST /place-order/regular`): `order-saga-ORD-HAPPY-001`
- Regular failure/compensation case (`POST /place-order/regular`): `order-saga-ORD-FAIL-001`
- Compliance approved case (`POST /place-order/compliance`): `compliance-order-saga-ORD-COMP-APP-001`
- Compliance rejected case (`POST /place-order/compliance`): `compliance-order-saga-ORD-COMP-REJ-001`

In the Temporal UI **Workflows** list, filter or search by `WorkflowId`.

---

## 4. Inspecting Activity Execution, Signals & Compensation Order
Click a workflow execution to view its **Event History** and **Timeline**:

### Regular Happy Case (`order-saga-ORD-HAPPY-001`)
1. Status shows **Completed**.
2. Activities execute in sequence:
   - `ReserveInventory` → `Completed`
   - `ChargePayment` → `Completed`
   - `ScheduleShipping` → `Completed`
   - `MarkOrderCompleted` → `Completed`
3. Click any `ActivityTaskScheduled` event to inspect the JSON input (`OrderRequest`), and `ActivityTaskCompleted` to confirm completion.

### Regular Failure Case (`order-saga-ORD-FAIL-001`)
1. Status shows **Failed** (the workflow rethrows `ActivityFailure` after compensating so failures are immediately visible in Temporal UI).
2. In **Event History** / **Timeline**, observe:
   - `ReserveInventory` → `Completed`
   - `ChargePayment` → `Completed`
   - `ScheduleShipping` → `Failed` (`ApplicationFailure` with type `BusinessValidationError` and message `Shipping validation failed...`)
   - Reverse-order compensations triggered by `io.temporal.workflow.Saga`:
     1. `CancelShipping` → `Completed` (safe no-op because no shipment was persisted)
     2. `RefundPayment` → `Completed` (refunds `900.00` back to `CUST-1002`, transaction marked `REFUNDED`)
     3. `ReleaseInventory` → `Completed` (restores `3` units of `ITEM-PHONE-002`, reservation marked `RELEASED`)
     4. `MarkOrderCompensated` → `Completed` (updates `orders` row in `order-orchestrator` DB to `COMPENSATED`)

### Compliance Human-in-the-Loop Cases (`compliance-order-saga-*`)
1. `CreateComplianceReview` publishes a `ComplianceReviewRequestEvent` to RabbitMQ (`compliance.exchange` → `compliance.review.request.queue`), which the `compliance` service consumes and persists.
2. While paused at `Workflow.await(...)`, Temporal UI shows the workflow as **Running** with `ReserveInventory` and `CreateComplianceReview` completed and a pending `Timer` (48-hour timeout).
3. When the compliance officer submits a decision via `POST http://localhost:8084/compliance/reviews/{orderId}/decision`:
   - `compliance` service persists the decision, publishes `ComplianceDecisionEvent` to RabbitMQ (`compliance.exchange` → `compliance.decision.queue`), and `order-orchestrator` relays it as a Temporal Signal.
   - Event History records **`WorkflowExecutionSignaled`** (`SubmitComplianceDecision`) with the `ComplianceDecision` JSON payload (`approved`, `reviewerId`, `notes`).
   - **If Approved**: `ChargePayment` → `ScheduleShipping` → `MarkOrderCompleted` → **Completed**.
   - **If Rejected (or 48h Timed Out)**: `ReleaseInventory` (via `saga.compensate()`) → `MarkOrderCompensated` → **Completed** (`REJECTED` / `TIMED_OUT`).

---

## 5. Correlating Temporal UI with Spring Boot Logs
`OrderActivitiesImpl` and `ComplianceActivitiesImpl` bind Temporal's `workflowId`, `activityId`, and `attempt` into SLF4J `MDC`. View the orchestrator logs:
```bash
tail -f logs/order-orchestrator.log
```
You can also inspect RabbitMQ exchanges/queues at `http://localhost:15672` (`guest` / `guest`).
Each activity log line prints:
```text
14:20:05.123 [...] INFO [wf=order-saga-ORD-FAIL-001 act=17 try=1] ... - Charging payment customer=CUST-1002 amount=900.00
```
The `wf` and `act` values match the exact `WorkflowId` and `ActivityId` shown in the Temporal UI Event History.
