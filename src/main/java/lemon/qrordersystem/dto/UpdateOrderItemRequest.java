package lemon.qrordersystem.dto;

import jakarta.validation.constraints.AssertTrue;

/** Sets one or both absolute progress flags. */
public record UpdateOrderItemRequest(Boolean cooked, Boolean served) {
    @AssertTrue(message = "cooked 또는 served 중 하나 이상을 지정해야 합니다.")
    public boolean isStateSpecified() { return cooked != null || served != null; }
}
