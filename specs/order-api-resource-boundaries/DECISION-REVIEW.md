# Decision review brief — Spec: Order API resource boundaries

- Source: `specs/order-api-resource-boundaries/SPEC.md (## Decisions)`
- Generated: 2026-12-01T06:04:12Z
- Detected type: api, ux
- Readiness: **READY** (6/6 record elements)
- This brief is input to judgment, not a verdict. The agent fills the scorecard after reading the code.

**Reversibility:** stated

## Domain contract on record (DOMAIN.md — verify against code)

# Domain model: Order API resource boundaries

> The domain contract for this feature (D019): ubiquitous language,
> bounded contexts, aggregates and invariants. Fill every section. `simple`
> tier means the feature introduces no NEW domain concepts — say so
> explicitly and name the owning context; it is not a blank file. Deeper
> tiers are checked semantically by the spec audit and wave reviewer.

**Tier:** simple

## Ubiquitous language

<!-- One entry per term this feature introduces or relies on. Use the SAME
     words in scenarios, stories, code and UI copy. -->

- **Order:** existing production order aggregate, owned by the Order context.
- **Quantity breakdown:** existing colour/size quantities for an order.
- **Routing sheet:** existing ordered production steps for an order.
- **Resource:** HTTP adapter that maps one capability's routes to the
  application service.

## Bounded contexts

<!-- Which context owns each concept; where translation is needed. -->

- **Order context:** owns order lifecycle, quantity breakdown, and routing
  behavior; this refactor introduces no domain concepts.
- The web adapter depends on `OrderApplicationService`; no new context
  dependency or translation boundary is introduced.
- No new concepts — all terms are borrowed from the existing Order context.

## Domain model

<!-- Only what this feature needs. Invariants are enforced at the boundary. -->

- The existing Order aggregate and its invariants are unchanged.
- No entities or value objects are added or changed.
- Existing application-service transactions remain the transaction boundary.

## Integration style

<!-- How this feature's context talks to the rest of the system. -->

- Existing synchronous resource-to-application-service calls are retained;
  no events are added.
- Existing persistence and consistency guarantees are unchanged.

## External translations

<!-- External systems/models entering this context and how they are
     translated — or an explicit "none". -->

- None — no external model or system is added by this adapter-only refactor.

**Alternatives on record (verify they are credible, not strawmen):**
- Keep all handlers in one class: the smallest change, but leaves the three
  capability groups coupled.
- Move quantity and routing handlers into dedicated resources: chosen;
  separates the two sub-capabilities while leaving the core resource intact.
- Split every endpoint into its own resource and add shared abstractions:
  more separation, but unnecessary class and abstraction overhead for this
  scope.
- Change or version the HTTP contract: possible independently, but would add
  client migration risk without helping this maintenance goal.

## Evidence signals (heuristic — verify before acting)

- `api/src/main/kotlin/com/loomline/order/adapter/web/OrderResource.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/order/adapter/web/OrderResource.kt` — 1 source file(s); not a domain path, so layering checks were skipped
- `api/src/main/kotlin/com/loomline/order/application/OrderApplicationService.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/order/application/OrderApplicationService.kt` — 1 source file(s); not a domain path, so layering checks were skipped
- `api/src/test/kotlin/com/loomline/order/adapter/web/OrderCompositionIT.kt` — no test file references this code (heuristic)
- `api/src/test/kotlin/com/loomline/order/adapter/web/OrderCompositionIT.kt` — 1 source file(s); not a domain path, so layering checks were skipped
- `api/src/test/kotlin/com/loomline/order/adapter/web/OrderRoutingIT.kt` — no test file references this code (heuristic)
- `api/src/test/kotlin/com/loomline/order/adapter/web/OrderRoutingIT.kt` — 1 source file(s); not a domain path, so layering checks were skipped

Inspected: `api/src/main/kotlin/com/loomline/order/adapter/web/OrderResource.kt`, `api/src/main/kotlin/com/loomline/order/application/OrderApplicationService.kt`, `api/src/test/kotlin/com/loomline/order/adapter/web/OrderCompositionIT.kt`, `api/src/test/kotlin/com/loomline/order/adapter/web/OrderRoutingIT.kt`, `api/src/test/kotlin/com/loomline/order/adapter/web/OrderQuantitiesAccessIT.kt`

The automated “no test file references this code” signals are heuristic
false positives for this adapter: the integration tests intentionally call
the public HTTP routes rather than instantiate `OrderResource`. They verify
quantity and routing response fields, status codes, validation failures, and
locked-order behavior.

## Design moves to test

- Is this a public contract or an implementation detail? Who depends on it?
- How will it version, and what is the backward-compatibility promise?
- Are errors part of the contract — consistent shape, codes, retry semantics — or an afterthought?
- Is the contract documented where consumers can find it (OpenAPI, AsyncAPI, schema registry, docs site), and is the doc generated from code or hand-maintained?
- Which fields and operations are stable vs experimental, and what is the deprecation path?
- Is authn/authz explicit per operation with least privilege, and is that visible in the docs?
- Are writes idempotent where clients can retry (idempotency keys, natural keys, upserts)?
- Which user journey does this serve, including empty, error, and slow states?
- What is the accessibility and keyboard path?
- Where does the UI hold state that belongs to the domain?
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
| Problem & forces | 3 | `OrderResource.kt` contains core, quantity, and routing handlers in one class; no incident or measured time-cost baseline exists. | Keep the goal structural and do not claim a quantified productivity gain. |
| Value & economics | 3 | SPEC.md targets three capability resources, 100% API test pass, and zero contract changes; source-only work adds no runtime or migration cost. | Treat reduced maintenance effort as a hypothesis; use the PR review as the stated check. |
| Alternatives & tradeoffs | 4 | D1 compares one class, two capability resources, and a full split; D2 records contract stability and reversibility. | Keep the smallest useful boundary; do not introduce a shared base class. |
| Domain fit (DDD) | 4 | DOMAIN.md keeps the Order context and `OrderApplicationService` transaction boundary unchanged. | Keep routing, validation, and transaction logic in existing use cases. |
| Architecture & boundaries | 4 | `OrderResource.kt` is an HTTP adapter; `OrderApplicationService.kt` is the existing use-case/transaction boundary. | Preserve explicit per-operation `AccessPolicy.require` checks and route mappings when moving handlers. |
| Testable design | 5 | `OrderCompositionIT` covers quantity reads/writes, validation, and locked state; `OrderQuantitiesAccessIT` covers supervisor read/write authorization; `OrderRoutingIT` covers routing reads/writes, unknown phases, and locked state. | Run the relevant integration tests, then the full API test task after each wave. |
| Craftsmanship | 4 | Two small, independently reviewable resource extractions; existing endpoint tests exercise the public contract. | Avoid DTO or use-case changes; retain explicit route annotations and error behavior. |
| Decision record | 4 | D1/D2 state options, tradeoffs, reversibility, and revisit triggers. | Engineering owner must confirm the review before merge; no specific individual is assigned in the spec. |

## Verdict (agent fills)

```
VERDICT: ACCEPT
STEELMAN: The change is a narrow, reversible adapter refactor: the current
resource owns three distinct endpoint capabilities, while existing HTTP
integration tests already protect their observable contracts. Two sequential
resource extractions reduce handler coupling without changing routes, domain
logic, transactions, or dependencies.
SMALLEST NEXT STEP: Move only quantity GET/PUT handlers in wave 1, retaining
their explicit route and read/write authorization checks; run the existing
quantity integration tests before proceeding.
REVISIT TRIGGER: Reopen the boundary if route registration or any quantity or
routing path, payload, status, validation, or authorization behavior changes,
or if follow-up maintenance still requires edits across all resource classes.
```

Review completed against the source and integration tests. The verdict is
advisory; it does not waive regression checks or human review.
