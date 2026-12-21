package com.example.rider_service.config;

import com.example.rider_service.dto.AssignmentRequested;
import com.example.rider_service.dto.AssignmentResult;
import com.example.rider_service.dto.OrderClosed;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.support.converter.JacksonJsonMessageConverter;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;

import java.util.Map;

@Configuration
public class JmsConfig {

    @Bean
    public MessageConverter jmsMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setTargetType(MessageType.TEXT);
        converter.setTypeIdPropertyName("_type");
        converter.setTypeIdMappings(Map.of(
                "AssignmentRequested", AssignmentRequested.class,
                "AssignmentResult", AssignmentResult.class,
                "OrderClosed", OrderClosed.class));
        return converter;
    }
}
