package lemon.qrordersystem.dto;

import jakarta.validation.constraints.NotNull;
import lemon.qrordersystem.entity.order.OrderStatus;

public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {}
