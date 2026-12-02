# Gates: stock-and-materials

> Preconditions for phase transitions. Each `## G<n> — <title>` block is a
> gate. `ship_loop` refuses to advance past a phase while a blocking gate is
> pending. Definitions live here; status and evidence live in `LOOP.md`.
>
> Gate phases: `spec` (before writing the spec), `plan` (before planning
> waves), `wave:<n>` (before starting wave n), `validate` (before validation),
> `finish` (before closing the feature).
>
> Gate types: decision | artifact | external | technical | quality | data.
> Resolver: `human` (needs a person to decide/provide something) or `agent`
> (the agent can satisfy it). Check: `manual`, `file:<repo-relative-path>`,
> `section:<repo-relative-path>#<heading>` (the named `##` section must be
> filled — used for SPEC.md sections that need their own contract), or
> `command:<exact command>` (the agent runs it and records the output as
> evidence — the oracle never executes it).

## G0 — Value contract filled
- Before: plan
- Type: artifact
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: file:specs/stock-and-materials/SPEC.md
- Why: D017 — value is the outcome, not the output. Problem, users, baseline,
  measurable target, economic hypothesis and review owner must be on record
  before wave planning commits the features.

## G1 — Design decisions challenged
- Before: plan
- Type: artifact
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: file:specs/stock-and-materials/DECISION-REVIEW.md
- Why: Every wave inherits the feature's architecture choices (derived level
  vs mutable balance, movement model, material boundary, location scope, and
  the REST/OpenAPI contract). The challenger review must exist before wave
  planning locks the design in. A human may waive this gate for genuinely
  trivial features.

## G2 — Domain model captured
- Before: plan
- Type: artifact
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: file:specs/stock-and-materials/DOMAIN.md
- Why: D019 — waves inherit the ubiquitous language, bounded contexts,
  aggregates and invariants declared here. The file must name its tier
  (simple|standard|domain-heavy) and fill every section; `standard` must name
  the new inventory context and its invariants explicitly.

## G3 — Experience contract filled
- Before: plan
- Type: artifact
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: section:specs/stock-and-materials/SPEC.md#Experience
- Why: D019 — the stock screens are user-facing, so the primary journey, edge
  states, UX bar and accessibility notes must be filled before planning.

## G4 — Stock rules agreed
- Before: wave:1
- Type: decision
- Owner: product-owner
- Resolver: human
- Blocking: yes
- Check: manual
- Why: Movement semantics are business rules, not implementation details:
  the product owner confirmed that ISSUE and negative ADJUSTMENT may not drive
  a balance below zero, every ADJUSTMENT requires a reason, and inactive
  materials reject every new movement. The owner also confirmed that every
  active material/location pair has a derived level, including zero balances.
  These rules must remain explicit in SPEC.md before wave 1 codes them.

## G5 — Stock access matrix agreed
- Before: wave:1
- Type: decision
- Owner: product-owner
- Resolver: human
- Blocking: yes
- Check: manual
- Why: Today `AccessMap` gives administrators manage rights and
  production-planner/production-supervisor only `stock.view`. The product
  owner chose a dedicated `inventory-manager` role with stock view/manage
  only; administrators retain all grants, and planners/supervisors remain
  stock view-only. The shared access matrix and feature spec record this
  decision; authorization, role assignment, and UI controls depend on it.

## G6 — Seed data defined
- Before: plan
- Type: data
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: file:specs/stock-and-materials/SEED-DATA.md
- Why: Tests and demos need stable material codes, kinds, units, supplier
  references, and stock locations. The seed contract must exist before wave
  planning so scenarios do not invent identifiers ad hoc.

## G7 — Scenario maturity floor met
- Before: plan
- Type: quality
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: file:specs/stock-and-materials/EXAMPLES.feature
- Why: This standard-tier, user-facing inventory feature stages ownership,
  UX, failure, data, and outcome scenarios across separate waves. The maturity
  contract prevents a happy-path-only release and must pass before planning.

## G8 — Quantity precision agreed
- Before: wave:1
- Type: decision
- Owner: product-owner
- Resolver: human
- Blocking: yes
- Check: manual
- Why: Materials use units such as `kg`, `m`, and `pcs`. The current domain
  contract now records the product owner's decision: up to three decimals for
  `kg`/`m`, whole numbers for `pcs`. Numeric precision and unit-specific
  validation affect the schema, API, and stock-level calculations and must be
  implemented consistently in wave 1.

## G9 — Movement retry policy agreed
- Before: wave:1
- Type: decision
- Owner: product-owner
- Resolver: human
- Blocking: yes
- Check: manual
- Why: Retried movement requests can duplicate receipts or issues and corrupt
  stock levels. The product owner approved a required durable idempotency key
  scoped to the authenticated actor on 2026-12-02: identical normalized
  requests replay the original movement; reusing a key with a different
  payload returns a typed conflict.

## G10 — Concurrent stock writes preserve invariants
- Before: wave:1
- Type: technical
- Owner: agent
- Resolver: agent
- Blocking: yes
- Check: section:specs/stock-and-materials/SPEC.md#Decisions
- Why: ordinary transactions do not serialize concurrent balance checks.
  D11 records the PostgreSQL locking and unique-key contract needed to prevent
  duplicate writes and overselling before wave 1 implements the movement
  service.

## G11 — Movement history pagination agreed
- Before: wave:1
- Type: decision
- Owner: product-owner
- Resolver: human
- Blocking: yes
- Check: manual
- Why: the append-only movement ledger grows without bound. The product owner
  selected stable cursor pagination before the stock UI consumes the list
  contract; D12 records the bounded page-size and cursor behavior.
