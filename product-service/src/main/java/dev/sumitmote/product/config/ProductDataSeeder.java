package dev.sumitmote.product.config;

import java.math.BigDecimal;

import dev.sumitmote.product.dto.ProductRequest;
import dev.sumitmote.product.repository.ProductRepository;
import dev.sumitmote.product.service.ProductService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProductDataSeeder {

    @Bean
    public CommandLineRunner seedProducts(ProductRepository repository, ProductService service) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            service.create(new ProductRequest("Laptop", "14-inch ultrabook, 16 GB RAM, 512 GB SSD", new BigDecimal("999.00"), "💻", 10));
            service.create(new ProductRequest("Smartphone", "6.5-inch OLED display, 128 GB storage", new BigDecimal("599.00"), "📱", 20));
            service.create(new ProductRequest("Headphones", "Wireless noise-cancelling over-ear headphones", new BigDecimal("199.00"), "🎧", 15));
            service.create(new ProductRequest("Smart Watch", "Fitness tracking with heart-rate monitor", new BigDecimal("249.00"), "⌚", 12));
            service.create(new ProductRequest("Camera", "24 MP mirrorless camera with 4K video", new BigDecimal("749.00"), "📷", 5));
        };
    }
}
