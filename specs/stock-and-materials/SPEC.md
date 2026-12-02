# Spec: stock-and-materials

> Spec-driven development artifact. This file is the contract: implementation
> is done when every acceptance criterion maps to a scenario in
> `EXAMPLES.feature` and every scenario has a passing check.

## Problem

LoomLine can now take orders, break them down by colour/size, authenticate
users, and maintain an ordered production routing sheet — but it still cannot
answer the most basic shop-floor question: *do we have the material, and where
is it?* The shell already reserves `/stock/materials`, `/stock/movements`, and
`/stock/levels`, but every one of those routes is a placeholder. Planners and
supervisors have no material master, no receipt/issue record, and no derived
stock level, so material availability lives outside the product or not at all.

The reference system shows the domain — threads, supplies, fabrics, warehouses,
and stock entries — but its stock slice was incomplete and defective (for
example, the fabric list endpoint threw and the stock-entry route was broken).
LoomLine needs a small, trustworthy inventory slice rather than another CRUD
screen.

## Users

- **Inventory manager** — assigned the dedicated `inventory-manager` role,
  creates and maintains material masters, and posts stock movements.
  Administrators also manage stock; production planners and supervisors remain
  read-only. The product owner confirmed this access decision at gate `G5`.
- **Production supervisor** — reads materials, movements, and stock levels to
  check availability; never mutates stock.
- **Administrator** — retains manage rights in every section and can
  deactivate materials that must not be used for new movements.

## Value contract

- Problem: material availability is untracked inside LoomLine; planners cannot
  verify stock before releasing or staffing work, and supervisors cannot see
  what is physically on hand. Severity is operational: shortages and expedites
  are discovered late.
- Users: inventory managers bear the recording cost; production planners and
  supervisors bear the availability risk; administrators own reference-data
  hygiene.
- Baseline / current cost: today `0` materials have a LoomLine stock level and
  `0` stock movements exist; the stock navigation section is placeholder-only.
  Off-system tracking cost is treated as unverified, not invented.
- Target outcome indicator: after release, `100%` of seeded/reference materials
  have a derived stock level per active location, every stock-affecting write is
  backed by exactly one immutable movement, and `0` ISSUE or negative ADJUSTMENT
  can drive a balance below zero. Review window: within 30 days of release.
- Economic hypothesis: a bounded inventory slice is cheap to build on the
  existing Quarkus/Postgres/Flyway stack, cheap to operate as append-only rows
  plus derived reads, adopted through the existing navigation and a dedicated
  inventory-manager role, and started from seed/demo data in v1. Over three
  years the avoided cost is fewer stock surprises and less duplicate tracking
  outside the product.
- Owner / date: product owner — review the signal at the next planning review
  after release, no later than 2026-12-22.

## Outcome hypothesis

- Expected user outcome: an inventory manager can keep material masters and
  post receipts/issues/adjustments without leaving the stock section, and a
  supervisor can answer "how much of material X is at location Y?" from the
  product instead of a spreadsheet or memory.
- Opportunity evidence: the shell navigation already reserves stock routes;
  production routing now references machines/phases but still has no material
  availability signal.
- Signal: share of active material/location pairs with a current derived
  level; baseline `0%` because the feature does not exist. Do not invent usage
  or shortage baselines.
- Follow-up owner/date: product owner — same review as the value contract.

## Experience

- Primary journey: sign in → Stock → Materials → create a material →
  Stock → Movements → post a receipt, issue, or adjustment → Stock → Levels →
  confirm the balance moved. A supervisor follows the same read path but sees
  no manage controls.
- Edge states: empty materials list with a create path for managers; empty
  movements/levels with a post path; loading and API error states; permission
  denied for manage actions; rejected movement forms keep the entered values
  and show field-level errors; a material with movements offers deactivate,
  not delete.
- UX bar: same density and clarity as the shipped catalogue/orders screens —
  searchable tables, explicit movement type labels, visible unit and location,
  balance shown after each post, and no hidden stock math. "Intuitive" means a
  planner can post a receipt in under a minute without documentation.
- Accessibility: all forms are keyboard reachable with visible focus and
  labels; movement type and balance are text, not color-only; errors are
  announced next to the field they concern.
- UI pattern: F-pattern — dense list screens (materials, movements, levels)
  scan top-left across filters and down table rows; entry forms stay
  single-column inside the page body.
- Navigation/overlay: full-page — materials, movements and levels are routed
  list pages with inline forms; the balance stays visible after posting.

## Scope (in)

- Material masters: stable code (up to 128 characters), label, kind
  (`THREAD`, `SUPPLY`, `FABRIC`), unit, optional supplier reference, active
  flag, create/list/filter.
- Stock locations as seeded read-only reference data (for example `MAIN`,
  `SECONDARY`); location management is out of scope.
- Append-only stock movements: `RECEIPT`, `ISSUE`, and `ADJUSTMENT`, scoped to
  material + location; issues and negative adjustments cannot make stock
  negative, every adjustment requires a reason, and inactive materials reject
  all new movements. Movement history is returned in stable cursor pages,
  defaulting to 50 records and capped at 100.
- Derived stock levels per material + location, readable by authorized users.
- Stock screens under the existing `/stock/*` routes with manage vs view
  grants; add `inventory-manager` with stock-only `view` and `manage`, retain
  administrator manage-all, and keep planner/supervisor stock view-only.
- Add the `inventory-manager` realm role to the access matrix, Keycloak role
  seed, and role labels; only administrators may assign roles.
- Authorization artifacts and implementation: `specs/auth-and-app-shell/ACCESS-MATRIX.md`,
  `specs/auth-and-app-shell/SEED-DATA.md`,
  `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt`,
  `deploy/keycloak/loomline-realm.json`, and `web/src/i18n/messages.ts`.
- Inventory implementation: `api/src/main/kotlin/com/loomline/stock/`,
  `api/src/main/resources/db/migration/V4__stock_inventory.sql`,
  `api/src/main/resources/db/seed/R__seed_stock_data.sql`,
  `api/src/main/resources/application.properties`, and
  `api/build.gradle.kts`.
- Focused access coverage: `api/src/test/kotlin/com/loomline/identity/adapter/web/`
  and `api/src/test/kotlin/com/loomline/stock/adapter/web/`.
- REST contract documented by the generated OpenAPI output for the new
  endpoints; consistent typed error responses.
- Integration paths for the shared access matrix, identity access map, Keycloak
  role seed, role-label translations, and their focused tests.

## Scope (out)

- Spare parts, machines, repairs, and equipment management — equipment feature.
- Purchasing, suppliers as a managed domain, reorder points, and procurement.
- Bill-of-materials, order consumption, or reserving stock for an order.
- Packages, barcodes, scanners, file attachments, and warehouse layout.
- Location create/edit UI; locations are seeded reference data in v1.
- Importing historical stock balances; v1 uses seed/demo data only.

## Acceptance criteria

| # | Criterion | Scenario(s) |
|---|-----------|-------------|
| 1 | Authorized managers can create and list/filter material masters | Create a material with a stable code, List and filter materials |
| 2 | Authorized managers can post receipts and issues that move derived levels exactly once | Post a stock receipt, Post a stock issue, Retry after timeout does not duplicate a movement |
| 3 | Invalid movements are rejected with typed errors and nothing is stored | Reject a movement with unknown material or location, Reject a movement with non-positive quantity, Reject a movement with unsupported quantity precision, Require an idempotency key for movement writes |
| 4 | Stock levels are derived for every active material/location pair, including zero balances | Keep stock levels scoped by location, Every active material/location pair has a derived level |
| 5 | Managers can work materials, movements, and levels from the stock screens | Post a movement from the stock screen, Show an empty stock workspace with a create path |
| 6 | Administrators can assign the inventory-manager role; it manages stock only while planners and supervisors remain read-only | Administrator can assign the inventory-manager role, Inventory-manager role grants stock-only management, View stock levels read-only as supervisor, Deny stock manage actions without the manage grant |
| 7 | Inventory guardrails hold: adjustment reason, no negative issue/adjustment, inactive materials reject movements, retry safety, and no delete-with-history | Adjust stock with a required reason, Reject an adjustment without a reason, Reject an issue that would make the balance negative, Concurrent issues cannot drive a location below zero, Reject an adjustment that would make the balance negative, Block new movements for inactive materials, Retry after timeout does not duplicate a movement, Reject reusing an idempotency key with a different movement payload, Prevent deleting a material that has movements |
| 8 | Stock movement history and derived levels survive an application restart | Reloads preserve movements and derived levels |
| 9 | Movement history is returned in bounded, stable cursor pages | Page through stock movements by cursor |

## Decisions

### D1 — Stock level is derived from immutable movements, not a mutable balance column

- **Context & forces:** stock must be auditable and must not drift. A mutable
  `quantity_on_hand` column is simplest to read but lets updates bypass the
  movement record; separate balance + movement writes can diverge under
  retries or partial failure.
- **Options considered:**
  1. Mutable balance column updated with each movement — simplest read path,
     but the balance can drift from history and retries are risky.
  2. Append-only movements plus a derived level read model — the movement is
     the only write; level is `SUM(delta)` per material+location.
  3. Dual-write balance and movement in one transaction — faster reads, but
     two writers for one truth and more failure modes.
- **Decision & why:** option 2. The movement ledger is the source of truth;
  the level is a projection. This matches the product's evidence-over-output
  posture and keeps stock trustworthy.
- **Consequences:** positive — every balance is explainable and corrections
  are new movements, and D10 defines durable retry safety confirmed at G9.
  Negative — level reads aggregate history; if it becomes slow, add a
  materialized projection later without changing the write model.
- **Reversibility:** two-way door. A cached/materialized level can be added
  later; the ledger remains valid.

### D2 — Movement model: typed movements with quantity rules

- **Context & forces:** users think in receipts, issues, and adjustments, not
  signed integers. Typed movements make UI copy, validation, and audit clearer.
  Negative stock is a business decision, not a technical default.
- **Options considered:**
  1. Single signed `delta` column — smallest model, easiest to misuse.
  2. `RECEIPT` / `ISSUE` / `ADJUSTMENT` with positive quantity for receipt and
     issue, signed non-zero delta for adjustment, reason required for
     adjustment — explicit and testable.
  3. Full inventory transaction document with lines, costs, and references —
     more than this slice needs.
- **Decision & why:** option 2. It keeps the common cases obvious while
  preserving an explicit escape hatch for corrections.
- **Consequences:** positive — validation is local, UI labels map directly,
  and audit reads naturally. Negative — adjustment semantics need care so a
  positive/negative delta cannot be confused with receipt/issue.
- **Reversibility:** two-way door for the enum/rules; the append-only ledger
  shape stays.

### D3 — Materials are a separate aggregate from articles; no BOM link in v1

- **Context & forces:** `article` is a sellable finished good with client,
  colour/size, and routing context. Raw materials have different lifecycle,
  units, suppliers, and stock semantics. Coupling them now would blur the
  catalogue and inventory contexts.
- **Options considered:**
  1. Extend `article` with material kinds — reuses one table but conflates
     finished goods and consumables.
  2. Separate `material` aggregate in an inventory context — clean boundary,
     explicit translation later if BOM/consumption arrives.
  3. Model BOM/consumption now — needed eventually, but too large for the
     first inventory slice.
- **Decision & why:** option 2. It keeps the domain honest and leaves a clear
  future seam for order consumption without shipping it prematurely.
- **Consequences:** positive — materials can have stock rules articles should
  not inherit; negative — a future BOM must translate article requirements
  into material demand explicitly.
- **Reversibility:** two-way door; a later feature can add BOM links without
  changing material identity.

### D4 — Stock locations are seeded read-only reference data in v1

- **Context & forces:** levels are only meaningful per location, but location
  management is its own admin surface. Seeding `MAIN`/`SECONDARY` gives the
  domain real scoping without a second CRUD area.
- **Options considered:**
  1. Single implicit location — simplest, but makes the level model a lie.
  2. Full location CRUD now — scope creep and another access decision.
  3. Seeded read-only locations, manage later — enough for v1 and reversible.
- **Decision & why:** option 3. It preserves the material+location key without
  committing to location administration.
- **Consequences:** positive — levels are correctly scoped and tests can prove
  separation; negative — users cannot create locations until a later feature.
- **Reversibility:** two-way door; location management can be added as a new
  feature.

### D5 — REST contract is generated, movements are append-only

- **Context & forces:** the product exposes REST only; external systems are not
  a contract source and error shapes must stay consistent with existing typed
  errors. Stock corrections must never rewrite history.
- **Options considered:**
  1. Hand-written API docs — drift risk.
  2. Enable Quarkus OpenAPI for the new resources and keep curl/response
     walkthroughs as wave evidence — generated contract plus live proof.
  3. Event/messaging contract now — no consumer exists yet.
- **Decision & why:** option 2 for REST. Materials use normal CRUD with
  deactivate-not-delete for materials that have movements; movements expose
  create/list only — no update or delete. For material lifecycle, managers use
  `POST /api/stock/materials/{id}/deactivate` to mark a material inactive.
  `DELETE /api/stock/materials/{id}` hard-deletes only when no movement
  history exists and returns a typed `409 MATERIAL_HAS_MOVEMENTS` otherwise.
  Material list responses include the derived `hasMovements` flag so the UI
  can offer deactivation for materials with history and deletion only for
  unused materials. Both lifecycle writes lock the material row before
  checking or changing state, serializing them with movement writes.
- **Consequences:** positive — contract is generated from code and errors stay
  typed, and the UI can present the safe lifecycle action without a
  per-material follow-up query. Negative — lifecycle routes and the additive
  `hasMovements` response field become part of the REST contract; adding the
  OpenAPI extension is a dependency choice wave 1 must verify.
- **Reversibility:** two-way door; OpenAPI can be extended or replaced without
  changing domain rules.

### D6 — Stock movement guardrails (G4 confirmed)

- **Context & forces:** inaccurate availability and untraceable corrections
  undermine the feature's core promise. Allowing negative balances might keep
  production moving, but hides shortages and makes the derived level less
  trustworthy.
- **Options considered:** allow negative results and reconcile later; prevent
  negative results for issues only; prevent negative results for both issues
  and negative adjustments. For adjustment reasons, require them only on
  decreases or on every adjustment. For inactive materials, allow historical
  movement or reject all new movement types.
- **Decision & why:** the product owner confirmed strict non-negative stock on
  2026-12-02:
  reject any issue or negative adjustment that would take a material/location
  below zero; require a reason for every adjustment, positive or negative;
  and reject all new movements for inactive materials while keeping history
  readable. These rules prioritize explainable stock over silent exceptions.
- **Consequences:** positive — every accepted movement preserves a usable
  non-negative level and corrections remain auditable. Negative — users must
  receive stock or reactivate a material before recording some real-world
  corrections.
- **Reversibility:** two-way door; revisit if observed shop-floor workflows
  require negative stock or a controlled reconciliation process.

### D7 — Dedicated inventory-manager role (G5 confirmed)

- **Context & forces:** the inventory-manager persona needs to record stock
  without receiving unrelated production, commercial, or administration
  privileges. Existing roles grant stock view to planners and supervisors,
  while only administrators can manage.
- **Options considered:** keep manage admin-only (smallest change but forces
  inventory work through administrators); grant stock management to every
  production planner (easy to operate but broader than the inventory
  responsibility); add a dedicated `inventory-manager` role with stock-only
  access (small role-map and provisioning change, narrowest fit).
- **Decision & why:** the product owner chose the dedicated role on
  2026-12-02.
  `inventory-manager` receives `stock.view` and `stock.manage` only;
  `administrator` retains all grants; `production-planner` and
  `production-supervisor` retain `stock.view` without manage. Administrators
  remain the only users who assign roles.
- **Consequences:** positive — inventory work has a least-privilege identity
  and the existing roles do not gain additional authority. Negative — role
  provisioning, navigation, and access tests must include the new role.
- **Reversibility:** two-way door; the role grant can be changed through the
  shared access matrix and map if real operating practice changes.

### D8 — Every active material/location pair has a derived level

- **Context & forces:** the value contract promises a level for every seeded
  material at every active location. Aggregating only movement rows omits pairs
  that have never moved, making "no row" ambiguous between zero stock and
  missing data.
- **Options considered:** return only pairs with movements and treat a missing
  row as zero (simplest query, weaker visibility); derive every active
  material/location pair and default its sum to zero (clear availability, a
  bounded cross-product for the v1 reference data); write synthetic zero
  movements (pollutes the immutable event history).
- **Decision & why:** the product owner chose a row for every active
  material/location pair, with `0` when no movement exists. Levels remain a
  read-only projection; no synthetic movement is written. This was confirmed
  on 2026-12-02.
- **Consequences:** positive — users can distinguish verified zero stock from
  missing level coverage, and the 100% target is directly observable.
  Negative — the read must include active materials and locations as well as
  aggregate movements, and must avoid duplicate pairs.
- **Reversibility:** two-way door; the response may later add filters or
  pagination without changing the meaning of a missing balance.

### D9 — Quantity precision (G8 confirmed)

- **Context & forces:** the current domain draft uses integer quantities, but
  `kg` and `m` may need fractional amounts while `pcs` normally remains whole.
  The chosen scale becomes part of the REST and persistence contracts.
- **Options considered:** whole numbers for every unit (simplest, but cannot
  record fractional weights or lengths); up to three decimal places for `kg`
  and `m` while `pcs` remains integral; a unit catalog with individually
  configured precision (most flexible, but adds v1 scope).
- **Decision & why:** the product owner confirmed on 2026-12-02 that `kg` and
  `m` support up to three decimal places and `pcs` must be whole. The unit
  remains a display value; all quantities are stored to three decimal places,
  and the `pcs` constraint is enforced case-insensitively.
- **Consequences:** positive — weighed and measured stock can be recorded
  accurately, while count units remain integral. Negative — every movement
  validation path must apply the same precision rule.
- **Reversibility:** changing precision after movements exist requires a
  migration and data-contract review; decide before wave 1.

### D10 — Idempotent movement submissions (G9 confirmed)

- **Context & forces:** a client can lose the response after a receipt or issue
  commits and retry the request. Treating that retry as a new movement can
  silently corrupt stock; rejecting every retry forces users to resolve
  uncertain outcomes manually.
- **Options considered:** allow duplicate POSTs and rely on operator
  reconciliation (simplest API, unsafe balances); accept a client
  `Idempotency-Key` scoped to the authenticated actor, return the original
  movement for the same key and payload, and conflict if the key is reused
  with a different payload; use a time-limited deduplication cache (smaller
  storage footprint but permits duplicates after expiry).
- **Decision & why:** the product owner approved this policy at G9 on
  2026-12-02: require a non-blank `Idempotency-Key` header (trimmed, at most
  255 characters) for every movement write; retain it with the immutable
  movement and scope uniqueness to the authenticated JWT subject (`sub`).
  Compare resolved material/location IDs, movement type, numeric quantity, and
  trimmed reason; replay the original response for an identical normalized
  payload, and return a typed conflict for a different payload using the same
  key. No expiry is used because the ledger is append-only.
- **Consequences:** positive — transport retries cannot create duplicate
  stock effects, and the behavior remains consistent after restart. Negative —
  clients must create and reuse a key for one intent, and the ledger retains
  the key permanently.
- **Reversibility:** changing the deduplication window or key scope later
  requires an API and data-contract review; decide before wave 1.

### D11 — Concurrent movement writes preserve stock invariants (G10)

- **Context & forces:** a transaction alone does not prevent two requests from
  reading the same level and both issuing stock that is not available. The
  immutable ledger must stay the sole source of truth while concurrent writes
  remain non-negative and retries remain exactly-once.
- **Options considered:** rely on ordinary transaction isolation (simple, but
  concurrent reads can validate against the same old balance); serialize all
  stock writes globally (safe but unnecessarily limits throughput); acquire a
  transaction-scoped lock for the actor/key and lock the material row while
  checking its ledger balance (safe per intent and per material, with
  contention limited to requests that can conflict).
- **Decision & why:** use PostgreSQL transaction-scoped advisory locking for
  the authenticated actor + idempotency key, then a pessimistic write lock on
  the material row before checking the current material/location balance and
  inserting the movement. Check for an existing key after its advisory lock;
  replay an identical normalized payload or conflict before stock validation.
  Keep a database unique constraint on actor + key as the final invariant.
  Acquire locks in this order for every movement write.
- **Consequences:** positive — same-key requests serialize across materials,
  concurrent movements for one material cannot overspend a location balance,
  and different materials can proceed independently. Negative — the write
  adapter depends on PostgreSQL locking semantics and serializes movements for
  different locations of the same material.
- **Reversibility:** two-way door; a different locking strategy can replace
  this without changing the REST contract, but must preserve serialized
  balance checks and durable key uniqueness.

### D12 — Movement history uses stable cursor pagination

- **Context & forces:** the append-only movement ledger grows for the lifetime
  of the product. Returning every row makes response size and query work grow
  without bound; the stock UI needs a predictable way to browse recent history.
- **Options considered:** return the whole ledger (simplest initially, but
  unbounded); use page/size offsets (familiar, but deep pages require scanning
  skipped rows and concurrent inserts can shift page boundaries); use a
  keyset cursor ordered by immutable creation time and movement ID (bounded
  reads and stable continuation).
- **Decision & why:** the product owner selected cursor pagination at G11 on
  2026-12-02. `GET /api/stock/movements` returns `{items, nextCursor}` in
  descending `(createdAt, id)` order. `limit` defaults to 50 and must be from
  1 through 100. The opaque cursor identifies the last returned movement;
  invalid cursors and limits return typed validation errors. Clients keep the
  same filters while following a cursor.
- **Consequences:** positive — each query has a bounded result and new
  movements do not shift an existing page boundary. Negative — consumers must
  follow `nextCursor` and retain their filters to traverse history.
- **Reversibility:** two-way door; page size and response envelope can evolve
  with an API version if measured client needs require it.
