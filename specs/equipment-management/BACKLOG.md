# Backlog: equipment-management

Items are USER STORIES in the parseable format below — keep the heading
shape `## US<n> — <story>` and the field lines intact so `wave_plan` can
parse them. Write the story as: "As a <role>, I want <goal>, so that
<value>" — the title after the dash IS the story.

```
## US<n> — As a <role>, I want <goal>, so that <value>
- Scenarios: @w1, @w2
- Depends: US1, US3        (optional; omit for wave-1 items)
- Size: S|M|L
- Notes: <one line>
```

Order stories by user value; dependencies express technical order only.

## US1 — As a maintenance lead, I want to register a new machine, so that production can route against it
- Scenarios: @w1
- Size: M
- Notes: Equipment create with reference code, label, type, status

## US2 — As a production planner, I want to list and filter equipment, so that I can find active machines for routing
- Scenarios: @w1
- Size: S
- Notes: Equipment list with type and status filters

## US3 — As a maintenance lead, I want to deactivate a machine, so that it is excluded from routing picklists during repair
- Scenarios: @w2
- Depends: US1
- Size: M
- Notes: Deactivate sets status INACTIVE; referenced equipment cannot be deleted

## US4 — As a maintenance lead, I want to reactivate a machine, so that it returns to routing picklists after repair
- Scenarios: @w3
- Depends: US3
- Size: S
- Notes: Reactivate sets status ACTIVE

## US5 — As a production planner, I want to view equipment read-only, so that I can check machine status without changing it
- Scenarios: @w3
- Size: S
- Notes: Planner has equipment.view but not equipment.manage

## US6 — As a maintenance lead, I want to manage equipment, so that I can keep the machine registry current
- Scenarios: @w3
- Depends: US1
- Size: M
- Notes: Maintenance lead has equipment.view and equipment.manage

## US7 — As a system, I want equipment status to survive application restart, so that routing decisions remain consistent
- Scenarios: @w4
- Depends: US1
- Size: S
- Notes: Durability verified after simulated restart

## US8 — As an administrator, I want to manage all equipment, so that I can oversee the equipment registry
- Scenarios: @w3
- Depends: US1
- Size: S
- Notes: Administrator has equipment.manage-all

## US9 — As a user, I want an empty equipment state with a create path and clear field errors, so that I can start from zero and fix input mistakes
- Scenarios: @w5
- Size: S
- Notes: Empty state, create path, field-level validation errors
