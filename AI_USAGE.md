# AI prompt and use record

## Contribution statement

Claude (Claude Sonnet 5.6) wrote the code, tests and documents in this submission and ran the checks in
section 1 of `VERIFICATION.md`. An earlier AI-written plan was the starting point, and a later review of the
first package led to further changes. A review of the second package led to a wording change.

My own contribution and review: [describe what you checked, changed or rejected]

## Prompts and responses

### A. Initial plan

- Tool: [name of the AI tool that wrote the plan]
- Prompt: [paste the exact prompt]
- Response summary: proposed a Spring Boot layered structure, three workflows, "skip ineligible learners without
  removing them", a lock or transaction for concurrency, 15 test scenarios, a design outline and an AI use table.
  It also contained example prompts, which are not listed here as prompts used.

### B. Claude, review of the plan

Attached: the assignment PDF and the plan. Prompt, verbatim:

> Can you approach/review is this works for the assginment

Response summary: the plan works as a base but had two gaps (how an ineligible learner can be waitlisted, and a
newer request taking a seat ahead of a waiting learner). Also recommended: fill every open seat, drop the
framework layers, add three tests, record files informed, show real verification, and do not rely on the plan's
"10/10" and seniority claims.

### C. Claude, build

Prompt, verbatim:

> Can you give full version what you suggest to make this assginement and required asks for the assignment, whcih I can ready to use to complete the assignemnt to clear it

Response summary: produced the code, tests, documents and verification results in this package.

### D. Review of the first package

- Source: [name of the AI tool or person who wrote the review]
- Prompt: [paste the exact prompt, or remove this line if a person wrote it]
- Response summary: called the package a good candidate that needed final corrections: finish this record and the
  verification report, separate serialization from rollback, make duplicate enrolled requests free of side effects,
  and add a test for that. It reported compiling the first package for Java 17 and running the demo, and said it
  could not run the tests.

### E. Claude, assessment of that review

Attached: the review. Prompt, verbatim:

> I got this feedabck for the shared files can you review and provide your feedabck

Response summary: agreed with most points; corrected the failure example (partial promotion needs two or more open
seats); suggested extending the no-side-effect rule to ineligible newcomers and returning `ENROLLED` to a waiting
learner who gets a seat; found that no test reliably covered the lock on `drop`.

### F. Claude, corrections

Prompt, verbatim:

> Yes, Give me full version with all corrections package

Response summary: applied the changes, added tests, reran verification and updated the documents.

### G. Review of the second package

- Source: [name of the AI tool or person who wrote the review]
- Prompt: [paste the exact prompt, or state that it was not saved]
- Response summary: found the earlier corrections in place, and recommended rewording invariant 3 and completing
  the blank sections. It reported compiling the package for Java 17 and running the demo, and said it could not run
  the tests.

### H. Claude, assessment of that review

The review was sent with no other message.

Response summary: applied clearer wording for invariant 3, noting that the original was not incorrect. No code or
test changes.

## Suggestions and decisions

"In this build" is what Claude did with the suggestion. "My decision" is my own judgement.

| Suggestion (source) | In this build | Reason | Files informed | Verification | My decision |
|---|---|---|---|---|---|
| Skip ineligible learners and keep their place (A) | Accepted | fair, and satisfies criterion 4 | `EnrollmentService`, `DESIGN.md` | skip and seat-stays-open tests; eligibility defect | [ ] |
| Spring Boot controllers, repositories, DTOs, exception handler (A) | Rejected (B) | no starter requires them; scope is one service slice | whole layout | scope check against the PDF | [ ] |
| Separate offering, enrollment and waitlist entity classes (A) | Rejected | two ordered sets hold all required state | `EnrollmentService` | duplicate and FIFO tests | [ ] |
| Enroll directly whenever a seat is free (A) | Edited (B) | a newer request could pass an eligible waiting learner | `EnrollmentService.enroll` | queue-jump test; defect 2 | [ ] |
| Promote one learner per drop (A) | Edited (B) | more than one seat can be empty | `EnrollmentService.promoteEligible` | fill-every-seat test; defect 4 | [ ] |
| Lock around the whole state change (A) | Accepted | keeps checks and updates atomic | `EnrollmentService` | concurrency tests; defect 3 | [ ] |
| 15 test scenarios (A) | Edited (B) | added unknown learner, ineligible when full, queue jumping, randomized invariants | test classes | all tests run | [ ] |
| AssertJ and Mockito (A) | Rejected | JUnit assertions and small hand-written fakes are enough | `pom.xml`, tests | build | [ ] |
| Enrollment and drop sequence diagrams (A) | Rejected | numbered workflows are enough at this size | `DESIGN.md` | not applicable | [ ] |
| Duplicate enrolled requests have no side effects (D) | Accepted, extended to ineligible newcomers (E) | a rejected request should change nothing | `EnrollmentService.enroll`, `DESIGN.md`, randomized test | `rejectedRequestsDoNotPromoteAnyone`; defect D3 | [ ] |
| Add a test for that duplicate case (D) | Accepted | pins the behavior | unit tests | test run | [ ] |
| Reconsider a waiting learner who asks again (D) | Accepted, already the behavior | they are next in line if eligible | `EnrollmentService.enroll` | repeat-request test | [ ] |
| Separate serialization from rollback (D) | Accepted, with the failure example corrected (E) | the earlier wording overstated the guarantee | `DESIGN.md`, `README.md`, class comment | lookup-failure test | [ ] |
| Return `ENROLLED` when a repeat request wins the seat (E) | Added | `ALREADY_ENROLLED` was misleading | `EnrollmentService.enroll` | repeat-request test | [ ] |
| Test the lock on `drop` separately (E) | Added | a real gap in the first tests | concurrency tests | defects D4 and D5 | [ ] |
| Run `mvn clean verify` with the submitted `pom.xml` (D) | Not done by the AI | needs Maven Central | `VERIFICATION.md` | section 2 | [ ] |
| Reword invariant 3 (G) | Edited (H) | the original was accurate but could be read too broadly | `DESIGN.md` | read against the code; no code change | [ ] |

## Verification

See `VERIFICATION.md`. Section 1 was run by the AI and section 2 by me.
