# Design specification

## Scope

One course offering: enroll, drop, and waitlist promotion. No frontend, database, catalog, payments or identity
integration. No starter project was used.

## Service boundary

`EnrollmentService` owns all enrollment state for the offering. It reads learner history through the
`LearnerRecords` interface and never changes it. `Cli` is a thin demo adapter with no business rules.

| Operation | Result statuses |
|---|---|
| `enroll(learnerId)` | `ENROLLED`, `WAITLISTED`, `ALREADY_ENROLLED`, `ALREADY_WAITLISTED`, `PREREQUISITE_NOT_MET`, `UNKNOWN_LEARNER`, `INVALID_REQUEST` |
| `drop(learnerId)` | `DROPPED`, `NOT_ENROLLED`, `UNKNOWN_LEARNER`, `INVALID_REQUEST` |
| `snapshot()` | capacity, enrolled learners, waitlist in queue order |

`enroll` and `drop` return an `Outcome`: the status plus any learners promoted while handling the request.
If a waitlisted learner's repeat request is what gets them a seat, the status is `ENROLLED`.
Expected business cases are statuses, not exceptions. Exceptions are kept for programming errors such as a
capacity below 1.

## Data model

| Data | Type | Reason |
|---|---|---|
| enrolled | `LinkedHashSet<String>` | no duplicates |
| waitlist | `LinkedHashSet<String>` | no duplicates, and insertion order is the queue order |
| learner records | learner ID to completed course codes | input to the prerequisite rule |

## Assumptions

1. The offering has one prerequisite course. A learner is eligible if their records include it now.
2. Eligibility is checked when a learner joins and again when they are promoted.
3. An ineligible applicant is rejected and never added to the waitlist. A waitlisted learner can become
   ineligible only if their records change after joining.
4. **An ineligible waitlisted learner is skipped and keeps their place.** They are considered again at the next
   promotion.
5. A dropped learner who enrolls again joins as a new request, at the back of the queue if the course is full.

## Invariants

1. Enrolled count never exceeds capacity.
2. A learner appears at most once, either enrolled or waitlisted.
3. The prerequisite is checked on direct enrollment, on joining the waitlist and again at promotion. Losing it
   after enrollment does not remove the learner.
4. Skipping a learner does not change the order of the waitlist.
5. One enrollment can be dropped only once.

## Workflows

**Enroll**

1. Reject a blank or unknown learner ID.
2. Reject a learner who is already enrolled.
3. Reject an ineligible learner who is not already on the waitlist.
4. Promote eligible waitlisted learners into any open seats.
5. If the requester was already waiting, report `ENROLLED` if step 4 gave them a seat, else `ALREADY_WAITLISTED`.
6. Otherwise enroll the newcomer if a seat is free, else add them to the back of the waitlist.

Rejected requests (steps 1 to 3) change nothing. Step 4 matters when a seat stayed empty because nobody waiting
was eligible: a waiting learner who has regained eligibility gets it before a newer applicant.

**Drop**

1. Reject a blank ID, or a learner who is not enrolled. Nothing changes.
2. Remove the enrollment.
3. Walk the waitlist from the front and move eligible learners into open seats until the course is full or the
   list ends.

## Concurrency and failure behavior

`enroll`, `drop` and `snapshot` are `synchronized`. Concurrent calls within one JVM are applied one at a time,
and no other call sees a request part way through.

This is serialization, not rollback. If `LearnerRecords` throws during promotion:

- Changes already made stay in place. After a drop, the learner stays dropped and a retry returns `NOT_ENROLLED`.
- Capacity, uniqueness and queue order still hold, but an eligible learner may wait beside a free seat until the
  next accepted request.
- With one open seat nothing has been promoted yet. With two or more, some learners may already have been
  promoted, and the caller does not receive their IDs.

The in-memory records used here do not throw in this way. A remote source would call for looking up eligibility
before changing state, or a real transaction.

## Tradeoffs

| Choice | Gain | Cost |
|---|---|---|
| Skip and retain, not remove | nobody silently loses their place | a permanently ineligible learner stays listed |
| One lock per offering | simple to reason about and verify | requests are processed one at a time |
| In memory, no framework | small and easy to run | no durability or multi-instance support |
| Two ordered sets, no entity classes | invariants are visible in one class | entities would be needed for timestamps or history |
