package dev.sumitmote.product.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sumitmote.product.dto.ProductRequest;
import dev.sumitmote.product.entity.Product;
import dev.sumitmote.product.service.ProductService;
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

class ProductControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private StubProductService service;

    static class StubProductService extends ProductService {
        private final Map<Long, Product> db = new HashMap<>();
        private long idGen = 1L;

        StubProductService() {
            super(null, null);
        }

        @Override
        public List<Product> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Product findById(Long id) {
            Product p = db.get(id);
            if (p == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product " + id + " not found");
            }
            return p;
        }

        @Override
        public Product create(ProductRequest request) {
            Product p = new Product(request.name(), request.description(), request.price(), request.icon());
            db.put(idGen++, p);
            return p;
        }

        @Override
        public Product update(Long id, ProductRequest request) {
            Product p = findById(id);
            p.setName(request.name());
            p.setDescription(request.description());
            p.setPrice(request.price());
            p.setIcon(request.icon());
            return p;
        }

        @Override
        public void delete(Long id) {
            findById(id);
            db.remove(id);
        }
    }

    @BeforeEach
    void setUp() {
        service = new StubProductService();
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductController(service)).build();
    }

    @Test
    void listProducts() throws Exception {
        service.create(new ProductRequest("Laptop", "Great laptop", new BigDecimal("999.00"), "💻", 10));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"));
    }

    @Test
    void getProductById() throws Exception {
        service.create(new ProductRequest("Laptop", "Great laptop", new BigDecimal("999.00"), "💻", 10));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop"));
    }

    @Test
    void getProductByIdNotFound() throws Exception {
        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createProduct() throws Exception {
        ProductRequest request = new ProductRequest("Mouse", "Wireless mouse", new BigDecimal("29.99"), "🖱️", 10);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Mouse"));
    }

    @Test
    void updateProduct() throws Exception {
        service.create(new ProductRequest("Mouse", "Wireless mouse", new BigDecimal("29.99"), "🖱️", 10));
        ProductRequest updateRequest = new ProductRequest("Mouse Pro", "Wireless gaming mouse", new BigDecimal("49.99"), "🖱️", null);

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mouse Pro"));
    }

    @Test
    void deleteProduct() throws Exception {
        service.create(new ProductRequest("Mouse", "Wireless mouse", new BigDecimal("29.99"), "🖱️", 10));

        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteProductNotFound() throws Exception {
        mockMvc.perform(delete("/api/products/99"))
                .andExpect(status().isNotFound());
    }
}
