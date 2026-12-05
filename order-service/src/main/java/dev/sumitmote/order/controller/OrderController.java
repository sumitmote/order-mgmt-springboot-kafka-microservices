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
        List<CustomerOrder> all = service.findAll();
        if (isAdmin(auth)) {
            return all;
        }
        return all.stream().filter(o -> auth.getName().equals(o.getCustomerName())).toList();
    }

    @GetMapping("/{id}")
    public CustomerOrder get(@PathVariable String id, Authentication auth) {
        CustomerOrder order = service.findById(id);
        requireOwnerOrAdmin(auth, order.getCustomerName());
        return order;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerOrder place(@Valid @RequestBody OrderRequest request, Authentication auth) {
        requireOwnerOrAdmin(auth, request.customerName());
        return service.place(request);
    }

    @PostMapping("/{id}/cancel")
    public CustomerOrder cancel(@PathVariable String id, Authentication auth) {
        CustomerOrder order = service.findById(id);
        requireOwnerOrAdmin(auth, order.getCustomerName());
        return service.cancel(id);
    }

    @GetMapping("/wallet/{customerName}")
    public CustomerWallet getWallet(@PathVariable String customerName, Authentication auth) {
        requireOwnerOrAdmin(auth, customerName);
        return service.getWallet(customerName);
    }

    @GetMapping("/profile/{customerName}")
    public UserProfile getProfile(@PathVariable String customerName, Authentication auth) {
        requireOwnerOrAdmin(auth, customerName);
        return service.getProfile(customerName);
    }

    @PutMapping("/profile/{customerName}")
    public UserProfile updateProfile(@PathVariable String customerName,
                                     @Valid @RequestBody UserProfileRequest request,
                                     Authentication auth) {
        requireOwnerOrAdmin(auth, customerName);
        return service.updateProfile(customerName, request);
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private static void requireOwnerOrAdmin(Authentication auth, String customerName) {
        if (!isAdmin(auth) && !auth.getName().equals(customerName)) {
            throw new AccessDeniedException("You can only access your own orders and profile");
        }
    }
}
