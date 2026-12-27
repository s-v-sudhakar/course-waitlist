package com.example.waitlist;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory learner records for the prototype and its tests. */
public class InMemoryLearnerRecords implements LearnerRecords {

    private final Map<String, Set<String>> completed = new ConcurrentHashMap<>();

    public void add(String learnerId, String... courses) {
        completed.put(learnerId, Set.of(courses));
    }

    /** Marks a course as completed. Returns false if the learner is unknown. */
    public boolean complete(String learnerId, String course) {
        return completed.computeIfPresent(learnerId, (id, old) -> {
            Set<String> next = new HashSet<>(old);
            next.add(course);
            return Set.copyOf(next);
        }) != null;
    }

    /** Withdraws a completed course. Returns false if the learner is unknown. */
    public boolean revoke(String learnerId, String course) {
        return completed.computeIfPresent(learnerId, (id, old) -> {
            Set<String> next = new HashSet<>(old);
            next.remove(course);
            return Set.copyOf(next);
        }) != null;
    }

    @Override
    public Optional<Set<String>> completedCourses(String learnerId) {
        return Optional.ofNullable(completed.get(learnerId));
    }
}
