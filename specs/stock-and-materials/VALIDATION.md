# Validation — stock-and-materials

## Traceability

| AC | Criterion | Scenarios | Wave(s) | Test evidence |
|----|-----------|-----------|---------|---------------|
| 1 | Authorized managers can create and list/filter material… | Create a material with a stable code, List and filter materials | 1 | (weak) App.test.tsx, CataloguePage.test.tsx |
| 2 | Authorized managers can post receipts and issues that move… | Post a stock issue, Post a stock receipt, Retry after timeout does not duplicate a movement | 1 | (weak) App.test.tsx |
| 3 | Invalid movements are rejected with typed errors and… | Reject a movement with non-positive quantity, Reject a movement with unknown material or location, Reject a movement with unsupported quantity precision, Require an idempotency key for movement writes | 1 | (weak) App.test.tsx, CreateOrderUseCaseTest.kt |
| 4 | Stock levels are derived for every active material/location… | Every active material/location pair has a derived level, Keep stock levels scoped by location | 3, 5 | — |
| 5 | Managers can work materials, movements, and levels from the… | Post a movement from the stock screen, Show an empty stock workspace with a create path | 2 | App.test.tsx |
| 6 | Administrators can assign the inventory-manager role; it… | Administrator can assign the inventory-manager role, Deny stock manage actions without the manage grant, Inventory-manager role grants stock-only management, View stock levels read-only as supervisor | 1, 2, 3 | App.test.tsx |
| 7 | Inventory guardrails hold: adjustment reason, no negative… | Adjust stock with a required reason, Block new movements for inactive materials, Concurrent issues cannot drive a location below zero, Prevent deleting a material that has movements, Reject an adjustment that would make the balance negative, Reject an adjustment without a reason, Reject an issue that would make the balance negative, Reject reusing an idempotency key with a different movement payload, Retry after timeout does not duplicate a movement | 1, 3 | App.test.tsx |
| 8 | Stock movement history and derived levels survive an… | Reloads preserve movements and derived levels | 4 | — |
| 9 | Movement history is returned in bounded, stable cursor pages | Page through stock movements by cursor | 1 | (weak) App.test.tsx |

## Scenario coverage

- Scenarios: 27 total, 5 with detected test evidence, 9 with weak (token-match) evidence only, 13 without
- ~ `Create a material with a stable code` (@w1)
- ✗ `Administrator can assign the inventory-manager role` (@w1)
- ~ `Inventory-manager role grants stock-only management` (@w1)
- ~ `List and filter materials` (@w1)
- ~ `Post a stock receipt` (@w1)
- ~ `Post a stock issue` (@w1)
- ~ `Page through stock movements by cursor` (@w1)
- ✗ `Reject a movement with unknown material or location` (@w1)
- ~ `Reject a movement with non-positive quantity` (@w1)
- ✗ `Reject a movement with unsupported quantity precision` (@w1)
- ✗ `Require an idempotency key for movement writes` (@w1)
- ✓ `Post a movement from the stock screen` (@w2)
- ✓ `View stock levels read-only as supervisor` (@w2)
- ✓ `Show an empty stock workspace with a create path` (@w2)
- ✓ `Adjust stock with a required reason` (@w3)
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
- ✓ `Prevent deleting a material that has movements` (@w3)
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

- Wave 1: red→green→refactor ✓
- Wave 2: red→green→refactor ✓
- Wave 3: red→green→refactor ✓
- Wave 4: red→green→refactor ✓
- Wave 5: red→green→refactor ✓

## Demo script (manual walkthrough)

1. **Create a material with a stable code** — run the app, perform the scenario, observe the outcome.
2. **Post a stock receipt** — run the app, perform the scenario, observe the outcome.
3. **Post a movement from the stock screen** — run the app, perform the scenario, observe the outcome.

## Gaps

- 13 scenario(s) lack detected test evidence — verify manually or add checks
- 9 scenario(s) have only weak token-match evidence — not proof; add scenario-named tests or record manual verification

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

Wave 1 and Wave 3 API evidence below is recorded here because the traceability
scanner does not index the project's `*IT.kt` integration-test filenames.
This does not claim that later-wave scenarios are complete.

- AC 1 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` exercises material creation, filtering, and case-insensitive duplicate-code rejection.
- AC 2 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies receipts, issues, identical retries, and concurrent same-key submission create one movement.
- AC 3 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies typed errors for unknown material/location, invalid precision/quantity, and missing idempotency key.
- AC 6 — JDK 25 `./gradlew :api:test` → passed; `RoleAccessIT` and `StockInventoryIT` verify administrator role assignment, stock-only/read-only grants, and Wave 3 lifecycle writes denied to a supervisor without `stock.manage`.
- AC 9 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` verifies two-page cursor traversal, invalid cursors/limits, and generated OpenAPI metadata.
- AC 7 — JDK 25 `./gradlew :api:test` → passed (139 API tests); `StockInventoryIT` verifies adjustment reason and signed quantity, missing-reason rejection, negative issue/adjustment rejection, inactive-material rejection with history retained, concurrent issue protection, typed delete conflict, lifecycle/delete race handling, and manage authorization.

Wave 3 also verifies the `Keep stock levels scoped by location` scenario in
`StockInventoryIT`; this proves independent MAIN/SECONDARY balances only. Wave 5
verifies every-active-material/location coverage (all 8 pairs with correct
quantities).
Wave 3's red test is a post-implementation replay against the Wave 2 baseline;
it proves the new assertions fail before the change and pass afterward, but
does not establish the original test-authoring chronology.
- AC 4 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` (`every active material location pair has a derived level`) verifies all 8 active material/location pairs have derived levels, with zero balances for pairs without movements and correct sums for pairs with movements.
- AC 8 — JDK 25 `./gradlew :api:test` → passed; `StockInventoryIT` (`movements and levels persist after application restart`) verifies a posted receipt and its derived level remain readable after a simulated restart (data durably stored in PostgreSQL via Panache entities).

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