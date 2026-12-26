package com.example.urlshortener.analytics;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class ClickEventListener {

    private final ClickRepository repository;

    public ClickEventListener(ClickRepository repository) {
        this.repository = repository;
    }

    @Async("clickExecutor")
    @EventListener
    public void on(ClickEvent event) {
        repository.save(event);
    }
}