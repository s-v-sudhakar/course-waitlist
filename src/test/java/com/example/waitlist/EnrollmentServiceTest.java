package com.example.waitlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EnrollmentServiceTest {

    private static final String PREREQ = "CS101";

    private final InMemoryLearnerRecords records = new InMemoryLearnerRecords();
    private EnrollmentService service;

    @BeforeEach
    void setUp() {
        for (String id : List.of("ann", "ben", "cat", "dev", "eli")) {
            records.add(id, PREREQ);
        }
        records.add("nop"); // known learner without the prerequisite
        service = new EnrollmentService(1, PREREQ, records);
    }

    @Test
    void enrollsEligibleLearnerWhenSeatIsFree() {
        assertEquals(Status.ENROLLED, service.enroll("ann").status());
        assertState(List.of("ann"), List.of());
    }

    @Test
    void rejectsLearnerWithoutPrerequisiteWhenSeatIsFree() {
        assertEquals(Status.PREREQUISITE_NOT_MET, service.enroll("nop").status());
        assertState(List.of(), List.of());
    }

    @Test
    void rejectsIneligibleLearnerWhenFullInsteadOfWaitlisting() {
        service.enroll("ann");
        assertEquals(Status.PREREQUISITE_NOT_MET, service.enroll("nop").status());
        assertState(List.of("ann"), List.of());
    }

    @Test
    void waitlistsEligibleLearnerWhenFull() {
        service.enroll("ann");
        assertEquals(Status.WAITLISTED, service.enroll("ben").status());
        assertState(List.of("ann"), List.of("ben"));
    }

    @Test
    void duplicateRequestFromEnrolledLearnerCreatesNoSecondRecord() {
        service.enroll("ann");
        assertEquals(Status.ALREADY_ENROLLED, service.enroll("ann").status());
        assertState(List.of("ann"), List.of());
    }

    @Test
    void duplicateRequestFromWaitlistedLearnerKeepsOnePlaceInQueue() {
        enrollAll("ann", "ben", "cat");
        assertEquals(Status.ALREADY_WAITLISTED, service.enroll("ben").status());
        assertState(List.of("ann"), List.of("ben", "cat"));
    }

    @Test
    void dropPromotesLearnersInFifoOrder() {
        enrollAll("ann", "ben", "cat", "dev");
        assertEquals(new Outcome(Status.DROPPED, List.of("ben")), service.drop("ann"));
        assertEquals(new Outcome(Status.DROPPED, List.of("cat")), service.drop("ben"));
        assertState(List.of("cat"), List.of("dev"));
    }

    @Test
    void promotionSkipsIneligibleLearnerWhoKeepsTheirPlace() {
        enrollAll("ann", "ben", "cat", "dev");
        records.revoke("ben", PREREQ);
        assertEquals(List.of("cat"), service.drop("ann").promoted());
        assertState(List.of("cat"), List.of("ben", "dev"));
    }

    @Test
    void seatStaysOpenWhenNobodyWaitingIsEligible() {
        enrollAll("ann", "ben", "cat");
        records.revoke("ben", PREREQ);
        records.revoke("cat", PREREQ);
        assertEquals(new Outcome(Status.DROPPED, List.of()), service.drop("ann"));
        assertState(List.of(), List.of("ben", "cat"));
    }

    @Test
    void newRequestCannotJumpAheadOfLearnerWhoRegainedEligibility() {
        enrollAll("ann", "ben");
        records.revoke("ben", PREREQ);
        service.drop("ann");
        records.complete("ben", PREREQ);
        assertEquals(new Outcome(Status.WAITLISTED, List.of("ben")), service.enroll("cat"));
        assertState(List.of("ben"), List.of("cat"));
    }

    @Test
    void repeatRequestFromNowEligibleWaitingLearnerPromotesThem() {
        enrollAll("ann", "ben");
        records.revoke("ben", PREREQ);
        service.drop("ann");
        records.complete("ben", PREREQ);
        assertEquals(new Outcome(Status.ENROLLED, List.of("ben")), service.enroll("ben"));
        assertState(List.of("ben"), List.of());
    }

    @Test
    void rejectedRequestsDoNotPromoteAnyone() {
        service = new EnrollmentService(2, PREREQ, records);
        enrollAll("ann", "ben", "cat");
        records.revoke("cat", PREREQ);
        service.drop("ann");
        records.complete("cat", PREREQ);

        assertEquals(new Outcome(Status.ALREADY_ENROLLED, List.of()), service.enroll("ben"));
        assertEquals(new Outcome(Status.PREREQUISITE_NOT_MET, List.of()), service.enroll("nop"));
        assertState(List.of("ben"), List.of("cat"));

        // The next accepted request fills the seat in queue order.
        assertEquals(new Outcome(Status.WAITLISTED, List.of("cat")), service.enroll("dev"));
        assertState(List.of("ben", "cat"), List.of("dev"));
    }

    @Test
    void lookupFailureDuringPromotionKeepsCapacityAndQueueConsistent() {
        Set<String> unavailable = new HashSet<>();
        LearnerRecords flaky = id -> {
            if (unavailable.contains(id)) {
                throw new IllegalStateException("records unavailable");
            }
            return records.completedCourses(id);
        };
        service = new EnrollmentService(2, PREREQ, flaky);
        enrollAll("ann", "ben", "cat", "dev");
        records.revoke("cat", PREREQ);
        records.revoke("dev", PREREQ);
        service.drop("ann");
        records.complete("cat", PREREQ);
        records.complete("dev", PREREQ);
        unavailable.add("dev");

        assertThrows(IllegalStateException.class, () -> service.drop("ben"));

        // No rollback: the drop and the first promotion stay applied.
        assertState(List.of("cat"), List.of("dev"));
        assertEquals(Status.NOT_ENROLLED, service.drop("ben").status());
        unavailable.clear();
        assertEquals(new Outcome(Status.WAITLISTED, List.of("dev")), service.enroll("eli"));
        assertState(List.of("cat", "dev"), List.of("eli"));
    }

    @Test
    void promotionFillsEveryOpenSeat() {
        service = new EnrollmentService(2, PREREQ, records);
        enrollAll("ann", "ben", "cat", "dev");
        records.revoke("cat", PREREQ);
        records.revoke("dev", PREREQ);
        service.drop("ann");
        service.drop("ben");
        records.complete("cat", PREREQ);
        records.complete("dev", PREREQ);
        assertEquals(new Outcome(Status.WAITLISTED, List.of("cat", "dev")), service.enroll("eli"));
        assertState(List.of("cat", "dev"), List.of("eli"));
    }

    @Test
    void repeatedDropReleasesOnlyOneSeat() {
        enrollAll("ann", "ben", "cat");
        service.drop("ann");
        assertEquals(new Outcome(Status.NOT_ENROLLED, List.of()), service.drop("ann"));
        assertState(List.of("ben"), List.of("cat"));
    }

    @Test
    void dropByWaitlistedLearnerIsRejectedAndKeepsQueue() {
        enrollAll("ann", "ben", "cat");
        assertEquals(Status.NOT_ENROLLED, service.drop("ben").status());
        assertState(List.of("ann"), List.of("ben", "cat"));
    }

    @Test
    void unknownLearnerIsRejectedForEnrollAndDrop() {
        service.enroll("ann");
        assertEquals(Status.UNKNOWN_LEARNER, service.enroll("zed").status());
        assertEquals(Status.UNKNOWN_LEARNER, service.drop("zed").status());
        assertState(List.of("ann"), List.of());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void blankLearnerIdIsRejected(String id) {
        service.enroll("ann");
        assertEquals(Status.INVALID_REQUEST, service.enroll(id).status());
        assertEquals(Status.INVALID_REQUEST, service.drop(id).status());
        assertState(List.of("ann"), List.of());
    }

    @Test
    void droppedLearnerRejoinsAtTheBackOfTheQueue() {
        enrollAll("ann", "ben", "cat");
        service.drop("ann");
        assertEquals(Status.WAITLISTED, service.enroll("ann").status());
        assertState(List.of("ben"), List.of("cat", "ann"));
    }

    @Test
    void capacityMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new EnrollmentService(0, PREREQ, records));
    }

    @Test
    void randomOperationSequencesPreserveInvariants() {
        List<String> ids = List.of("ann", "ben", "cat", "dev", "eli");
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            ids.forEach(id -> records.add(id, PREREQ));
            service = new EnrollmentService(2, PREREQ, records);
            for (int step = 0; step < 100; step++) {
                String id = ids.get(random.nextInt(ids.size()));
                Status status = null;
                switch (random.nextInt(4)) {
                    case 0 -> status = service.enroll(id).status();
                    case 1 -> status = service.drop(id).status();
                    case 2 -> records.revoke(id, PREREQ);
                    default -> records.complete(id, PREREQ);
                }
                Snapshot s = service.snapshot();
                String where = "seed " + seed + ", step " + step + ": " + s;
                Set<String> everyone = new HashSet<>(s.enrolled());
                everyone.addAll(s.waitlisted());
                assertTrue(s.enrolled().size() <= s.capacity(), where);
                assertEquals(s.enrolled().size() + s.waitlisted().size(), everyone.size(), where);
                // After an accepted request, no eligible learner waits beside a free seat.
                boolean settles = status == Status.ENROLLED || status == Status.WAITLISTED
                        || status == Status.ALREADY_WAITLISTED || status == Status.DROPPED;
                if (settles && s.enrolled().size() < s.capacity()) {
                    assertTrue(s.waitlisted().stream()
                            .noneMatch(w -> records.completedCourses(w).orElseThrow().contains(PREREQ)), where);
                }
            }
        }
    }

    private void enrollAll(String... ids) {
        for (String id : ids) {
            service.enroll(id);
        }
    }

    private void assertState(List<String> enrolled, List<String> waitlisted) {
        Snapshot s = service.snapshot();
        assertEquals(enrolled, s.enrolled(), "enrolled");
        assertEquals(waitlisted, s.waitlisted(), "waitlist");
    }
}
