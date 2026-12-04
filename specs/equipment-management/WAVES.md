# Waves — equipment-management

Each wave IS an iteration: a time-boxed, independently shippable
increment — one branch, one PR, green tests, demoable outcome.
Do not start wave N+1 until wave N merges.

## Wave 1 — iteration 1

Scenarios proven by this wave:
- Register a new machine and see it in the equipment list
- Filter equipment by type and status

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US1 | As a maintenance lead, I want to register a new machine, so that production can route against it | M | — | Equipment create with reference code, label, type, status |
| US2 | As a production planner, I want to list and filter equipment, so that I can find active machines for routing | S | — | Equipment list with type and status filters |

## Wave 2 — iteration 2

Scenarios proven by this wave:
- Deactivate a machine and exclude it from routing picklists
- Reject deleting equipment referenced by routing steps

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US3 | As a maintenance lead, I want to deactivate a machine, so that it is excluded from routing picklists during repair | M | US1 | Deactivate sets status INACTIVE; referenced equipment cannot be deleted |

## Wave 3 — iteration 3

Scenarios proven by this wave:
- Reactivate a machine after repair
- Maintenance lead manages equipment; planner views only
- Deny equipment manage without the manage grant

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US4 | As a maintenance lead, I want to reactivate a machine, so that it returns to routing picklists after repair | S | US3 | Reactivate sets status ACTIVE |
| US5 | As a production planner, I want to view equipment read-only, so that I can check machine status without changing it | S | — | Planner has equipment.view but not equipment.manage |
| US6 | As a maintenance lead, I want to manage equipment, so that I can keep the machine registry current | M | US1 | Maintenance lead has equipment.view and equipment.manage |
| US8 | As an administrator, I want to manage all equipment, so that I can oversee the equipment registry | S | US1 | Administrator has equipment.manage-all |

## Wave 4 — iteration 4

Scenarios proven by this wave:
- Equipment status survives application restart

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US7 | As a system, I want equipment status to survive application restart, so that routing decisions remain consistent | S | US1 | Durability verified after simulated restart |

## Wave 5 — iteration 5

Scenarios proven by this wave:
- Empty equipment list offers a create path and shows field errors on bad input

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US9 | As a user, I want an empty equipment state with a create path and clear field errors, so that I can start from zero and fix input mistakes | S | — | Empty state, create path, field-level validation errors |
