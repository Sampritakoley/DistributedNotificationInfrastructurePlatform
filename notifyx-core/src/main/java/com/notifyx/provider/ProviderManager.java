package com.notifyx.provider;

import com.notifyx.domain.Notification;
import com.notifyx.domain.NotificationChannel;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ProviderManager {

    private final Map<NotificationChannel, List<NotificationProvider>> providersByChannel;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public ProviderManager(List<NotificationProvider> providers, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.providersByChannel = providers.stream()
                .collect(Collectors.groupingBy(NotificationProvider::getSupportedChannel));
    }

    /**
     * Attempts to send using the primary provider. If the circuit is open, or it throws an exception,
     * it falls back to the next available provider.
     */
    public NotificationProvider getProviderAndSend(Notification notification) {
        List<NotificationProvider> providers = providersByChannel.get(notification.getChannel());
        
        if (providers == null || providers.isEmpty()) {
            throw new IllegalStateException("No providers configured for channel: " + notification.getChannel());
        }

        Exception lastException = null;

        for (NotificationProvider provider : providers) {
            CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(provider.getProviderName());
            
            try {
                // Execute through the circuit breaker
                boolean success = cb.executeSupplier(() -> provider.send(notification));
                if (success) {
                    return provider; // Successfully sent
                }
            } catch (io.github.resilience4j.circuitbreaker.CallNotPermittedException e) {
                log.warn("Circuit Breaker OPEN for provider {}. Failing over to next provider.", provider.getProviderName());
                lastException = e;
            } catch (Exception e) {
                log.warn("Provider {} failed. Failing over.", provider.getProviderName(), e);
                lastException = e;
            }
        }

        // If we exhausted all providers
        throw new RuntimeException("All providers failed for channel " + notification.getChannel(), lastException);
    }
}
