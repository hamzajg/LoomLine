# Validation — stock-and-materials

## Traceability

| AC | Criterion | Scenarios | Wave(s) | Test evidence |
|----|-----------|-----------|---------|---------------|
| 1 | Authorized managers can create and list/filter material… | Create a material with a stable code, List and filter materials | 1 | (weak) CataloguePage.test.tsx, OrdersPage.test.tsx |
| 2 | Authorized managers can post receipts and issues that move… | Post a stock issue, Post a stock receipt, Retry after timeout does not duplicate a movement | 1 | — |
| 3 | Invalid movements are rejected with typed errors and… | Reject a movement with non-positive quantity, Reject a movement with unknown material or location, Reject a movement with unsupported quantity precision, Require an idempotency key for movement writes | 1 | (weak) CreateOrderUseCaseTest.kt, NewOrderPage.test.tsx |
| 4 | Stock levels are derived for every active material/location… | Every active material/location pair has a derived level, Keep stock levels scoped by location | 3, 5 | — |
| 5 | Managers can work materials, movements, and levels from the… | Post a movement from the stock screen, Show an empty stock workspace with a create path | 2 | — |
| 6 | Administrators can assign the inventory-manager role; it… | Administrator can assign the inventory-manager role, Deny stock manage actions without the manage grant, Inventory-manager role grants stock-only management, View stock levels read-only as supervisor | 1, 2, 3 | (weak) App.test.tsx |
| 7 | Inventory guardrails hold: adjustment reason, no negative… | Adjust stock with a required reason, Block new movements for inactive materials, Concurrent issues cannot drive a location below zero, Prevent deleting a material that has movements, Reject an adjustment that would make the balance negative, Reject an adjustment without a reason, Reject an issue that would make the balance negative, Reject reusing an idempotency key with a different movement payload, Retry after timeout does not duplicate a movement | 1, 3 | (weak) OrderDetailPage.test.tsx, TransitionOrderUseCaseTest.kt |
| 8 | Stock movement history and derived levels survive an… | Reloads preserve movements and derived levels | 4 | — |
| 9 | Movement history is returned in bounded, stable cursor pages | Page through stock movements by cursor | 1 | — |

## Scenario coverage

- Scenarios: 27 total, 0 with detected test evidence, 6 with weak (token-match) evidence only, 21 without
- ~ `Create a material with a stable code` (@w1)
- ✗ `Administrator can assign the inventory-manager role` (@w1)
- ✗ `Inventory-manager role grants stock-only management` (@w1)
- ~ `List and filter materials` (@w1)
- ✗ `Post a stock receipt` (@w1)
- ✗ `Post a stock issue` (@w1)
- ✗ `Page through stock movements by cursor` (@w1)
- ✗ `Reject a movement with unknown material or location` (@w1)
- ~ `Reject a movement with non-positive quantity` (@w1)
- ✗ `Reject a movement with unsupported quantity precision` (@w1)
- ✗ `Require an idempotency key for movement writes` (@w1)
- ✗ `Post a movement from the stock screen` (@w2)
- ✗ `View stock levels read-only as supervisor` (@w2)
- ✗ `Show an empty stock workspace with a create path` (@w2)
- ~ `Adjust stock with a required reason` (@w3)
- ~ `Reject an adjustment without a reason` (@w3)
- ✗ `Reject an issue that would make the balance negative` (@w3)
- ✗ `Reject an adjustment that would make the balance negative` (@w3)
- ✗ `Block new movements for inactive materials` (@w3)
- ✗ `Retry after timeout does not duplicate a movement` (@w1)
- ✗ `Concurrent issues cannot drive a location below zero` (@w3)
- ✗ `Reject reusing an idempotency key with a different movement payload` (@w1)
- ✗ `Reloads preserve movements and derived levels` (@w4)
- ✗ `Every active material/location pair has a derived level` (@w5)
- ✗ `Keep stock levels scoped by location` (@w3)
- ✗ `Prevent deleting a material that has movements` (@w3)
- ~ `Deny stock manage actions without the manage grant` (@w3)

## Maturity coverage

- Tier: standard — floor met
- ✓ @m-failure — exercised by a @w3 scenario
- ✓ @m-ownership — exercised by a @w1 scenario
- ✓ @m-data — exercised by a @w4 scenario
- ✓ @m-ux — exercised by a @w2 scenario
- ✓ @m-outcome — exercised by a @w5 scenario

## TDD evidence

Ordered red → green → refactor steps recorded in the wave's
evidence bundle (`--tdd=` on `harness_evidence --action=step`).

- Wave 1: no bundle recorded
- Wave 2: no bundle recorded
- Wave 3: no bundle recorded
- Wave 4: no bundle recorded
- Wave 5: no bundle recorded

## Demo script (manual walkthrough)

1. **Create a material with a stable code** — run the app, perform the scenario, observe the outcome.
2. **Post a stock receipt** — run the app, perform the scenario, observe the outcome.
3. **Post a movement from the stock screen** — run the app, perform the scenario, observe the outcome.

## Gaps

- 21 scenario(s) lack detected test evidence — verify manually or add checks
- 6 scenario(s) have only weak token-match evidence — not proof; add scenario-named tests or record manual verification
- AC(s) AC1, AC2, AC3, AC4, AC5, AC6, AC7, AC8, AC9 lack strong test evidence — add tests or record ## Manual verification
- Wave(s) 1, 2, 3, 4, 5 lack TDD red→green→refactor evidence in their bundle — record --tdd= steps or re-run the wave under the TDD contract

Note: 'no evidence' means neither the scenario name nor a
token match was found in test files — verify by hand before
treating it as a real gap. '~' marks weak token-match evidence,
which is not proof: ship_loop finish requires strong test
evidence or a `## Manual verification` entry per AC.

## Manual verification

<!-- For ACs without strong automated evidence, one bullet per
     AC: `- AC <n> — <command/check run> → <observed result>`.
     Preserved across ship_validate reruns; the delivery auditor
     still verifies each claim. -->

Wave-one API evidence below is recorded here because the traceability scanner
does not index the project's `*IT.kt` integration-test filenames. This does
not claim the remaining later-wave scenarios are complete.

- AC 1 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` exercises material creation, filtering, and case-insensitive duplicate-code rejection.
- AC 2 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies receipts, issues, identical retries, and concurrent same-key submission create one movement.
- AC 3 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies typed errors for unknown material/location, invalid precision/quantity, and missing idempotency key.
- AC 6 — JDK 25 `./gradlew :api:test` → passed; `RoleAccessIT` and `StockInventoryIT` verify administrator role assignment and stock-only/read-only grants.
- AC 9 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies two-page cursor traversal, invalid cursors/limits, and generated OpenAPI metadata.

AC 4, AC 5, AC 7, and AC 8 include scenarios assigned to later waves and are
not accepted as complete by this wave-one evidence.

## Outcome follow-up

Optional; this is a post-release learning record, not a finish gate.
- Status: not yet measured
- Owner and review date: (record when known)
- Baseline / current: (record before release; do not invent)
- Target outcome indicator: (from SPEC.md's value contract)
- Adoption signal: (are users actually choosing it?)
- Cost / TCO note: (operating and adoption cost observed)
- Signal and observed result: (record after release; do not invent)
- Learning or next action: (record after review)