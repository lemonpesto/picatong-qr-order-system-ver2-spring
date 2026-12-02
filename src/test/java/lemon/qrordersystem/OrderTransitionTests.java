package lemon.qrordersystem;

import lemon.qrordersystem.entity.order.*;
import lemon.qrordersystem.repository.OrderRepository;
import lemon.qrordersystem.repository.OrderItemRepository;
import lemon.qrordersystem.service.*;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderTransitionTests {
    @Test void confirmationAcceptsBothPendingStatesAndRejectsOtherStates() {
        for (OrderStatus initial : OrderStatus.values()) {
            Order order = Order.builder().status(initial).build();
            if (initial == OrderStatus.PAYMENT_PENDING || initial == OrderStatus.PAYMENT_CONFIRM_WAITING) {
                order.confirmPayment();
                assertEquals(OrderStatus.COOKING, order.getStatus());
                assertNotNull(order.getConfirmedAt());
            } else assertThrows(IllegalStateException.class, order::confirmPayment);
        }
    }
    @Test void repeatingCompletedStatusDoesNotRepeatSideEffects() {
        OrderRepository repo = mock(OrderRepository.class);
        WebSocketService ws = mock(WebSocketService.class);
        OrderService service = new OrderService(repo, mock(OrderItemRepository.class), mock(CartService.class), ws);
        when(repo.findById(1L)).thenReturn(Optional.of(Order.builder().status(OrderStatus.COMPLETED).build()));
        assertEquals(OrderStatus.COMPLETED, service.updateStatus(1L, OrderStatus.COMPLETED));
        verifyNoInteractions(ws);
    }
    @Test void impossibleCookingCompletionDoesNotPretendToSucceed() {
        OrderRepository repo = mock(OrderRepository.class);
        WebSocketService ws = mock(WebSocketService.class);
        OrderService service = new OrderService(repo, mock(OrderItemRepository.class), mock(CartService.class), ws);
        when(repo.findById(1L)).thenReturn(Optional.of(Order.builder().status(OrderStatus.PAYMENT_PENDING).build()));
        assertThrows(IllegalStateException.class, () -> service.updateStatus(1L, OrderStatus.SERVING));
        verifyNoInteractions(ws);
    }
}
