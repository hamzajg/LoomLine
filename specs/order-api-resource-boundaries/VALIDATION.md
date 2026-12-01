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

- Wave 1: no bundle recorded
- Wave 2: red→green→refactor ✓

## Demo script (manual walkthrough)

1. **Set the colour-size breakdown of an order** — run the app, perform the scenario, observe the outcome.

## Gaps

- 3 scenario(s) have only weak token-match evidence — not proof; add scenario-named tests or record manual verification
- Wave(s) 1 lack TDD red→green→refactor evidence in their bundle — record --tdd= steps or re-run the wave under the TDD contract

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

- AC 1 — Wave 1 ran `./gradlew :api:test --rerun-tasks` with JDK 25 and focused `OrderCompositionIT` and `OrderQuantitiesAccessIT` checks passed; PR #46's API and Web CI passed after merge at `78a5318`. The original TDD bundle records red/green/refactor, but its commit binding points to `a7c2656`, which is not an ancestor of the squash merge; this limitation is recorded in `LOOP.state.json`.
- AC 2 — Wave 2 bundle `20261201T120631Z-78a5318`: `OrderRoutingIT` failed as expected with routing handlers absent, passed after extraction, and the final `./gradlew :api:test --rerun-tasks` passed with JDK 25; `harness_evidence --action=verify` reported OK. The validator does not scan `*IT.kt` filenames, so this is recorded as manual verification.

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