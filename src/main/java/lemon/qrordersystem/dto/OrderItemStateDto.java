package lemon.qrordersystem.dto;

public record OrderItemStateDto(Long orderId, Long orderItemId, Boolean cooked, Boolean served) {}
