# Validation — order-api-resource-boundaries

## Traceability

| AC | Criterion | Scenarios | Wave(s) | Test evidence |
|----|-----------|-----------|---------|---------------|
| 1 | Quantity reads and writes keep their existing route and… | Read the breakdown of an order, Set the colour-size breakdown of an order | 1 | (weak) CataloguePage.test.tsx, CatalogueUseCaseTest.kt |
| 2 | Invalid routing writes keep their existing validation… | Reject routing with unknown phase | 2 | (weak) CatalogueUseCaseTest.kt, CreateOrderUseCaseTest.kt |

## Scenario coverage

- Scenarios: 3 total, 0 with detected test evidence, 3 with weak (token-match) evidence only, 0 without
- ~ `Set the colour-size breakdown of an order` (@w1)
- ~ `Read the breakdown of an order` (@w1)
- ~ `Reject routing with unknown phase` (@w2)

## Maturity coverage

- Tier: simple — floor met
- ✓ @m-failure — exercised by a @w2 scenario
- N/A @m-ownership — resource boundaries change, but authorization rules do not; existing role tests remain regression checks.
- ✓ @m-data — exercised by a @w1 scenario
- N/A @m-ux — no frontend or user-facing interaction changes.
- N/A @m-outcome — no business outcome changes; this is a behavior-preserving maintenance refactor.

## TDD evidence

Ordered red → green → refactor steps recorded in the wave's
evidence bundle (`--tdd=` on `harness_evidence --action=step`).

- Wave 1: red→green→refactor ✓
- Wave 2: red→green→refactor ✓

## Demo script (manual walkthrough)

1. **Set the colour-size breakdown of an order** — run the app, perform the scenario, observe the outcome.

## Gaps

- 3 scenario(s) have only weak token-match evidence — not proof; add scenario-named tests or record manual verification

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

- AC 1 — Bundle `20261201T125406Z-ab260e4`: `OrderCompositionIT` failed as expected with the quantity paths unavailable, passed after restoration, and the full JDK 25 `:api:test --rerun-tasks` suite passed; bundle verification was OK on merged commit `ab260e4`. PR #46 API and Web CI passed.
- AC 2 — Bundle `20261201T125518Z-ab260e4`: `OrderRoutingIT` failed as expected with the routing paths unavailable, passed after restoration, and the full JDK 25 `:api:test --rerun-tasks` suite passed; bundle verification was OK on merged commit `ab260e4`. PR #47 API and Web CI passed. The validator does not scan `*IT.kt` filenames, so this is recorded as manual verification.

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