package com.example.waitlist;

import java.util.List;

/**
 * @param status   what happened to the request
 * @param promoted learners moved from the waitlist to enrolled while handling it, in queue order
 */
public record Outcome(Status status, List<String> promoted) {

    public Outcome {
        promoted = List.copyOf(promoted);
    }

    static Outcome of(Status status) {
        return new Outcome(status, List.of());
    }
}
