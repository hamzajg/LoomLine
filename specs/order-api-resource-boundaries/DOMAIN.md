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
