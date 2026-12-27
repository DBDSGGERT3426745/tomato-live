package com.tomato_live.tomato_live.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class DispatchEventListener {

    private final DispatchService dispatchService;

    public DispatchEventListener(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @EventListener
    public void handleDispatchRequested(DispatchRequestedEvent event) {
        dispatchService.dispatch(event.orderId());
    }
}

