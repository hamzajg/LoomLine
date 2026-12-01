# Spec: Order API resource boundaries

> Spec-driven development artifact. This file is the contract: implementation
> is done when every acceptance criterion maps to a scenario in
> `EXAMPLES.feature` and every scenario has a passing check.

## Problem

`OrderResource` currently owns 10 endpoints across core order lifecycle,
quantity composition, and routing. This concentrates unrelated HTTP adapter
responsibilities in one class and increases the change surface for maintainers.
No user-visible defect or incident baseline is asserted; the refactor targets
clearer ownership without changing the existing API.

## Users

Backend developers maintaining the order API; existing API clients are
regression stakeholders.

## Value contract

Required before wave planning (D017). Fill every field. Keep the target
measurable — a number, a unit, and a review window.

- Problem: One resource class owns three capability groups and 10 HTTP
  endpoints, increasing the review and change surface for API maintainers.
- Users: API maintainers bear the change cost; API clients depend on the
  current contract.
- Baseline / current cost: One JAX-RS resource class owns the order lifecycle,
  quantity, and routing endpoint groups. No incident or time-cost baseline is
  available.
- Target outcome indicator: At merge, 3 resource classes own 1 capability
  group each, 100% of existing API tests pass, and there are zero changes to
  paths, payloads, response codes, or authorization behavior.
- Economic hypothesis: A small source-only refactor has no runtime, migration,
  or dependency cost; clearer endpoint ownership should reduce future
  maintenance and review effort.
- Owner / date: Engineering owner at pull-request review, before merge.

## Outcome hypothesis

- Expected user outcome: Maintainers can change order, quantity, and routing
  HTTP adapters independently while clients observe no API behavior change.
- Opportunity evidence: Direct source inspection found all three endpoint
  groups in `OrderResource`; reduced maintenance effort is a hypothesis.
- Signal: Three capability-specific resource classes and a green existing API
  suite at merge; no user-outcome baseline is claimed.
- Follow-up owner/date: Engineering owner at pull-request review.

## Experience

<!-- Required for any user-facing surface (D019). A feature with no user
    -facing surface writes `N/A — <reason>`; a bare N/A is rejected. -->

- Primary journey: N/A — no API client journey or screen behavior changes.
- Edge states: N/A — existing HTTP success, validation, and permission
  responses are preserved and covered by regression tests.
- UX bar: N/A — no user-facing behavior is added or changed.
- Accessibility: N/A — no UI surface is changed.
- UI pattern: N/A — no UI surface is changed.
- Navigation/overlay: N/A — no UI navigation or overlay is changed.

## Scope (in)

- Move quantity GET/PUT handlers to a dedicated JAX-RS resource.
- Move routing GET/PUT handlers to a dedicated JAX-RS resource.
- Preserve all existing routes, request/response DTOs, status codes, and
  authorization checks.
- Keep domain and application-service behavior unchanged.
- Implementation paths: `api/src/main/kotlin/com/loomline/order/adapter/web/`
- Integration tests: `api/src/test/kotlin/com/loomline/order/adapter/web/`
- Loop artifacts: `specs/order-api-resource-boundaries/`
- Repository status: `README.md` and `specs/PRODUCT.md`

## Scope (out)

- Changing endpoint paths, payloads, validation rules, or permissions.
- Changing domain, persistence, database schema, or transaction behavior.
- Frontend or user-experience changes.

## Acceptance criteria

<!-- Scenario(s): use scenario names verbatim from EXAMPLES.feature and/or
     @w<N> tags — ship_validate resolves both for traceability. A numbered
     list is allowed under this heading, but every item must still name its
     scenario(s) or @w<N> tag inline. -->

| # | Criterion | Scenario(s) |
|---|-----------|-------------|
| 1 | Quantity reads and writes keep their existing route and JSON contract | Set the colour-size breakdown of an order; Read the breakdown of an order |
| 2 | Invalid routing writes keep their existing validation status and body | Reject routing with unknown phase |

## Decisions

<!-- One block per decision. Every one-way-door or high-impact choice
     (persistence model, consistency guarantees, module/service boundaries,
     stateless vs stateful design, public contracts — REST/OpenAPI,
     events/AsyncAPI or schema registry, gRPC/protobuf IDL — and their
     documentation, security controls, framework vs custom mechanism)
     MUST record:
       - Context & forces: what drives the choice, what breaks without it
       - Options considered: at least two credible options, INCLUDING the
         simplest one and the most reversible one
       - Decision & why: the choice and the decisive tradeoff
       - Consequences: positive AND negative
       - Reversibility: one-way or two-way door; revisit trigger if known
     These feed `challenge_decision` — the review brief scores exactly
     this shape. -->

- **D1 — Resource ownership.** `OrderResource` currently handles the order
  lifecycle, quantities, and routing. Options: keep one class (smallest
  immediate change); move quantity and routing handlers into dedicated
  resource classes while leaving core order handlers in `OrderResource`
  (chosen); split every endpoint into separate classes with a shared resource
  base (more abstraction). The chosen boundary aligns each subresource with
  an existing capability while retaining the shared `OrderApplicationService`
  and access policy. It adds two classes but is reversible by moving handlers
  back; revisit if ownership remains mixed or the API grows a genuinely
  different boundary.
- **D2 — Public contract.** Keep current HTTP paths, methods, DTOs, response
  codes, and access checks exactly as they are. Changing or versioning the
  contract is an alternative, but would create client migration work unrelated
  to this maintenance refactor. This is a two-way-door decision; revisit only
  with a separately approved API change.
