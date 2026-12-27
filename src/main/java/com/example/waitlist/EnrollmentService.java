package com.example.waitlist;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Enrollment, drop and FIFO waitlist promotion for one course offering.
 *
 * <p>All public methods are synchronized, so requests are applied one at a time. There is no rollback:
 * if {@link LearnerRecords} throws during promotion, changes already made stay in place.
 */
public class EnrollmentService {

    private final int capacity;
    private final String prerequisite;
    private final LearnerRecords records;

    // Guarded by "this". A LinkedHashSet rejects duplicates and keeps insertion (queue) order.
    private final Set<String> enrolled = new LinkedHashSet<>();
    private final Set<String> waitlist = new LinkedHashSet<>();

    public EnrollmentService(int capacity, String prerequisite, LearnerRecords records) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        this.capacity = capacity;
        this.prerequisite = Objects.requireNonNull(prerequisite, "prerequisite");
        this.records = Objects.requireNonNull(records, "records");
    }

    public synchronized Outcome enroll(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            return Outcome.of(Status.INVALID_REQUEST);
        }
        Optional<Set<String>> completed = records.completedCourses(learnerId);
        if (completed.isEmpty()) {
            return Outcome.of(Status.UNKNOWN_LEARNER);
        }

        // Rejected requests return here, before anything can change.
        if (enrolled.contains(learnerId)) {
            return Outcome.of(Status.ALREADY_ENROLLED);
        }
        boolean waiting = waitlist.contains(learnerId);
        if (!waiting && !completed.get().contains(prerequisite)) {
            return Outcome.of(Status.PREREQUISITE_NOT_MET);
        }

        // Learners already waiting take any open seat before a newcomer is considered.
        List<String> promoted = promoteEligible();

        Status status;
        if (waiting) {
            status = promoted.contains(learnerId) ? Status.ENROLLED : Status.ALREADY_WAITLISTED;
        } else if (enrolled.size() < capacity) {
            enrolled.add(learnerId);
            status = Status.ENROLLED;
        } else {
            waitlist.add(learnerId);
            status = Status.WAITLISTED;
        }
        return new Outcome(status, promoted);
    }

    public synchronized Outcome drop(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            return Outcome.of(Status.INVALID_REQUEST);
        }
        if (!enrolled.remove(learnerId)) {
            boolean known = records.completedCourses(learnerId).isPresent();
            return Outcome.of(known ? Status.NOT_ENROLLED : Status.UNKNOWN_LEARNER);
        }
        return new Outcome(Status.DROPPED, promoteEligible());
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(capacity, List.copyOf(enrolled), List.copyOf(waitlist));
    }

    /** Fills open seats in queue order. Ineligible learners are skipped and keep their place. */
    private List<String> promoteEligible() {
        List<String> promoted = new ArrayList<>();
        Iterator<String> queue = waitlist.iterator();
        while (enrolled.size() < capacity && queue.hasNext()) {
            String learnerId = queue.next();
            if (isEligible(learnerId)) {
                queue.remove();
                enrolled.add(learnerId);
                promoted.add(learnerId);
            }
        }
        return promoted;
    }

    private boolean isEligible(String learnerId) {
        return records.completedCourses(learnerId)
                .map(courses -> courses.contains(prerequisite))
                .orElse(false);
    }
}
