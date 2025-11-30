package com.ecommerce.inventory.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String INVENTORY_RESERVE_QUEUE = "inventory.reserve.queue";
    public static final String INVENTORY_RESERVE_EXCHANGE = "inventory.reserve.exchange";
    public static final String INVENTORY_RESERVE_ROUTING_KEY = "inventory.reserve";

    public static final String INVENTORY_REDUCE_QUEUE = "inventory.reduce.queue";
    public static final String INVENTORY_REDUCE_EXCHANGE = "inventory.reduce.exchange";
    public static final String INVENTORY_REDUCE_ROUTING_KEY = "inventory.reduce";

    public static final String INVENTORY_RELEASE_QUEUE = "inventory.release.queue";
    public static final String INVENTORY_RELEASE_EXCHANGE = "inventory.release.exchange";
    public static final String INVENTORY_RELEASE_ROUTING_KEY = "inventory.release";

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        return factory;
    }

    // Inventory Reserve Queue
    @Bean
    public Queue inventoryReserveQueue() {
        return QueueBuilder.durable(INVENTORY_RESERVE_QUEUE).build();
    }

    @Bean
    public DirectExchange inventoryReserveExchange() {
        return new DirectExchange(INVENTORY_RESERVE_EXCHANGE);
    }

    @Bean
    public Binding inventoryReserveBinding() {
        return BindingBuilder
            .bind(inventoryReserveQueue())
            .to(inventoryReserveExchange())
            .with(INVENTORY_RESERVE_ROUTING_KEY);
    }

    // Inventory Reduce Queue
    @Bean
    public Queue inventoryReduceQueue() {
        return QueueBuilder.durable(INVENTORY_REDUCE_QUEUE).build();
    }

    @Bean
    public DirectExchange inventoryReduceExchange() {
        return new DirectExchange(INVENTORY_REDUCE_EXCHANGE);
    }

    @Bean
    public Binding inventoryReduceBinding() {
        return BindingBuilder
            .bind(inventoryReduceQueue())
            .to(inventoryReduceExchange())
            .with(INVENTORY_REDUCE_ROUTING_KEY);
    }

    // Inventory Release Queue
    @Bean
    public Queue inventoryReleaseQueue() {
        return QueueBuilder.durable(INVENTORY_RELEASE_QUEUE).build();
    }

    @Bean
    public DirectExchange inventoryReleaseExchange() {
        return new DirectExchange(INVENTORY_RELEASE_EXCHANGE);
    }

    @Bean
    public Binding inventoryReleaseBinding() {
        return BindingBuilder
            .bind(inventoryReleaseQueue())
            .to(inventoryReleaseExchange())
            .with(INVENTORY_RELEASE_ROUTING_KEY);
    }
}

