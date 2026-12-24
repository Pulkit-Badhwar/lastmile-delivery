package com.quickdrop.delivery;

import com.quickdrop.delivery.dto.AddressRequest;
import com.quickdrop.delivery.dto.CreateOrderRequest;
import com.quickdrop.delivery.dto.DeliveryWindowRequest;
import com.quickdrop.delivery.order.DeliveryOrder;
import com.quickdrop.delivery.repo.OrderRepository;
import com.quickdrop.delivery.repo.OutboxMessageRepository;
import com.quickdrop.delivery.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.config.JmsListenerEndpointRegistry;
import org.springframework.jms.listener.AbstractMessageListenerContainer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class DeliveryApplicationTests {
    @Autowired
    private JmsListenerEndpointRegistry listeners;
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private OutboxMessageRepository outbox;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void contextLoadsWithTestProfile() {
    }

    @Test
    void resultListenerUsesTransactedSession() {
        var container = assertInstanceOf(AbstractMessageListenerContainer.class,
                listeners.getListenerContainers().iterator().next());
        assertTrue(container.isSessionTransacted());
    }

    @Test
    void orderAndOutgoingMessageRollBackTogether() {
        var request = new CreateOrderRequest(BigDecimal.ONE,
                new AddressRequest("Bob", "9876500002", "5 Marine Dr", "411001"),
                new DeliveryWindowRequest(LocalDate.now().plusDays(1), DeliveryOrder.Slot.MORNING));
        var transaction = new TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            orderService.create(request, null);
            throw new IllegalStateException("force transaction rollback");
        }));

        assertEquals(0, orders.count());
        assertEquals(0, outbox.count());
    }
}
