package com.dukaandost.order;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs against the seeded compose Postgres (Flyway V2 seed data).
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsSeededOrderWithCustomerAndProduct() throws Exception {
        mockMvc.perform(get("/api/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.quantity").value(1))
                .andExpect(jsonPath("$.amount").value(2499.00))
                .andExpect(jsonPath("$.customer.name").value("Aarav Sharma"))
                .andExpect(jsonPath("$.product.sku").value("DD-SNK-002"))
                // DTO must not leak customer contact details
                .andExpect(jsonPath("$.customer.email").doesNotExist());
    }

    @Test
    void returns404ForUnknownOrder() throws Exception {
        mockMvc.perform(get("/api/orders/9999"))
                .andExpect(status().isNotFound());
    }
}
