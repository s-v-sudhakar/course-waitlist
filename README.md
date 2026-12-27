# Course Waitlist

Enrollment, drop and FIFO waitlist promotion for one course offering. Plain Java with an in-memory store.
The assignment allows this fallback when no starter project is supplied.

## Run

Requires JDK 17+ and Maven 3.6.3+. The first run downloads JUnit and the Maven plugins.

```
mvn clean verify                                          # compile, run all tests, build the jar
java -cp target/classes com.example.waitlist.Cli demo.txt # scripted demo (build first)
java -cp target/classes com.example.waitlist.Cli          # interactive
```

The demo offering has 2 seats and requires `CS101`. Learners `alice`, `bob`, `carol` and `dan` have it; `erin` does not.

## Deliverables

| Deliverable | Where |
|---|---|
| Code | `src/main/java` |
| Tests | `src/test/java` |
| Design specification | `DESIGN.md` |
| AI prompt and use record | `AI_USAGE.md` |
| Verification evidence | `VERIFICATION.md` |
| Setup, commands, limitations | this file |

## Acceptance criteria and tests

| # | Criterion | Tests |
|---|---|---|
| 1 | Enroll when a seat is free and the prerequisite is met | `enrollsEligibleLearnerWhenSeatIsFree`, `rejectsLearnerWithoutPrerequisiteWhenSeatIsFree` |
| 2 | Waitlist once when full; no duplicates | `waitlistsEligibleLearnerWhenFull`, `duplicateRequestFrom...` (2), `concurrentDuplicateRequestsCreateOneWaitlistEntry` |
| 3 | Drop promotes the earliest eligible learner | `dropPromotesLearnersInFifoOrder`, `promotionFillsEveryOpenSeat`, `newRequestCannotJumpAheadOfLearnerWhoRegainedEligibility`, `concurrentDropsPromoteTheFrontOfTheQueue` |
| 4 | Ineligible learners are never enrolled or promoted | `rejectsIneligibleLearnerWhenFullInsteadOfWaitlisting`, `promotionSkipsIneligibleLearnerWhoKeepsTheirPlace`, `seatStaysOpenWhenNobodyWaitingIsEligible` |
| 5 | Invalid requests and repeated drops do not corrupt state | `repeatedDropReleasesOnlyOneSeat`, `dropByWaitlistedLearnerIsRejectedAndKeepsQueue`, `unknownLearnerIsRejectedForEnrollAndDrop`, `blankLearnerIdIsRejected`, `rejectedRequestsDoNotPromoteAnyone`, `concurrentRepeatedDropsReleaseOneSeat` |
| 6 | Required coverage and concurrency | the above, `EnrollmentServiceConcurrencyTest`, `randomOperationSequencesPreserveInvariants` |
| 7 | AI use recorded and verified | `AI_USAGE.md`, `VERIFICATION.md` |

## Limitations and follow-up risks

- State is in memory and is lost on restart.
- Locking works inside one JVM only. Several instances would need database transactions with a lock on the offering, plus a unique constraint on offering and learner.
- An eligibility change does not trigger promotion by itself. A seat can stay empty until the next enroll or drop.
- There is no way to leave the waitlist, so a permanently ineligible learner stays on it.
- Losing the prerequisite after enrollment does not remove an enrolled learner.
- Learner records are read while the lock is held, so a slow remote source would delay every request.
- There is no rollback. If the records lookup throws during promotion, changes already made stay in place, the caller
  gets the exception and not the list of learners already promoted, and any remaining seat waits for a later request.
- There is no authentication; any caller can act for any learner ID.
- Promoted learners are returned to the caller but not notified.
- Promotion scans the waitlist from the front, which is acceptable at course size.
