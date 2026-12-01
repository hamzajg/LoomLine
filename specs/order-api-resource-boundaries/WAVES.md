# Waves — order-api-resource-boundaries

Each wave IS an iteration: a time-boxed, independently shippable
increment — one branch, one PR, green tests, demoable outcome.
Do not start wave N+1 until wave N merges.

## Wave 1 — iteration 1

Scenarios proven by this wave:
- Set the colour-size breakdown of an order
- Read the breakdown of an order

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US1 | As an API maintainer, I want quantity endpoints in a dedicated resource, so that quantity changes stay separate from the order lifecycle adapter | S | — | preserve the existing paths, DTOs, status codes, access checks, and integration-test behavior |

## Wave 2 — iteration 2

Scenarios proven by this wave:
- Reject routing with unknown phase

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US2 | As an API maintainer, I want routing endpoints in a dedicated resource, so that routing changes stay separate from order and quantity adapters | S | US1 | preserve the existing paths, DTOs, status codes, access checks, and integration-test behavior |
