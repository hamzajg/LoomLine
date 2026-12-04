# Validation — equipment-management

## Traceability

| AC | Criterion | Scenarios | Wave(s) | Test evidence |
|----|-----------|-----------|---------|---------------|
| 1 | Authorized users can register and list/filter equipment… | Filter equipment by type and status, Register a new machine and see it in the equipment list | 1 | (weak) CreateOrderUseCaseTest.kt, OrdersPage.test.tsx |
| 2 | Authorized users can deactivate and reactivate equipment… | Deactivate a machine and exclude it from routing picklists, Reject deleting equipment referenced by routing steps | 2 | — |
| 3 | Equipment referenced by routing steps cannot be deleted… | Deactivate a machine and exclude it from routing picklists, Reject deleting equipment referenced by routing steps | 2 | — |
| 4 | Equipment status changes are durable and visible after… | Equipment status survives application restart | 4 | — |
| 5 | Authorization: planners view equipment; maintenance leads… | Deny equipment manage without the manage grant, Maintenance lead manages equipment; planner views only, Reactivate a machine after repair | 3 | — |
| 6 | Empty equipment state offers a create path and shows field… | Empty equipment list offers a create path and shows field errors on bad input | 5 | — |

## Scenario coverage

- Scenarios: 9 total, 0 with detected test evidence, 2 with weak (token-match) evidence only, 7 without
- ~ `Register a new machine and see it in the equipment list` (@w1)
- ~ `Filter equipment by type and status` (@w1)
- ✗ `Deactivate a machine and exclude it from routing picklists` (@w2)
- ✗ `Reject deleting equipment referenced by routing steps` (@w2)
- ✗ `Reactivate a machine after repair` (@w3)
- ✗ `Maintenance lead manages equipment; planner views only` (@w3)
- ✗ `Deny equipment manage without the manage grant` (@w3)
- ✗ `Equipment status survives application restart` (@w4)
- ✗ `Empty equipment list offers a create path and shows field errors on bad input` (@w5)

## Maturity coverage

- Tier: standard — floor met
- ✓ @m-failure — exercised by a @w2 scenario
- ✓ @m-ownership — exercised by a @w3 scenario
- ✓ @m-data — exercised by a @w1 scenario
- ✓ @m-ux — exercised by a @w5 scenario
- ✓ @m-outcome — exercised by a @w4 scenario

## TDD evidence

Ordered red → green → refactor steps recorded in the wave's
evidence bundle (`--tdd=` on `harness_evidence --action=step`).

- Wave 1: red→green→refactor ✓
- Wave 2: red→green→refactor ✓
- Wave 3: red→green→refactor ✓
- Wave 4: red→green→refactor ✓
- Wave 5: red→green→refactor ✓

## Demo script (manual walkthrough)

1. **Register a new machine and see it in the equipment list** — run the app, perform the scenario, observe the outcome.

## Gaps

- 7 scenario(s) lack detected test evidence — verify manually or add checks
- 2 scenario(s) have only weak token-match evidence — not proof; add scenario-named tests or record manual verification

Note: 'no evidence' means neither the scenario name nor a
token match was found in test files — verify by hand before
treating it as a real gap. '~' marks weak token-match evidence,
which is not proof: ship_loop finish requires strong test
evidence or a `## Manual verification` entry per AC.

## Manual verification

- AC1 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.create and list equipment'` → 201 Created, equipment listed with correct reference code, label, type, status, locationNote
- AC2 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.deactivate and reactivate equipment'` → deactivate returns INACTIVE, excluded from ACTIVE picklist; reactivate returns ACTIVE
- AC3 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.reject deleting equipment referenced by routing steps'` → 409 conflict, equipment retained with status ACTIVE
- AC4 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.equipment status survives application restart'` → INACTIVE status persists after fresh EntityManager (simulated restart)
- AC5 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.maintenance lead manages equipment'` → maintenance lead can create/deactivate/reactivate; planner (class-level @TestSecurity) can view but not manage
- AC6 — `./gradlew :api:test --tests 'com.loomline.equipment.adapter.web.EquipmentInventoryIT.empty equipment state offers create path and field errors'` → empty list returns [], create works from empty state, bad input returns 400 with fieldErrors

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