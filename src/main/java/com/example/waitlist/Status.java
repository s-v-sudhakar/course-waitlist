package com.example.waitlist;

/** Result of an enroll or drop request. */
public enum Status {
    ENROLLED,
    WAITLISTED,
    DROPPED,
    ALREADY_ENROLLED,
    ALREADY_WAITLISTED,
    PREREQUISITE_NOT_MET,
    NOT_ENROLLED,
    UNKNOWN_LEARNER,
    INVALID_REQUEST
}
