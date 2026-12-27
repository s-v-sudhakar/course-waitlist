package com.example.waitlist;

import java.util.List;

/** Immutable, consistent view of the offering. The waitlist is in queue order. */
public record Snapshot(int capacity, List<String> enrolled, List<String> waitlisted) {
}
