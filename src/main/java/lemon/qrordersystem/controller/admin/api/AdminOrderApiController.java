package lemon.qrordersystem.controller.admin.api;

import jakarta.validation.Valid;
import lemon.qrordersystem.dto.*;
import lemon.qrordersystem.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/admin/orders", produces = "application/json")
public class AdminOrderApiController {
    private final OrderService orderService;

    @PatchMapping(value = "/{orderId}", consumes = "application/json")
    public Map<String, Object> updateStatus(@PathVariable Long orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return Map.of("orderId", orderId, "status", orderService.updateStatus(orderId, request.status()));
    }

    @PatchMapping(value = "/{orderId}/items/{orderItemId}", consumes = "application/json")
    public OrderItemStateDto updateItem(@PathVariable Long orderId, @PathVariable Long orderItemId,
            @Valid @RequestBody UpdateOrderItemRequest request) {
        return orderService.updateItemState(orderId, orderItemId, request.cooked(), request.served());
    }
}
