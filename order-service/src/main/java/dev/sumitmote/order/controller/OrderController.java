package dev.sumitmote.order.controller;

import java.util.List;

import dev.sumitmote.order.dto.OrderRequest;
import dev.sumitmote.order.dto.UserProfileRequest;
import dev.sumitmote.order.entity.CustomerOrder;
import dev.sumitmote.order.entity.CustomerWallet;
import dev.sumitmote.order.entity.UserProfile;
import dev.sumitmote.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customers act only on their own customer name (the JWT subject). Admins can act on any customer.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    public List<CustomerOrder> list(Authentication auth) {
        // List all orders for admin or current customer's orders only
        if (auth == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        List<CustomerOrder> all = service.findAll();
        if (isAdmin(auth)) {
            return all;
        }
        return all.stream().filter(o -> auth.getName().equals(o.getCustomerName())).toList();
    }

    @GetMapping("/{id}")
    public CustomerOrder get(@PathVariable String id, Authentication auth) {
        // Retrieve order with owner or admin access check
        if (id == null || id.isBlank() || auth == null) {
            throw new AccessDeniedException("Order ID and authentication are required");
        }
        CustomerOrder order = service.findById(id);
        if (order == null) {
            throw new IllegalArgumentException("Order not found");
        }
        requireOwnerOrAdmin(auth, order.getCustomerName());
        return order;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerOrder place(@Valid @RequestBody OrderRequest request, Authentication auth) {
        // Place new order after verifying customer authorization
        if (request == null || auth == null) {
            throw new AccessDeniedException("Order request and authentication are required");
        }
        requireOwnerOrAdmin(auth, request.customerName());
        return service.place(request);
    }

    @PostMapping("/{id}/cancel")
    public CustomerOrder cancel(@PathVariable String id, Authentication auth) {
        // Cancel existing order with owner or admin authorization
        if (id == null || id.isBlank() || auth == null) {
            throw new AccessDeniedException("Order ID and authentication are required");
        }
        CustomerOrder order = service.findById(id);
        if (order == null) {
            throw new IllegalArgumentException("Order not found");
        }
        requireOwnerOrAdmin(auth, order.getCustomerName());
        return service.cancel(id);
    }

    @GetMapping("/wallet/{customerName}")
    public CustomerWallet getWallet(@PathVariable String customerName, Authentication auth) {
        // Get customer wallet balance with access control
        if (customerName == null || customerName.isBlank() || auth == null) {
            throw new AccessDeniedException("Customer name and authentication are required");
        }
        requireOwnerOrAdmin(auth, customerName);
        return service.getWallet(customerName);
    }

    @GetMapping("/profile/{customerName}")
    public UserProfile getProfile(@PathVariable String customerName, Authentication auth) {
        // Retrieve customer profile with access control
        if (customerName == null || customerName.isBlank() || auth == null) {
            throw new AccessDeniedException("Customer name and authentication are required");
        }
        requireOwnerOrAdmin(auth, customerName);
        return service.getProfile(customerName);
    }

    @PutMapping("/profile/{customerName}")
    public UserProfile updateProfile(@PathVariable String customerName,
                                     @Valid @RequestBody UserProfileRequest request,
                                     Authentication auth) {
        // Update customer profile with access and null checks
        if (customerName == null || customerName.isBlank() || auth == null) {
            throw new AccessDeniedException("Customer name and authentication are required");
        }
        requireOwnerOrAdmin(auth, customerName);
        return service.updateProfile(customerName, request);
    }

    private static boolean isAdmin(Authentication auth) {
        // Check if user has admin role
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private static void requireOwnerOrAdmin(Authentication auth, String customerName) {
        // Enforce access control: only owner or admin can access
        if (auth == null || (!isAdmin(auth) && !auth.getName().equals(customerName))) {
            throw new AccessDeniedException("You can only access your own orders and profile");
        }
    }
}
