package dev.sumitmote.order.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sumitmote.order.dto.OrderRequest;
import dev.sumitmote.order.dto.UserProfileRequest;
import dev.sumitmote.order.entity.CustomerOrder;
import dev.sumitmote.order.entity.CustomerWallet;
import dev.sumitmote.order.entity.OrderLine;
import dev.sumitmote.order.entity.UserProfile;
import dev.sumitmote.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private StubOrderService service;

    /** The controller now requires an authenticated caller; standalone MockMvc has no
     *  security filter chain, so each request supplies this principal directly. */
    private static Authentication customer(String name) {
        return new UsernamePasswordAuthenticationToken(
                name, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
    }

    static class StubOrderService extends OrderService {
        private final Map<String, CustomerOrder> orders = new HashMap<>();
        private final Map<String, CustomerWallet> wallets = new HashMap<>();
        private final Map<String, UserProfile> profiles = new HashMap<>();

        StubOrderService() {
            super(null, null, null, null, null, null);
        }

        @Override
        public List<CustomerOrder> findAll() {
            return new ArrayList<>(orders.values());
        }

        @Override
        public CustomerOrder findById(String id) {
            CustomerOrder o = orders.get(id);
            if (o == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order " + id + " not found");
            }
            return o;
        }

        @Override
        public CustomerWallet getWallet(String customerName) {
            return wallets.computeIfAbsent(customerName, name -> new CustomerWallet(name, new BigDecimal("2000.00")));
        }

        @Override
        public UserProfile getProfile(String customerName) {
            return profiles.computeIfAbsent(customerName, name ->
                    new UserProfile(name, name.toLowerCase() + "@example.com", "+91 9876543210", "42 Tech St, Pune", ""));
        }

        @Override
        public UserProfile updateProfile(String customerName, UserProfileRequest request) {
            UserProfile profile = getProfile(customerName);
            if (request.email() != null) profile.setEmail(request.email());
            if (request.mobile() != null) profile.setMobile(request.mobile());
            if (request.address() != null) profile.setAddress(request.address());
            if (request.profilePicture() != null) profile.setProfilePicture(request.profilePicture());
            return profile;
        }

        @Override
        public CustomerOrder place(OrderRequest request) {
            CustomerWallet wallet = getWallet(request.customerName());
            BigDecimal total = BigDecimal.valueOf(100.00);
            if (wallet.getBalance().compareTo(total) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Insufficient wallet balance");
            }
            wallet.setBalance(wallet.getBalance().subtract(total));
            CustomerOrder order = new CustomerOrder("ORD-12345678", request.customerName(), total,
                    List.of(new OrderLine(1L, "Widget", total, 1)));
            orders.put(order.getId(), order);
            return order;
        }

        @Override
        public CustomerOrder cancel(String orderId) {
            CustomerOrder order = findById(orderId);
            if (CustomerOrder.CANCELLED.equals(order.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order already cancelled");
            }
            order.updateStatus(CustomerOrder.CANCELLED, "Cancelled by user");
            CustomerWallet wallet = getWallet(order.getCustomerName());
            wallet.setBalance(wallet.getBalance().add(order.getTotalAmount()));
            return order;
        }
    }

    @BeforeEach
    void setUp() {
        service = new StubOrderService();
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(service)).build();
    }

    @Test
    void getWalletReturnsDefaultBalance() throws Exception {
        mockMvc.perform(get("/api/orders/wallet/Sumit").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Sumit"))
                .andExpect(jsonPath("$.balance").value(2000.00));
    }

    @Test
    void placeOrderDeductsWallet() throws Exception {
        OrderRequest request = new OrderRequest("Sumit", List.of(new OrderRequest.Item(1L, 1)));

        mockMvc.perform(post("/api/orders").principal(customer("Sumit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("ORD-12345678"))
                .andExpect(jsonPath("$.status").value("PLACED"));

        mockMvc.perform(get("/api/orders/wallet/Sumit").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1900.00));
    }

    @Test
    void cancelOrderRefundsWallet() throws Exception {
        OrderRequest request = new OrderRequest("Sumit", List.of(new OrderRequest.Item(1L, 1)));
        service.place(request);

        mockMvc.perform(post("/api/orders/ORD-12345678/cancel").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Refunded back to 2000.00
        mockMvc.perform(get("/api/orders/wallet/Sumit").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(2000.00));
    }

    @Test
    void cancelOrderAlreadyCancelledThrowsBadRequest() throws Exception {
        OrderRequest request = new OrderRequest("Sumit", List.of(new OrderRequest.Item(1L, 1)));
        service.place(request);
        service.cancel("ORD-12345678");

        mockMvc.perform(post("/api/orders/ORD-12345678/cancel").principal(customer("Sumit")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listOrders() throws Exception {
        OrderRequest request = new OrderRequest("Sumit", List.of(new OrderRequest.Item(1L, 1)));
        service.place(request);

        mockMvc.perform(get("/api/orders").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ORD-12345678"));
    }

    @Test
    void getProfileReturnsDefaultProfile() throws Exception {
        mockMvc.perform(get("/api/orders/profile/Sumit").principal(customer("Sumit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Sumit"))
                .andExpect(jsonPath("$.email").value("sumit@example.com"))
                .andExpect(jsonPath("$.mobile").value("+91 9876543210"));
    }

    @Test
    void updateProfileModifiesFields() throws Exception {
        UserProfileRequest request = new UserProfileRequest("newsumit@example.com", "+91 9999988888", "100 New St, Mumbai", "data:image/png;base64,abc");

        mockMvc.perform(put("/api/orders/profile/Sumit").principal(customer("Sumit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Sumit"))
                .andExpect(jsonPath("$.email").value("newsumit@example.com"))
                .andExpect(jsonPath("$.mobile").value("+91 9999988888"))
                .andExpect(jsonPath("$.address").value("100 New St, Mumbai"));
    }
}
