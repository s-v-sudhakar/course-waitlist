package com.example.waitlist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class EnrollmentServiceConcurrencyTest {

    private static final String PREREQ = "CS101";

    private final InMemoryLearnerRecords records = new InMemoryLearnerRecords();

    @Test
    void concurrentEnrollmentsNeverExceedCapacity() throws Exception {
        List<String> ids = learners(50);
        EnrollmentService service = new EnrollmentService(5, PREREQ, records);

        runTogether(ids.stream().map(id -> (Callable<Outcome>) () -> service.enroll(id)).toList());

        Snapshot s = service.snapshot();
        assertEquals(5, s.enrolled().size());
        assertEquals(45, s.waitlisted().size());
        List<String> everyone = new ArrayList<>(s.enrolled());
        everyone.addAll(s.waitlisted());
        Collections.sort(everyone);
        assertEquals(ids.stream().sorted().toList(), everyone);
    }

    @Test
    void concurrentDuplicateRequestsCreateOneWaitlistEntry() throws Exception {
        learners(2);
        EnrollmentService service = new EnrollmentService(1, PREREQ, records);
        service.enroll("L0");

        List<Outcome> outcomes = runTogether(
                Collections.nCopies(30, (Callable<Outcome>) () -> service.enroll("L1")));

        assertEquals(1, count(outcomes, Status.WAITLISTED));
        assertEquals(29, count(outcomes, Status.ALREADY_WAITLISTED));
        assertEquals(List.of("L1"), service.snapshot().waitlisted());
    }

    @Test
    void concurrentRepeatedDropsReleaseOneSeat() throws Exception {
        learners(3);
        EnrollmentService service = new EnrollmentService(1, PREREQ, records);
        service.enroll("L0");
        service.enroll("L1");
        service.enroll("L2");

        List<Outcome> outcomes = runTogether(
                Collections.nCopies(30, (Callable<Outcome>) () -> service.drop("L0")));

        assertEquals(1, count(outcomes, Status.DROPPED));
        assertEquals(29, count(outcomes, Status.NOT_ENROLLED));
        assertEquals(List.of("L1"), service.snapshot().enrolled());
        assertEquals(List.of("L2"), service.snapshot().waitlisted());
    }

    @Test
    void concurrentDropsPromoteTheFrontOfTheQueue() throws Exception {
        List<String> ids = learners(15);
        EnrollmentService service = new EnrollmentService(5, PREREQ, records);
        ids.forEach(service::enroll);

        runTogether(ids.subList(0, 5).stream()
                .map(id -> (Callable<Outcome>) () -> service.drop(id))
                .toList());

        assertEquals(ids.subList(5, 10), service.snapshot().enrolled());
        assertEquals(ids.subList(10, 15), service.snapshot().waitlisted());
    }

    /** enroll looks up the learner inside the lock, so two calls must never be in the lookup at once. */
    @Test
    void enrollmentsAreProcessedOneAtATime() throws Exception {
        List<String> ids = learners(10);
        OverlapProbe probe = new OverlapProbe(records);
        EnrollmentService service = new EnrollmentService(1, PREREQ, probe);
        probe.active = true;

        runTogether(ids.stream().map(id -> (Callable<Outcome>) () -> service.enroll(id)).toList());

        assertEquals(1, probe.mostAtOnce.get());
    }

    /** drop looks up waiting learners while promoting, so drops must not overlap there either. */
    @Test
    void dropsAreProcessedOneAtATime() throws Exception {
        List<String> ids = learners(20);
        OverlapProbe probe = new OverlapProbe(records);
        EnrollmentService service = new EnrollmentService(10, PREREQ, probe);
        ids.forEach(service::enroll);
        probe.active = true;

        runTogether(ids.subList(0, 10).stream()
                .map(id -> (Callable<Outcome>) () -> service.drop(id))
                .toList());

        assertEquals(1, probe.mostAtOnce.get());
    }

    /** Counts callers inside the lookup at once. It is slow on purpose, to expose overlaps. */
    private static final class OverlapProbe implements LearnerRecords {
        private final LearnerRecords delegate;
        private final AtomicInteger inside = new AtomicInteger();
        private final AtomicInteger mostAtOnce = new AtomicInteger();
        private volatile boolean active;

        private OverlapProbe(LearnerRecords delegate) {
            this.delegate = delegate;
        }

        @Override
        public Optional<Set<String>> completedCourses(String learnerId) {
            if (active) {
                mostAtOnce.accumulateAndGet(inside.incrementAndGet(), Math::max);
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    inside.decrementAndGet();
                }
            }
            return delegate.completedCourses(learnerId);
        }
    }

    private List<String> learners(int count) {
        List<String> ids = IntStream.range(0, count).mapToObj(i -> "L" + i).toList();
        ids.forEach(id -> records.add(id, PREREQ));
        return ids;
    }

    private static long count(List<Outcome> outcomes, Status status) {
        return outcomes.stream().filter(o -> o.status() == status).count();
    }

    /** Starts every task on its own thread and releases them at the same moment. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
