package dev.sumitmote.inventory.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sumitmote.inventory.dto.InventoryRequest;
import dev.sumitmote.inventory.dto.QuantityRequest;
import dev.sumitmote.inventory.entity.InventoryItem;
import dev.sumitmote.inventory.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventoryControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private StubInventoryService service;

    static class StubInventoryService extends InventoryService {
        private final Map<Long, InventoryItem> db = new HashMap<>();

        StubInventoryService() {
            super(null, null);
        }

        @Override
        public List<InventoryItem> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public InventoryItem findByProductId(Long productId) {
            InventoryItem item = db.get(productId);
            if (item == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No inventory for product " + productId);
            }
            return item;
        }

        @Override
        public InventoryItem create(InventoryRequest request) {
            if (db.containsKey(request.productId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Inventory for product " + request.productId() + " already exists");
            }
            InventoryItem item = new InventoryItem(request.productId(), request.productName(), request.quantity());
            db.put(request.productId(), item);
            return item;
        }

        @Override
        public InventoryItem update(Long productId, QuantityRequest request) {
            InventoryItem item = findByProductId(productId);
            if (request.quantity() != null) {
                item.setQuantity(request.quantity());
            }
            if (request.productName() != null && !request.productName().isBlank()) {
                item.setProductName(request.productName());
            }
            return item;
        }

        @Override
        public void delete(Long productId) {
            findByProductId(productId);
            db.remove(productId);
        }
    }

    @BeforeEach
    void setUp() {
        service = new StubInventoryService();
        mockMvc = MockMvcBuilders.standaloneSetup(new InventoryController(service)).build();
    }

    @Test
    void listInventory() throws Exception {
        service.create(new InventoryRequest(1L, "Laptop", 10));

        mockMvc.perform(get("/api/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(1))
                .andExpect(jsonPath("$[0].quantity").value(10));
    }

    @Test
    void getInventoryByProductId() throws Exception {
        service.create(new InventoryRequest(1L, "Laptop", 10));

        mockMvc.perform(get("/api/inventory/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(1))
                .andExpect(jsonPath("$.quantity").value(10));
    }

    @Test
    void getInventoryByProductIdNotFound() throws Exception {
        mockMvc.perform(get("/api/inventory/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createInventory() throws Exception {
        InventoryRequest request = new InventoryRequest(100L, "Monitor", 15);

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(100))
                .andExpect(jsonPath("$.productName").value("Monitor"))
                .andExpect(jsonPath("$.quantity").value(15));
    }

    @Test
    void createInventoryConflict() throws Exception {
        service.create(new InventoryRequest(1L, "Laptop", 10));
        InventoryRequest request = new InventoryRequest(1L, "Laptop", 10);

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateInventory() throws Exception {
        service.create(new InventoryRequest(1L, "Laptop", 10));
        QuantityRequest request = new QuantityRequest(25, "Laptop Pro");

        mockMvc.perform(put("/api/inventory/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(25))
                .andExpect(jsonPath("$.productName").value("Laptop Pro"));
    }

    @Test
    void deleteInventory() throws Exception {
        service.create(new InventoryRequest(1L, "Laptop", 10));

        mockMvc.perform(delete("/api/inventory/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/inventory/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteInventoryNotFound() throws Exception {
        mockMvc.perform(delete("/api/inventory/99"))
                .andExpect(status().isNotFound());
    }
}
