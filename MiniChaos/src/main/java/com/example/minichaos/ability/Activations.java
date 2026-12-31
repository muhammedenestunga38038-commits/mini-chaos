package com.example.minichaos.ability;

import java.util.concurrent.atomic.AtomicInteger;

/** Server-wide unique id for each ability cast, so clients can reject stale or duplicate events. */
public final class Activations {
    private static final AtomicInteger NEXT = new AtomicInteger();

    public static int next() {
        return NEXT.incrementAndGet();
    }

    private Activations() {}
}
