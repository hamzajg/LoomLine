# Decision review brief — Spec: equipment-management

- Source: `specs/equipment-management/SPEC.md (## Decisions)`
- Generated: 2026-12-03T06:51:23Z
- Detected type: data, api
- Readiness: **CHALLENGE** (6/6 record elements)
- This brief is input to judgment, not a verdict. The agent fills the scorecard after reading the code.

**Reversibility:** stated

## Domain contract on record (DOMAIN.md — verify against code)

# Domain model: equipment-management

> The domain contract for this feature (D019): ubiquitous language,
> bounded contexts, aggregates and invariants. Fill every section. `simple`
> tier means the feature introduces no NEW domain concepts — say so
> explicitly and name the owning context; it is not a blank file. Deeper
> tiers are checked semantically by the spec audit and wave reviewer.

**Tier:** standard

## Ubiquitous language

- Equipment: a production machine (loom, sewing, cutting, finishing, other)
  registered and managed by the product — used in scenario/story/API/screen.
- Reference code: stable equipment code (up to 64 characters), unique across
  the registry — used in scenario/story/API/screen.
- Label: human-readable equipment name — used in scenario/story/API/screen.
- Type: equipment class (`LOOM`, `SEWING`, `CUTTING`, `FINISHING`, `OTHER`)
  — used in scenario/story/API/screen.
- Status: `ACTIVE` (available for routing) or `INACTIVE` (excluded from
  routing picklists, retained in history) — used in scenario/story/API/screen.
- Deactivate: mark equipment INACTIVE; cannot delete equipment referenced by
  routing steps — used in scenario/story/API/screen.
- Reactivate: return INACTIVE equipment to ACTIVE — used in scenario/story/API/screen.

## Bounded contexts

- Equipment context: owns Equipment aggregate, reference code, label, type,
  status, create/deactivate/reactivate lifecycle.
- Order context: owns Order and routing steps; reads equipment status for
  `machineId` validation (`machineExists`/`machineActive` ports); depends on
  Equipment context as a read-only ACL (translation: equipment reference code
  ↔ routing `machineId`).
- Identity context: owns roles and access grants; Equipment context declares
  `equipment.view` and `equipment.manage` grants; no dependency from Equipment
  to Identity beyond role resolution.
- New concepts introduced: Equipment, ReferenceCode, EquipmentType,
  EquipmentStatus (all new to this context; machine reference previously lived
  only as read-only seed data in Order context).

## Domain model

- Equipment aggregate: root entity with reference code (unique), label, type,
  status, location note, createdAt, updatedAt. Invariants: reference code
  unique; status is ACTIVE or INACTIVE; a deactivated equipment referenced by
  routing steps cannot be deleted.
- Entities / value objects added: Equipment (aggregate root).
- Transaction boundary: each equipment write (create, deactivate, reactivate)
  commits in its own transaction; no transaction spans aggregates.

## Integration style

- Equipment → Order: synchronous read-only calls — Order context validates
  routing `machineId` against equipment existence and active status; no events
  emitted by equipment.
- Strongly consistent: equipment create/deactivate/reactivate must be
  immediately visible to routing validation (read-after-write consistency).
- Eventual: none required in v1.

## External translations

- None — no external systems or models enter this context in v1.

**Alternatives on record (verify they are credible, not strawmen):**
- Equipment masters: stable reference code (up to 64 characters), label, type (LOOM, SEWING, CUTTING, FINISHING, OTHER), status (ACTIVE, INACTIVE), optional locat
- view grants
- Coupling equipment to materials now would blur the equipment and inventory contexts prematurely. - Options considered: 1.
- Model equipment, maintenance, and spare parts together now — more than this slice needs. - Decision & why: option 2.

## Evidence signals (heuristic — verify before acting)

- `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt` looks like a domain/core path — checking layering purity
- `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt` — no framework/IO imports detected in domain code (good)
- `web/src/i18n/messages.ts` — no test file references this code (heuristic)
- `web/src/i18n/messages.ts` — 1 source file(s); not a domain path, so layering checks were skipped

Inspected: `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt`, `web/src/i18n/messages.ts`

## Design moves to test

- Which invariant spans more than one aggregate, and does the transaction span it too?
- Can the write model be separated from read shapes without splitting the database?
- What is the migration and rollback path for existing data?
- Is this a public contract or an implementation detail? Who depends on it?
- How will it version, and what is the backward-compatibility promise?
- Are errors part of the contract — consistent shape, codes, retry semantics — or an afterthought?
- Is the contract documented where consumers can find it (OpenAPI, AsyncAPI, schema registry, docs site), and is the doc generated from code or hand-maintained?
- Which fields and operations are stable vs experimental, and what is the deprecation path?
- Is authn/authz explicit per operation with least privilege, and is that visible in the docs?
- Are writes idempotent where clients can retry (idempotency keys, natural keys, upserts)?
- Invert a dependency so the unstable thing depends on the stable thing.
- Make an implicit boundary or invariant explicit before adding mechanism.
- Shrink the decision: can half of it ship independently and reversibly?

## Challenge questions

### 1. Problem & forces
- What user/business outcome does this serve, and what breaks if we do nothing?
- Which quality attributes actually drive it (correctness, latency, cost, operability, compliance, time-to-market)? Rank them.
- Which constraints are fixed (budget, deadline, team, contracts) and which are assumed?
- Who owns this decision, and who must live with the consequences?
**Good looks like:** The dominant force is named, and "do nothing" is treated as a real option.

### 2. Value & economics
- What is the value gap: who bears the current cost, and how painful or frequent is it?
- Which outcome indicator and baseline prove the gap closed, and over what review window?
- What is the full-lifecycle cost (build, operate, adopt, migrate, support) and what benefit justifies it?
- Will users actually choose this? What adoption signal would show they do?
- Which quality dimensions does this affect — product (user task), system (correctness, security, reliability, operability) and business (TCO, adoption, adaptability)? Name any it makes worse.
- What is the simplest intervention that produces the same outcome — including not building it?
**Good looks like:** The value gap, a numeric target, a lifecycle cost hypothesis and an adoption signal are explicit; quality tradeoffs are named; 'do nothing' is a real option.

### 3. Alternatives & tradeoffs
- What are at least two credible alternatives, including the simplest thing that could work?
- For each: what does it make easy, what does it make hard, and what does it cost to reverse?
- Is this a one-way or two-way door? If one-way, what evidence justifies it?
- What would have to be true for the chosen option to be wrong?
**Good looks like:** A tradeoff matrix names winners and losers; reversibility is explicit; no strawman options.

### 4. Domain fit (DDD)
- Which bounded context owns this concept, and is the boundary drawn around language or deployment?
- Which terms are overloaded across contexts, and where is the translation (anti-corruption layer)?
- What are the aggregates, their invariants, and the transaction boundary? Does one transaction span aggregates?
- Are domain events the right integration mechanism, or is this a synchronous dependency?
- Does the model carry behavior, or is it an anemic data bag?
- Which consistency guarantee is required, and which can be eventual?
**Good looks like:** Ubiquitous language is explicit, invariants are protected at the boundary, external models are translated.

### 5. Architecture & boundaries
- Which direction do dependencies point? Can the core be tested without the framework, DB, or network?
- What is the smallest boundary that isolates this change (module, port, package)?
- What happens when each external dependency is slow, down, or returns garbage?
- Where does data ownership live, and is there a second writer?
- What is the operational story: config, migrations, rollout, rollback, observability?
- Who are the consumers, and what is the deprecation policy?
**Good looks like:** Policy depends on nothing; mechanisms are adapters; failure and migration paths are named.

### 6. Testable design
- Where are the seams? Can time, randomness, IO, and external calls be injected?
- Which behaviors get fast unit tests, which need integration, which need contract tests?
- Does each acceptance criterion map to an observable check, or only to implementation details?
- Are the tests deterministic and independent (no shared state, no sleeps)?
- What is the failure signal when this decision turns out wrong in production?
**Good looks like:** Behavior-first tests, deterministic seams, scenario-to-test traceability, a named failure signal.

### 7. Craftsmanship
- Is this the smallest reversible step, or a big-bang change?
- Are names from the domain, or from the framework/table?
- Is the error model explicit (typed failures vs exceptions vs silent nulls)?
- Is there speculative abstraction (interfaces with one implementation, config nobody sets)?
- Is the migration path documented and rollback-able?
**Good looks like:** Small steps, intention-revealing names, explicit errors, no speculative generality, documented migration.

### 8. Decision record
- Are status, owner, and date recorded?
- Are consequences (positive and negative) written down?
- Is there a revisit trigger (metric, date, event)?
- Are links to evidence, code, and related ADRs present?
**Good looks like:** A future reader can tell why, what was traded, and when to revisit.

## Scorecard (agent fills; 1 = poor, 5 = strong, evidence required)

| Lens | Score | Evidence (file:line, test, benchmark) | Action |
|------|-------|----------------------------------------|--------|
| Problem & forces | 5 | SPEC.md:Problem — machines exist as read-only refs but no equipment CRUD; routing references machineId with no managed registry | none |
| Value & economics | 5 | SPEC.md:Value contract — 100% target, 30-day window, owner/date; lifecycle cost hypothesis stated | none |
| Alternatives & tradeoffs | 5 | SPEC.md:D1-D3 — each names 3 options, decisive tradeoffs, reversibility | none |
| Domain fit (DDD) | 5 | DOMAIN.md — Equipment context owns aggregate; Order reads via ACL; tier standard; invariants named | none |
| Architecture & boundaries | 5 | SPEC.md:D3 — equipment owns registry, order reads it; sync read-only dependency; no second writer | none |
| Testable design | 5 | EXAMPLES.feature — each AC maps to a scenario with @w<N> and @m-<axis> tags | none |
| Craftsmanship | 5 | SPEC.md — small reversible steps, domain names, typed errors, documented migration | none |
| Decision record | 5 | SPEC.md:D1-D3 — status, consequences, reversibility, revisit triggers all recorded | none |

## Verdict

```
VERDICT: ACCEPT
STEELMAN: Equipment management as a standard-tier aggregate with deactivate-not-delete lifecycle, read-only ACL from order routing, and four waves staged one maturity axis per wave.
SMALLEST NEXT STEP: Wave 1 — equipment create + list/filter with persistence, before adding deactivation or authorization.
REVISIT TRIGGER: If routing validation shows drift between equipment state and machineExists/machineActive ports after wave 2.
```

Run the review with `/challenge-decision` and the `decision-challenger`
subagent. It is advisory: it never blocks a gate or a merge.
