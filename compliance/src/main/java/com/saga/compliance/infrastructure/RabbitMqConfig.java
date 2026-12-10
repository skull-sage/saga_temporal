package com.saga.compliance.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE_NAME = "compliance.exchange";
    public static final String DECISION_ROUTING_KEY = "compliance.decision";
    public static final String REVIEW_REQUEST_QUEUE = "compliance.review.request.queue";
    public static final String REVIEW_REQUEST_ROUTING_KEY = "compliance.review.request";
    public static final String REVIEW_TIMEOUT_QUEUE = "compliance.review.timeout.queue";
    public static final String REVIEW_TIMEOUT_ROUTING_KEY = "compliance.review.timeout";

    @Bean
    public TopicExchange complianceExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue complianceReviewRequestQueue() {
        return new Queue(REVIEW_REQUEST_QUEUE, true);
    }

    @Bean
    public Binding complianceReviewRequestBinding(Queue complianceReviewRequestQueue, TopicExchange complianceExchange) {
        return BindingBuilder.bind(complianceReviewRequestQueue).to(complianceExchange).with(REVIEW_REQUEST_ROUTING_KEY);
    }

    @Bean
    public Queue complianceReviewTimeoutQueue() {
        return new Queue(REVIEW_TIMEOUT_QUEUE, true);
    }

    @Bean
    public Binding complianceReviewTimeoutBinding(Queue complianceReviewTimeoutQueue, TopicExchange complianceExchange) {
        return BindingBuilder.bind(complianceReviewTimeoutQueue).to(complianceExchange).with(REVIEW_TIMEOUT_ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
