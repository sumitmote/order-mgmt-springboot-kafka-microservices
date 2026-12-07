package dev.sumitmote.product.service;

import java.util.List;
import java.util.concurrent.TimeUnit;

import dev.sumitmote.product.config.KafkaTopicConfig;
import dev.sumitmote.product.dto.ProductRequest;
import dev.sumitmote.product.entity.Product;
import dev.sumitmote.product.event.ProductCreatedEvent;
import dev.sumitmote.product.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final int DEFAULT_INITIAL_STOCK = 10;

    private final ProductRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ProductService(ProductRepository repository, KafkaTemplate<String, Object> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    public List<Product> findAll() {
        return repository.findAll();
    }

    public Product findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product " + id + " not found"));
    }

    public Product create(ProductRequest request) {
        // Validate request and create product with default stock if not specified
        if (request == null || request.name() == null || request.price() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product name and price are required");
        }
        Product saved = repository.save(new Product(request.name(), request.description(), request.price(), request.icon()));
        // Use provided stock or default to 10 units
        int stock = request.initialStock() == null ? DEFAULT_INITIAL_STOCK : request.initialStock();
        publishCreated(new ProductCreatedEvent(saved.getId(), saved.getName(), stock));
        return saved;
    }

    @Transactional
    public Product update(Long id, ProductRequest request) {
        // Update product details with validation
        if (id == null || request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID and request are required");
        }
        Product product = findById(id);
        if (request.name() != null) {
            product.setName(request.name());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.icon() != null) {
            product.setIcon(request.icon());
        }
        return repository.save(product);
    }

    @Transactional
    public void delete(Long id) {
        // Delete product from repository
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID is required");
        }
        Product product = findById(id);
        repository.delete(product);
    }

    private void publishCreated(ProductCreatedEvent event) {
        // Publish product creation event to Kafka topic
        if (event == null) {
            log.warn("Attempting to publish null product event");
            return;
        }
        try {
            // Use productId as the Kafka key so events for the same product stay ordered.
            kafkaTemplate.send(KafkaTopicConfig.PRODUCT_CREATED_TOPIC, String.valueOf(event.productId()), event)
                    .get(10, TimeUnit.SECONDS);
            log.info("Published {} to {}", event, KafkaTopicConfig.PRODUCT_CREATED_TOPIC);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not publish product event", e);
        }
    }
}
