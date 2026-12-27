package com.example.waitlist;

import java.util.Optional;
import java.util.Set;

/** Read-only view of learner history, used to check the prerequisite. */
@FunctionalInterface
public interface LearnerRecords {

    /** Returns the learner's completed course codes, or empty if the learner is unknown. */
    Optional<Set<String>> completedCourses(String learnerId);
}
