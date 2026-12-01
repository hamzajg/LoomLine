# Backlog: Order API resource boundaries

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

## US1 — As an API maintainer, I want quantity endpoints in a dedicated resource, so that quantity changes stay separate from the order lifecycle adapter
- Scenarios: @w1
- Size: S
- Notes: preserve the existing paths, DTOs, status codes, access checks, and integration-test behavior

## US2 — As an API maintainer, I want routing endpoints in a dedicated resource, so that routing changes stay separate from order and quantity adapters
- Scenarios: @w2
- Depends: US1
- Size: S
- Notes: preserve the existing paths, DTOs, status codes, access checks, and integration-test behavior
