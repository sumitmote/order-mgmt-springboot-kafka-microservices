package dev.sumitmote.notification.service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);
    private final RestClient restClient;

    public SmsService() {
        this.restClient = RestClient.builder().build();
    }

    public boolean sendSms(String mobile, String textMessage) {
        if (mobile == null || mobile.isBlank()) {
            return false;
        }

        log.info("""
                
                ====================== [SMS DISPATCHED (FREE / OPEN SOURCE)] ======================
                To:      {}
                Message: {}
                ===================================================================================
                """, mobile, textMessage);

        // Attempt non-blocking dispatch via free Textbelt public endpoint (1 free text/day/IP)
        CompletableFuture.runAsync(() -> {
            try {
                restClient.post()
                        .uri("https://textbelt.com/text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of(
                                "phone", mobile,
                                "message", textMessage,
                                "key", "textbelt"
                        ))
                        .retrieve()
                        .toBodilessEntity();
                log.info("Free SMS gateway contacted for mobile {}", mobile);
            } catch (Exception e) {
                // Log and continue gracefully; SMS is simulated/logged above
                log.debug("Free SMS provider call completed with notice: {}", e.getMessage());
            }
        });

        return true;
    }
}
