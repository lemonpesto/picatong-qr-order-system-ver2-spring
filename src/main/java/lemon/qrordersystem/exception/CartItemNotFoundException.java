package lemon.qrordersystem.exception;

public class CartItemNotFoundException extends BusinessException {
    public CartItemNotFoundException(Long itemId) { super(ErrorCode.NOT_FOUND, "장바구니에 해당 메뉴가 없습니다. itemId=" + itemId); }
}
