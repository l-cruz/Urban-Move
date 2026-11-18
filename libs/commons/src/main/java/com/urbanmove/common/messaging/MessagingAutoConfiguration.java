package com.urbanmove.common.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mensajería común: exchange de eventos, dead-letter exchange, conversión JSON, publicador de eventos y
 * (si el servicio tiene base de datos) el consumidor idempotente.
 */
@AutoConfiguration(after = {RabbitAutoConfiguration.class, JdbcTemplateAutoConfiguration.class,
        TransactionAutoConfiguration.class})
@ConditionalOnClass(RabbitTemplate.class)
public class MessagingAutoConfiguration {

    @Bean
    Declarables urbanmoveExchanges() {
        return new Declarables(
                new TopicExchange(EventQueues.EVENTS_EXCHANGE, true, false),
                new TopicExchange(EventQueues.DEAD_LETTER_EXCHANGE, true, false));
    }

    /** Los eventos viajan como JSON (contrato en docs/events), no como objetos serializados de Java. */
    @Bean
    @ConditionalOnMissingBean(MessageConverter.class)
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    @ConditionalOnMissingBean
    DomainEventPublisher domainEventPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectProvider<MeterRegistry> metrics,
            @Value("${urbanmove.messaging.exchange:urbanmove.events}") String exchange,
            @Value("${urbanmove.messaging.source}") String source) {
        return new DomainEventPublisher(rabbitTemplate, metrics.getIfAvailable(), exchange, source);
    }

    /** Solo en servicios con base de datos relacional (la idempotencia se guarda en su propia base). */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(JdbcTemplate.class)
    static class ConsumerConfiguration {

        @Bean
        @ConditionalOnMissingBean
        ProcessedEvents processedEvents(JdbcTemplate jdbcTemplate) {
            return new ProcessedEvents(jdbcTemplate);
        }

        @Bean
        @ConditionalOnMissingBean
        EventConsumer eventConsumer(ProcessedEvents processedEvents, PlatformTransactionManager transactionManager,
                                    ObjectProvider<MeterRegistry> metrics) {
            return new EventConsumer(processedEvents, new TransactionTemplate(transactionManager),
                    metrics.getIfAvailable());
        }
    }
}
