package io.github.oleksandrkovalchuk.contextfutures.slf4j;

import io.github.oleksandrkovalchuk.contextfutures.ContextPropagator;
import io.github.oleksandrkovalchuk.contextfutures.ContextScope;
import java.util.Map;
import org.slf4j.MDC;

public final class MdcPropagator implements ContextPropagator<Map<String, String>> {

    @Override
    public Map<String, String> capture() {
        return MDC.getCopyOfContextMap();
    }

    @Override
    public ContextScope install(Map<String, String> capturedContext) {
        Map<String, String> previousContext = MDC.getCopyOfContextMap();
        if (capturedContext == null || capturedContext.isEmpty()) {
            MDC.clear();
        } else {
            MDC.setContextMap(capturedContext);
        }
        return () -> {
            if (previousContext == null || previousContext.isEmpty()) {
                MDC.clear();
            } else {
                MDC.setContextMap(previousContext);
            }
        };
    }
}
