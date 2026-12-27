# Verification evidence

## 1. Checks run by Claude (AI) while building, 2026-12-27

Environment: JDK 21.0.13 compiling for Java 17, Maven 3.8.7, offline on Ubuntu 24.04.

Maven Central was not reachable, so the Ubuntu-packaged versions were substituted on the command line:
JUnit 5.10.1, compiler plugin 3.10.1, Surefire 2.22.3. **The versions pinned in `pom.xml` were not run.**

```
mvn -o -Dmaven.repo.local=/usr/share/maven-repo -Djunit.version=5.10.1 \
    -Dcompiler.plugin.version=3.10.1 -Dsurefire.plugin.version=2.22.3 verify

Tests run: 23, Failures: 0, Errors: 0, Skipped: 0 - EnrollmentServiceTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 - EnrollmentServiceConcurrencyTest
Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

`mvn clean` could not run offline (a plugin dependency was missing), so `mvn clean verify` has not been run.

The suite was then run 100 more times with the JUnit console launcher: 100 passed, 0 failed.

### Deliberate defects

Each defect was introduced on its own in `EnrollmentService.java`, to confirm the tests detect it.

| # | Defect introduced | Result | Example of a failing test |
|---|---|---|---|
| D1 | promotion ignores eligibility | 8 failures | `promotionSkipsIneligibleLearnerWhoKeepsTheirPlace` |
| D2 | `enroll` does not promote waiting learners first | 6 failures | `newRequestCannotJumpAheadOfLearnerWhoRegainedEligibility` |
| D3 | rejected requests promote again | 1 failure | `rejectedRequestsDoNotPromoteAnyone` |
| D4 | `synchronized` removed from `enroll` only | 1 failure | `enrollmentsAreProcessedOneAtATime` |
| D5 | `synchronized` removed from `drop` only | 1 error | `dropsAreProcessedOneAtATime` |
| D6 | promotion `while` changed to `if` | 4 failures | `promotionFillsEveryOpenSeat` |

D4 and D5 were each repeated 40 more times against their own test: caught 40 of 40 times.

Finding: an earlier version of this check removed both locks together, which hid that no test reliably covered
the lock on `drop`. The general stress tests can pass without a lock because the race windows are very short.
The two "one at a time" tests widen the window on purpose.

### Demo output (`demo.txt`)

```
> enroll alice   ENROLLED
> enroll bob     ENROLLED
> enroll carol   WAITLISTED
> enroll dan     WAITLISTED
> enroll carol   ALREADY_WAITLISTED
> enroll erin    PREREQUISITE_NOT_MET
> revoke carol   OK
> drop alice     DROPPED, promoted [dan]
> drop alice     NOT_ENROLLED
> status         enrolled [bob, dan] (capacity 2), waitlist [carol]
> grant carol    OK
> drop bob       DROPPED, promoted [carol]
> status         enrolled [dan, carol] (capacity 2), waitlist []
```

(Results are shown beside each command to save space; the program prints them on the next line.)

## 2. My own verification

| Check | Command or action | Result |
|---|---|---|
| Tests with the pinned versions | `mvn clean verify` | [paste summary] |
| Demo | `java -cp target/classes com.example.waitlist.Cli demo.txt` | [matches / differs] |
| Repeat one deliberate defect | change `if (isEligible(learnerId))` to `if (true)`, run `mvn test`, restore, run again | [paste failures, then pass] |
| Read `EnrollmentService.java` line by line | | [findings] |
