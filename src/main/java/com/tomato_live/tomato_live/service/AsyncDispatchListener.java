
package com.tomato_live.tomato_live.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AsyncDispatchListener {

    private final DispatchService dispatchService;

    public AsyncDispatchListener(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleDispatchRequest(DispatchRequestedEvent event) {
        dispatchService.dispatch(event.orderId());
    }
}

