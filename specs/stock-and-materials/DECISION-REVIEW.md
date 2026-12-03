# Decision review brief — Spec: stock-and-materials

- Source: `specs/stock-and-materials/SPEC.md (## Decisions)`
- Generated: 2026-12-02T08:51:19Z
- Detected type: api, data
- Readiness: **CHALLENGE** (6/6 record elements)
- This brief is input to judgment, not a verdict. The agent fills the scorecard after reading the code.

**Reversibility:** stated

## Domain contract on record (DOMAIN.md — verify against code)

# Domain model: stock-and-materials

> The domain contract for this feature (D019): ubiquitous language,
> bounded contexts, aggregates and invariants. Fill every section. `simple`
> tier means the feature introduces no NEW domain concepts — say so
> explicitly and name the owning context; it is not a blank file. Deeper
> tiers are checked semantically by the spec audit and wave reviewer.

**Tier:** standard

The feature introduces a new inventory bounded context (materials, locations,
movements, levels) with real invariants, but it does not reshape the existing
order, catalogue, routing, or identity contexts.

## Ubiquitous language

- Material: a stocked raw input such as thread, supply, or fabric — used in
  material CRUD, movements, levels, and stock screens.
- Material kind: `THREAD`, `SUPPLY`, or `FABRIC` — used in material validation
  and filters.
- Stock location: a seeded place where stock is held, such as `MAIN` or
  `SECONDARY` — used as the location half of every movement and level.
- Stock movement: one immutable record of stock entering, leaving, or being
  corrected — used in the movement ledger, audit, and request-retry contract.
- Movement type: `RECEIPT`, `ISSUE`, or `ADJUSTMENT` — used in movement
  validation and UI labels.
- Quantity: positive amount for `RECEIPT` and `ISSUE`; non-zero signed delta
  for `ADJUSTMENT`; `kg` and `m` allow up to three decimals, while `pcs` is
  integral — used in movement payloads and level math.
- Adjustment reason: mandatory explanation for `ADJUSTMENT` — used in
  correction workflows and audit.
- Stock level: derived balance for one material at one location — used in
  level reads and availability checks.
- Active material: a material that may receive new movements — used in
  validation and deactivate flows.
- Inventory manager: a user with the dedicated `inventory-manager` realm role
  — used for stock-only management and navigation.
- Manage grant: permission to create materials and post movements — used in
  authorization and UI controls; granted for stock to administrators and
  inventory managers only.
- View grant: permission to read materials, movements, and levels — used in
  authorization and navigation.

## Bounded contexts

- Inventory context owns materials, stock locations, stock movements, and
  derived stock levels. It is the only writer of stock truth in this feature.
- Identity/access context owns roles and section grants. Inventory depends on
  it for `stock.view` / `stock.manage` decisions; it does not own user records.
  The `inventory-manager` role grants stock view/manage only; administrators
  retain all grants, while planners and supervisors remain stock view-only.
- Production catalogue context owns sellable articles, colours, sizes, and
  routing reference data. It remains separate from raw-material inventory.
- Order/production context owns orders, composition, lifecycle, and routing.
  It does not consume stock in v1.
- Context map: Inventory → Identity is a synchronous authorization dependency.
  Inventory has no dependency on Orders in v1; a future BOM/consumption
  feature must translate order demand into material movements explicitly.
- New concepts introduced: material, stock location, stock movement, movement
  type, adjustment reason, stock level, and the stock-only inventory-manager
  role. Locations are borrowed reference data expanded into a first-class
  inventory key.

## Domain model

- Material aggregate: identity (id, code, label, kind, unit, optional supplier
  reference, active flag). Invariants: code is 1–128 characters and unique
  case-insensitively, kind is one of the declared values, unit is non-blank,
  inactive materials reject new movements but remain readable.
- StockMovement entity: immutable ledger row (id, material, location,
  movement type, quantity/delta, reason, actor, idempotency key, created_at).
  Actor + key is unique; an identical normalized payload replays the original
  result, while a different payload

**Alternatives on record (verify they are credible, not strawmen):**
- D1/D2 compare mutable balances and signed deltas with an append-only typed
  ledger and derived levels (`SPEC.md:156-196`).
- D3/D4 keep materials separate from sellable articles and locations seeded
  as reference data (`SPEC.md:199-234`).
- D5 chooses generated REST/OpenAPI over hand-maintained docs or unused
  messaging (`SPEC.md:236-254`).
- D6-D9 record the owner-approved movement, access, level-coverage, and
  precision rules (`SPEC.md:255-342`).
- D10/D11 compare duplicate-prone retries and coarse locking with durable
  actor-scoped idempotency and per-material serialization
  (`SPEC.md:343-397`).
- D12 compares unbounded results and offsets with bounded keyset pagination
  (`SPEC.md:398-416`).

## Evidence signals (heuristic — verify before acting)

- `api/src/main/kotlin/com/loomline/stock/domain/StockInventory.kt` looks like a domain/core path — checking layering purity
- `api/src/main/kotlin/com/loomline/stock/domain/StockInventory.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/stock/domain/StockInventory.kt` — no framework/IO imports detected in domain code (good)
- `api/src/main/kotlin/com/loomline/stock/adapter/web/StockResource.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/stock/adapter/web/StockResource.kt` — 1 source file(s); not a domain path, so layering checks were skipped
- `api/src/main/kotlin/com/loomline/stock/adapter/persistence/StockStoreAdapter.kt` — no test file references this code (heuristic)
- `api/src/main/kotlin/com/loomline/stock/adapter/persistence/StockStoreAdapter.kt` — 1 source file(s); not a domain path, so layering checks were skipped
- `api/src/test/kotlin/com/loomline/stock/adapter/web/StockInventoryIT.kt` — no test file references this code (heuristic)
- `api/src/test/kotlin/com/loomline/stock/adapter/web/StockInventoryIT.kt` — 1 source file(s); not a domain path, so layering checks were skipped

Inspected: `api/src/main/kotlin/com/loomline/stock/domain/StockInventory.kt`, `api/src/main/kotlin/com/loomline/stock/adapter/web/StockResource.kt`, `api/src/main/kotlin/com/loomline/stock/adapter/persistence/StockStoreAdapter.kt`, `api/src/test/kotlin/com/loomline/stock/adapter/web/StockInventoryIT.kt`

The code-signal scanner does not discover `*IT.kt` files as test evidence.
The stock and role integration tests were run directly; this heuristic is not
treated as a missing-test finding.

## Design moves to test

- Is this a public contract or an implementation detail? Who depends on it?
- How will it version, and what is the backward-compatibility promise?
- Are errors part of the contract — consistent shape, codes, retry semantics — or an afterthought?
- Is the contract documented where consumers can find it (OpenAPI, AsyncAPI, schema registry, docs site), and is the doc generated from code or hand-maintained?
- Which fields and operations are stable vs experimental, and what is the deprecation path?
- Is authn/authz explicit per operation with least privilege, and is that visible in the docs?
- Are writes idempotent where clients can retry (idempotency keys, natural keys, upserts)?
- Which invariant spans more than one aggregate, and does the transaction span it too?
- Can the write model be separated from read shapes without splitting the database?
- What is the migration and rollback path for existing data?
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
| Problem & forces | 4 | `SPEC.md:7-32` names the shop-floor availability gap and users; off-system cost is explicitly unverified. | Preserve the honest baseline; validate actual operating pain after release. |
| Value & economics | 3 | `SPEC.md:34-72` defines 100% level coverage and a 30-day review, but no quantified ROI. | Measure coverage and adoption; do not claim savings without evidence. |
| Alternatives & tradeoffs | 4 | `SPEC.md:156-416` compares ledger, idempotency, locking, and pagination alternatives with consequences and reversibility. | Revisit projection and paging choices if measured reads or ledger growth warrant it. |
| Domain fit (DDD) | 5 | `DOMAIN.md:15-103` names the inventory context, invariants, and transaction boundary. | Keep stock independent of order consumption in v1. |
| Architecture & boundaries | 4 | `StockInventory.kt`, `StockStoreAdapter.kt`, and `StockResource.kt` separate rules, persistence, and HTTP; Postgres tests cover actor/key and material locks. | Retain PostgreSQL integration coverage for locking and cursor queries. |
| Testable design | 4 | `StockInventoryIT.kt` covers material writes, movement validation, idempotency, concurrent writes, access, and cursor traversal; full `:api:test` passes. | Add wave-three adjustment/deactivation tests and wave-four restart proof before feature finish. |
| Craftsmanship | 4 | The ledger is append-only, errors are typed, reads are bounded, and the migration adds list indexes. | Keep UI pagination and error handling aligned with the generated OpenAPI contract. |
| Decision record | 4 | D6-D12 record product-owner choices, consequences, dates, and revisit paths. | Reopen the contract on the 30-day outcome review or material query/lock contention. |

## Verdict (agent fills)

```
VERDICT: ACCEPT
STEELMAN: The feature keeps stock truth in an immutable ledger, protects retries and concurrent balances at the database boundary, and now bounds movement-history reads with stable cursors; its role contract is least-privilege and its staged waves keep the larger UX and outcome work explicit.
SMALLEST NEXT STEP: Build the stock screens in wave two against the generated API, preserving cursor/filter state and role-based view/manage behavior.
REVISIT TRIGGER: At the product owner's 30-day review, check 100% active material/location level coverage, adoption, duplicate/negative movement incidents, and movement-query latency; revisit projection, cursor size, or locking if the measured outcomes miss targets or contention becomes material.
```

Wave 1 API tests pass; the full feature remains in progress. UI workflows,
wave-three guardrails, restart proof, and outcome coverage are not yet
validated. The review is advisory and does not claim release readiness.

## Wave 3 material lifecycle REST contract review

**Decision reviewed:** the product owner selected
`POST /api/stock/materials/{id}/deactivate` and
`DELETE /api/stock/materials/{id}`, with deletion allowed only before movement
history exists and a typed 409 conflict otherwise. The implementation detail
adds `hasMovements` to material list responses so the UI can show the safe
action without one history query per row.

**Steelman:** explicit deactivation preserves a material's identity and
append-only ledger, while hard deletion remains available for unused records.
The history conflict makes the invariant visible to API clients; locking the
material row aligns lifecycle writes with the existing movement transaction.

**Credible alternatives and tradeoffs:**

| Option | Wins | Loses | Reversibility |
|--------|------|-------|---------------|
| Explicit deactivate + delete only without history (chosen) | Clear command semantics; allows cleanup of unused master data; history remains immutable | Adds two routes and a derived list field | Additive API contract; can be versioned if consumers later require a different lifecycle |
| Generic `PATCH active=false` plus conditional `DELETE` | Fewer operation names and familiar partial updates | Broader update semantics; callers could accidentally reactivate or alter unrelated fields | Reversible, but clients may depend on the generic patch shape |
| Deactivate-only; never delete | Smallest and safest surface | Leaves mistaken, unused material records permanently in the catalog | Easy to add deletion later, but does not meet the agreed normal-CRUD behavior |

**DDD and boundaries:** Inventory owns the material lifecycle. The material row
is the serialization boundary shared with movement posting; its transaction
must cover the history check and delete/deactivation so a concurrent receipt
cannot bypass the rule. The movement ledger remains append-only.

**Testability and residual risk:** existing integration coverage verifies
material-row serialization for movement writes and stock authorization, but
the lifecycle endpoints and their race behavior still require Wave 3 tests.
The `hasMovements` field is derived, not persisted; list projection should
avoid a per-material query and the DELETE endpoint must remain authoritative
when a client acts on stale list data.

**Verdict: ACCEPT.** The selected contract is the smallest change that keeps
history immutable and still permits cleanup of unused masters. The additive
flag is justified by the UI's need to choose between actions; the server-side
conflict and row lock remain the safety boundary.

**Smallest next step:** add integration tests for deletion conflict, safe
deactivation, inactive movement rejection, and manage authorization before
implementing the lifecycle operations.

**Revisit trigger:** revisit the contract if product workflows require
reactivation, archival, or retention-driven purge of materials after movement
history exists. Lifecycle implementation and tests are not yet validated.
