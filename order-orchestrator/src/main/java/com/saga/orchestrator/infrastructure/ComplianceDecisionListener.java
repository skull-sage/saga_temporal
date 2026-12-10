package com.saga.orchestrator.infrastructure;

import com.saga.orchestrator.application.OrderOrchestratorService;
import com.saga.orchestrator.domain.ComplianceDecision;
import com.saga.orchestrator.domain.ComplianceDecisionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ComplianceDecisionListener {

    private static final Logger log = LoggerFactory.getLogger(ComplianceDecisionListener.class);

    public static final String EXCHANGE_NAME = "compliance.exchange";
    public static final String QUEUE_NAME = "compliance.decision.queue";
    public static final String ROUTING_KEY = "compliance.decision";
    public static final String REVIEW_REQUEST_ROUTING_KEY = "compliance.review.request";
    public static final String REVIEW_TIMEOUT_ROUTING_KEY = "compliance.review.timeout";

    private final OrderOrchestratorService orchestratorService;

    public ComplianceDecisionListener(OrderOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @Bean
    public TopicExchange complianceExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue complianceDecisionQueue() {
        return new Queue(QUEUE_NAME, true);
    }

    @Bean
    public Binding complianceDecisionBinding(Queue complianceDecisionQueue, TopicExchange complianceExchange) {
        return BindingBuilder.bind(complianceDecisionQueue).to(complianceExchange).with(ROUTING_KEY);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @RabbitListener(queues = QUEUE_NAME)
    public void onComplianceDecision(ComplianceDecisionEvent event) {
        log.info("Received RabbitMQ compliance decision event order={} wf={} approved={} reviewer={}",
            event.orderId(), event.workflowId(), event.approved(), event.reviewerId());

        orchestratorService.submitComplianceDecision(
            event.workflowId(),
            new ComplianceDecision(event.approved(), event.reviewerId(), event.notes())
        );
    }
}
