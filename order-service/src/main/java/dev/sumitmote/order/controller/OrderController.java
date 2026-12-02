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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    public List<CustomerOrder> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public CustomerOrder get(@PathVariable String id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerOrder place(@Valid @RequestBody OrderRequest request) {
        return service.place(request);
    }

    @PostMapping("/{id}/cancel")
    public CustomerOrder cancel(@PathVariable String id) {
        return service.cancel(id);
    }

    @GetMapping("/wallet/{customerName}")
    public CustomerWallet getWallet(@PathVariable String customerName) {
        return service.getWallet(customerName);
    }

    @GetMapping("/profile/{customerName}")
    public UserProfile getProfile(@PathVariable String customerName) {
        return service.getProfile(customerName);
    }

    @PutMapping("/profile/{customerName}")
    public UserProfile updateProfile(@PathVariable String customerName, @Valid @RequestBody UserProfileRequest request) {
        return service.updateProfile(customerName, request);
    }
}
