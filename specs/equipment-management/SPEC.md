# Spec: equipment-management

> Spec-driven development artifact. This file is the contract: implementation
> is done when every acceptance criterion maps to a scenario in
> `EXAMPLES.feature` and every scenario has a passing check.

## Problem

LoomLine tracks production orders and routes their steps to machines, but machines
exist only as read-only reference data seeded into the order domain. There is no
equipment management surface: no way to register a new loom or machine, no way to
mark one active/inactive for scheduling, no maintenance record, and no equipment
master that production routing and shop-floor planning can trust. Routing steps
reference `machineId` but the system cannot answer "which machines are available
and active today?" from product data.

## Users

- **Production planner** — assigns routing steps to machines; needs an active
  machine list to build routings that can actually run on the floor.
- **Maintenance lead** — registers new equipment, records maintenance, and marks
  machines inactive for repair so they are excluded from routing.
- **Administrator** — owns role grants and can deactivate equipment; retains
  manage rights across all sections.

## Value contract

- Problem: production routing references machines that may not exist or may be
  inactive, and planners have no product-managed equipment master to route
  against. Severity is operational: routings can point at machines that cannot
  run work, discovered at scheduling time not at creation time.
- Users: production planners bear the routing risk; maintenance leads bear the
  equipment registration and upkeep cost; administrators own reference-data
  hygiene.
- Baseline / current cost: `0` machines are manageable inside LoomLine outside
  the seeded read-only reference set; routing steps validate `machineId` against
  reference data but there is no equipment CRUD or active/inactive lifecycle.
  Off-system tracking cost is treated as unverified, not invented.
- Target outcome indicator: after release, `100%` of machines used in active
  routing steps are registered, active, and have a maintenance status; every
  equipment-affecting write is backed by exactly one immutable equipment record;
  `0` routing step can reference an inactive or unknown machine. Review window:
  within 30 days of release.
- Economic hypothesis: equipment management is cheap to build on the existing
  Quarkus/Postgres/Flyway stack, cheap to operate as CRUD rows plus status
  checks, adopted through existing navigation and routing validation, and seeded
  from demo data in v1. Over three years the avoided cost is fewer routing
  failures and less duplicate equipment tracking outside the product.
- Owner / date: product owner — review the signal at the next planning review
  after release, no later than 2026-12-22.

## Outcome hypothesis

- Expected user outcome: a maintenance lead can register and maintain equipment
  inside LoomLine, and a production planner can route orders against active,
  known machines without leaving the product.
- Opportunity evidence: production routing already references `machineId` and
  validates it against reference data; the order domain exposes `machineExists`
  and `machineActive` ports but no equipment management feature owns them.
- Signal: share of routing steps referencing a registered active machine;
  baseline `0%` because no equipment management feature exists. Do not invent
  usage or routing-failure baselines.
- Follow-up owner/date: product owner — same review as the value contract.

## Experience

- Primary journey: sign in → Equipment → list machines → register a new machine
  (reference, label, type, status) → mark a machine inactive for maintenance →
  confirm it disappears from routing machine picklists.
- Edge states: empty equipment list with a create path; inactive machines
  excluded from active picklists but retained in history; loading and API error
  states; permission denied for manage actions; rejected equipment forms keep
  entered values and show field-level errors; a machine referenced by routing
  steps offers deactivate (not delete).
- UX bar: same density and clarity as the shipped catalogue/orders screens —
  searchable tables, explicit status labels, visible machine type and reference,
  balance shown after each action, and no hidden state math. "Intuitive" means a
  planner can find an active machine in under a minute without documentation.
- Accessibility: all forms keyboard reachable with visible focus and labels;
  machine status and reference are text, not color-only; errors announced next to
  the field they concern.
- UI pattern: F-pattern — dense list screen (equipment) scans top-left across
  filters and down table rows; entry form stays single-column inside the page
  body.
- Navigation/overlay: full-page — equipment is a routed list page with an inline
  form; inactive status stays visible after deactivating.

## Scope (in)

- Equipment masters: stable reference code (up to 64 characters), label, type
  (`LOOM`, `SEWING`, `CUTTING`, `FINISHING`, `OTHER`), status
  (`ACTIVE`, `INACTIVE`), optional location note, create/list/filter/deactivate.
- Equipment lifecycle: register new equipment, deactivate (not delete) equipment
  referenced by routing steps, reactivate inactive equipment, view history.
- Active/inactive gating: routing step validation already rejects unknown and
  inactive machines; equipment management owns the machine registry that feeding
  validation reads from.
- Equipment screens under `/equipment/*` routes with manage vs view grants;
  add `production-planner` view access, `maintenance-lead` manage access, and
  administrator manage-all.
- Authorization artifacts and implementation: `specs/auth-and-app-shell/ACCESS-MATRIX.md`,
  `specs/auth-and-app-shell/SEED-DATA.md`,
  `api/src/main/kotlin/com/loomline/identity/domain/AccessMap.kt`,
  `deploy/keycloak/loomline-realm.json`, and `web/src/i18n/messages.ts`.
- Equipment implementation: `api/src/main/kotlin/com/loomline/equipment/`,
  `api/src/main/resources/db/migration/V5__equipment.sql`,
  `api/src/main/resources/db/seed/R__seed_equipment.sql`,
  `api/src/main/resources/application.properties`, and
  `api/build.gradle.kts`.
- Focused access coverage: `api/src/test/kotlin/com/loomline/equipment/adapter/web/`.
- REST contract documented by generated OpenAPI output; consistent typed error
  responses.

## Scope (out)

- Maintenance scheduling, repair work orders, and technician assignment — future
  feature.
- Machine-hour metering, OEE, and downtime telemetry — future feature.
- Spare parts inventory and procurement — future feature.
- Bill-of-materials linking equipment to materials — future feature.
- Location management for equipment beyond a free-text note — future feature.

## Acceptance criteria

| # | Criterion | Scenario(s) |
|---|-----------|-------------|
| 1 | Authorized users can register and list/filter equipment masters | @w1 |
| 2 | Authorized users can deactivate and reactivate equipment; deactivated machines are excluded from routing picklists | @w2 |
| 3 | Equipment referenced by routing steps cannot be deleted; only deactivated | @w2 |
| 4 | Equipment status changes are durable and visible after application restart | @w4 |
| 5 | Authorization: planners view equipment; maintenance leads manage; administrators manage-all; unauthorized roles denied | @w3 |
| 6 | Empty equipment state offers a create path and shows field errors on bad input | @w5 |

## Decisions

### D1 — Equipment is a separate aggregate; no link to materials or articles in v1

- **Context & forces:** equipment is a production resource distinct from stock
  materials and finished articles. Coupling equipment to materials now would
  blur the equipment and inventory contexts prematurely.
- **Options considered:**
  1. Extend the existing machine reference data in-place — reuses the order
     domain table but conflates read-only references with managed equipment.
  2. Separate `equipment` aggregate in its own context — clean boundary,
     explicit translation to routing validation later if needed.
  3. Model equipment, maintenance, and spare parts together now — more than
     this slice needs.
- **Decision & why:** option 2. Equipment gets its own aggregate, table, and
  lifecycle; routing validation reads from it without creating a dependency in
  the wrong direction.
- **Consequences:** positive — equipment can evolve independently of stock and
  orders; routing validation remains read-only against equipment. Negative — a
  future feature must translate equipment state into routing availability
  explicitly.
- **Reversibility:** two-way door; a later feature can add links without
  changing equipment identity.

### D2 — Equipment status is ACTIVE or INACTIVE; deactivate-not-delete

- **Context & forces:** equipment may be referenced by historical routing steps.
  Deleting it would orphan history; a status field preserves auditability while
  excluding inactive machines from active routing.
- **Options considered:**
  1. Hard delete with cascade — removes history, breaks references.
  2. Soft delete flag — simpler but less expressive than ACTIVE/INACTIVE status.
  3. ACTIVE/INACTIVE status with deactivate-not-delete rule — expressive and
     audit-friendly.
- **Decision & why:** option 3. Status is explicit, and deactivation preserves
  history while removing the machine from active picklists.
- **Consequences:** positive — every equipment change is explainable and
  reversible; routing never points at inactive machines. Negative — users cannot
  fully remove equipment that was registered in error until a purge policy is
  added later.
- **Reversibility:** two-way door; hard delete can be added later if a purge
  policy is defined.

### D3 — Equipment management owns the machine registry; routing validation reads it

- **Context & forces:** production routing already validates `machineId` against
  `machineExists`/`machineActive` ports. Equipment management should own the
  source of truth for that registry rather than duplicating it.
- **Options considered:**
  1. Equipment writes to its own table; routing validation continues against
     the old seeded reference set — divergence risk between two registries.
  2. Equipment writes to its own table; routing validation reads equipment
     state — single source of truth, clean dependency direction.
  3. Merge equipment into the order domain's machine table — tight coupling,
     harder to version independently.
- **Decision & why:** option 2. Equipment owns the registry; routing reads it.
  This keeps a single source of truth and matches the product's evidence-over-
  output posture.
- **Consequences:** positive — routing validation always reflects current
  equipment state; no duplicate registry drift. Negative — the order domain
  takes a read dependency on equipment; deployment order matters.
- **Reversibility:** two-way door; routing can revert to its own reference set
  if the coupling proves problematic.
