package lemon.qrordersystem;

import lemon.qrordersystem.config.SecurityConfig;
import lemon.qrordersystem.controller.user.api.CartApiController;
import lemon.qrordersystem.controller.user.OrderController;
import lemon.qrordersystem.controller.admin.api.AdminOrderApiController;
import lemon.qrordersystem.dto.CartSummaryDto;
import lemon.qrordersystem.dto.OrderItemStateDto;
import lemon.qrordersystem.entity.order.Order;
import lemon.qrordersystem.entity.order.OrderStatus;
import lemon.qrordersystem.exception.ItemSoldOutException;
import lemon.qrordersystem.exception.OrderNotFoundException;
import lemon.qrordersystem.security.CustomUserDetails;
import lemon.qrordersystem.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@WebMvcTest({CartApiController.class, AdminOrderApiController.class, OrderController.class})
@Import(SecurityConfig.class)
class RestApiTests {
    @Autowired MockMvc mvc;
    @MockitoBean CartService carts;
    @MockitoBean OrderService orders;
    @MockitoBean WebSocketService ws;
    private final CustomUserDetails table = new CustomUserDetails(12L, "table-12", "USER", 12);

    @Test void summaryIsJsonAndScopedToAuthenticatedTable() throws Exception {
        when(carts.getCartSummary(12L)).thenReturn(new CartSummaryDto(3, 15000));
        mvc.perform(get("/api/cart").with(user(table)))
            .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.totalQuantity").value(3)).andExpect(jsonPath("$.totalAmount").value(15000));
    }
    @Test void cartAdditionUsesResourceCollection() throws Exception {
        when(carts.getCartSummary(12L)).thenReturn(new CartSummaryDto(2, 10000));
        mvc.perform(post("/api/cart/items").with(user(table)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":7,\"quantity\":2}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(2));
        verify(carts).addItem(12L, 7L, 2);
    }
    @Test void patchSetsAbsoluteQuantityIncludingZero() throws Exception {
        mvc.perform(patch("/api/cart/items/7").with(user(table)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
            .andExpect(status().isOk());
        verify(carts).updateQuantity(12L, 7L, 0);
    }
    @Test void deleteIdentifiesTheItemInPath() throws Exception {
        mvc.perform(delete("/api/cart/items/7").with(user(table)).with(csrf())).andExpect(status().isOk());
        verify(carts).deleteItem(12L, 7L);
    }
    @Test void invalidBodiesAre400AndNeverMutateCart() throws Exception {
        for (String body : new String[]{"{}", "{\"quantity\":-1}", "{\"quantity\":null}", "{broken"}) {
            mvc.perform(patch("/api/cart/items/7").with(user(table)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
        verifyNoInteractions(carts, ws);
    }
    @Test void invalidAdditionIs400() throws Exception {
        mvc.perform(post("/api/cart/items").with(user(table)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":7,\"quantity\":0}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(carts);
    }
    @Test void missingMediaTypeIs415() throws Exception {
        mvc.perform(patch("/api/cart/items/7").with(user(table)).with(csrf()).content("{}"))
            .andExpect(status().isUnsupportedMediaType());
    }
    @Test void anonymousApiRequestsReturn401JsonWithoutRedirect() throws Exception {
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized())
            .andExpect(header().doesNotExist("Location")).andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }
    @Test void authenticatedMutationsRequireCsrf() throws Exception {
        mvc.perform(patch("/api/cart/items/7").with(user(table))
            .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(carts);
    }
    @Test void customerCannotMutateAdministratorResources() throws Exception {
        mvc.perform(patch("/api/admin/orders/1").with(user(table)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(orders);
    }
    @Test void adminItemPatchReturnsActualState() throws Exception {
        when(orders.updateItemState(1L, 3L, true, null)).thenReturn(new OrderItemStateDto(1L, 3L, true, false));
        mvc.perform(patch("/api/admin/orders/1/items/3").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"cooked\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.cooked").value(true));
    }
    @Test void adminPatchRequiresAStateField() throws Exception {
        mvc.perform(patch("/api/admin/orders/1/items/3").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(orders);
    }
    @Test void adminStatusPatchReturnsNewStatus() throws Exception {
        when(orders.updateStatus(1L, OrderStatus.SERVING)).thenReturn(OrderStatus.SERVING);
        mvc.perform(patch("/api/admin/orders/1").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SERVING\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SERVING"));
    }
    @Test void missingAdminOrderAndConflictingTransitionAreJson() throws Exception {
        when(orders.updateStatus(1L, OrderStatus.SERVING)).thenThrow(new OrderNotFoundException(1L));
        mvc.perform(patch("/api/admin/orders/1").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SERVING\"}"))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        doThrow(new IllegalStateException("conflict")).when(orders).updateStatus(1L, OrderStatus.SERVING);
        mvc.perform(patch("/api/admin/orders/1").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SERVING\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    }
    @Test void soldOutCartAdditionIs409() throws Exception {
        doThrow(new ItemSoldOutException(7L)).when(carts).addItem(12L, 7L, 2);
        mvc.perform(post("/api/cart/items").with(user(table)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":7,\"quantity\":2}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    }
    @Test void orderCreationIsPostAndRedirectsWith303() throws Exception {
        when(orders.getOrCreatePaymentPendingOrder(eq(12L), anyString())).thenReturn(Order.builder().id(42L).build());
        mvc.perform(post("/orders").with(user(table)).with(csrf()))
            .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/payments/42"));
        verify(orders).getOrCreatePaymentPendingOrder(eq(12L), anyString());
    }
    @Test void getNeverCreatesAnOrder() throws Exception {
        mvc.perform(get("/orders/create").with(user(table))).andExpect(status().isNotFound());
        verifyNoInteractions(orders);
    }
}
