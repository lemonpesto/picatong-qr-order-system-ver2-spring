package lemon.qrordersystem.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Absolute quantity; zero removes the item. */
public record UpdateCartItemRequest(@NotNull @PositiveOrZero Integer quantity) {}
