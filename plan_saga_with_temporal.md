implement a saga orchestration of distrubuted transaction with temporal, Spring Boot 4.2 & gradle, Java most recent LTS (25).

Assume three service are Inventory, Payment & Shipment with following actions:

Inventory service: forward action reserveInventory, compensating action releaseInventory
Payment service: forward action chargePayment, compensating action refundPayment
Shipment service: forward action scheduleShipping, compensating action cancelShipping

Each service will have CRUD REST endpoint that orchestrator will use to co-ordinate a transatction. Keep the implementation succint, no unnecessary irrelavant endpoint required.

order-orchestrator service is where a distributed transaction with orchestrator pattern happens. The orchestrator will be based on temporal workflow. Make sure transaction activites are correlated such that activity(activities) success/failure of a distinct workflow can be observed through temporal UI. The orchestrator controller should have following endpoints. the orchestrator should be deployed as a standalone microservice. but should have its own persistence in order_orchestrator database. the orchestrator should be able to handle following scenarios:
1. happy case: inventory reserve + Payment receive + Shipment issue
2. Failure case with compensating actions:  sya Shipment failure


```bash 

a POST endpoint that start the orchestration for each  happy & failure case  
a GET endpoint that check status of a workflow (by workflow id)
a GET endpoint that return state data combinbing data each domain so that before workflow and after workflow state can be observed/understood 



```



Each service will be independant microservice, clean architecture layers(controller, application, infrastructure, domain) but No adapter in-out, No port in-out, No api etc. 

All service implementations contains own gradle buildset. No root gradle project system.

All service will share one postgresql instance but with their own database named after service name (i.e., inventory, payment, shipment, order-orchestrator).
 

To faciliate with smoke testing:

- user docker and docker compose to coordinate running the project services.
- generate a run_saga script (windows + mac/linux) that start all service instance, temporal server, depending database in docker containers etc
- database of each service should be pre-populated with contextual data to track changes of transaction and compensating actions. Do mention record id reference so that developer understand from json structure through the orchestrator's exposed endpoint.
- generate a stop_saga (windows + mac/linux) that stops all services, free the ports and resources for future ops
- generate .http files that has only necessary  initiate an orchestration, check current state of data of each domain service in a bulk json (i.e., {order, balance, shipment}).
- generate a guideline on how to observe workflow data on temporal