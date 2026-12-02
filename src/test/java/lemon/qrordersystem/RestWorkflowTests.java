package lemon.qrordersystem;

import lemon.qrordersystem.entity.item.*;
import lemon.qrordersystem.entity.table.TableEntity;
import lemon.qrordersystem.entity.order.*;
import lemon.qrordersystem.repository.*;
import lemon.qrordersystem.security.CustomUserDetails;
import lemon.qrordersystem.service.CartService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.annotation.DirtiesContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RestWorkflowTests {
    @Autowired MockMvc mvc;
    @Autowired TableRepository tables;
    @Autowired CategoryRepository categories;
    @Autowired ItemRepository items;
    @Autowired OrderRepository orders;
    @Autowired CartRepository carts;
    @Autowired CartService cartService;

    @Test void realOrderCanMoveFromCartToPaymentCookingAndServing() throws Exception {
        var table = tables.save(TableEntity.builder().tableNum(901).accessKey("workflow-test").build());
        var category = categories.save(Category.builder().name("workflow").displayOrder(1).build());
        var item = items.save(Item.builder().name("menu").category(category).price(5000).build());
        var principal = new CustomUserDetails(table.getId(), "table-901", "USER", 901);
        mvc.perform(get("/cart").with(user(principal))).andExpect(status().isOk());
        assertEquals(0, carts.count(), "Rendering an empty cart must not persist a cart");
        mvc.perform(get("/items").with(user(principal))).andExpect(status().isOk());
        mvc.perform(post("/api/cart/items").with(user(principal)).with(csrf())
            .contentType("application/json").content("{\"itemId\":" + item.getId() + ",\"quantity\":2}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalAmount").value(10000));
        mvc.perform(get("/cart").with(user(principal))).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("action=\"/orders\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
        var creation = mvc.perform(post("/orders").with(user(principal)).with(csrf()))
            .andExpect(status().isSeeOther()).andReturn();
        String location = creation.getResponse().getHeader("Location");
        Long orderId = Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
        mvc.perform(get(location).with(user(principal))).andExpect(status().isOk());
        mvc.perform(post("/payments/" + orderId + "/confirm").with(user(principal)).with(csrf()))
            .andExpect(status().is3xxRedirection());
        for (String page : new String[]{"/admin/orders/hall", "/admin/orders/hall/serve", "/admin/kitchen/orders"}) {
            mvc.perform(get(page).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        }
        patchStatus(orderId, "COOKING");
        mvc.perform(get("/admin/orders/hall/serve").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/kitchen/orders").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        Long orderItemId = orderItems.findAll().stream().filter(oi -> oi.getOrder().getId().equals(orderId)).findFirst().orElseThrow().getId();
        patchItem(orderId, orderItemId, "{\"cooked\":true}");
        patchStatus(orderId, "SERVING");
        patchItem(orderId, orderItemId, "{\"served\":true}");
        patchStatus(orderId, "COMPLETED");
        patchStatus(orderId, "COMPLETED");
        assertEquals(OrderStatus.COMPLETED, orders.findById(orderId).orElseThrow().getStatus());
    }
    @Autowired OrderItemRepository orderItems;

    private void patchStatus(Long orderId, String state) throws Exception {
        mvc.perform(patch("/api/admin/orders/" + orderId).with(user("admin").roles("ADMIN")).with(csrf())
            .contentType("application/json").content("{\"status\":\"" + state + "\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(state));
    }
    private void patchItem(Long orderId, Long itemId, String body) throws Exception {
        mvc.perform(patch("/api/admin/orders/" + orderId + "/items/" + itemId)
            .with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isOk());
    }
}
