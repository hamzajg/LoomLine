# Order API resource boundaries — specifications by example
# Scenario tags @w<N> map items to delivery waves (see WAVES.md / BACKLOG.md).
# Scenario maturity (D020): examples must cover real-world behavior, not only
# a happy-path demo. Tag a REAL Scenario with one or more axes below:
#   @m-failure   idempotency, retry/timeout, partial failure, stale/conflict
#   @m-ownership roles, ownership, tenant isolation, revocation, audit trail
#   @m-data      persistence, migration, import/export, search/pagination
#   @m-ux        empty/loading/error/permission-denied/offline, undo, a11y
#   @m-outcome   observable signal tied to the value-contract target
# For an axis that genuinely does not apply, write OUTSIDE a Scenario:
#   # Maturity N/A: @m-ownership — anonymous tool, no auth boundary
# The DOMAIN.md tier sets the floor: simple needs 2 covered axes, standard
# needs 3 including failure, domain-heavy needs all axes covered or justified.
# Baby steps: one new maturity axis per wave; the happy path gets its own
# scenario. A wave may hold several scenarios for the SAME axis, never
# several different axes in one big iteration.

Feature: Order API resource boundaries

  @w1 @happy-path
  Scenario: Set the colour-size breakdown of an order
    Given a draft order has no saved colour-size breakdown
    When the planner saves a valid breakdown
    Then the quantity write succeeds and the breakdown can be read back

  @w1 @m-data
  Scenario: Read the breakdown of an order
    Given an order has a colour-size breakdown
    When a client reads the breakdown
    Then each row contains colourId, sizeId and quantity

  @w2 @m-failure
  Scenario: Reject routing with unknown phase
    Given an order is editable
    When a client writes a routing step with an unknown phase
    Then the response is 400 with VALIDATION_FAILED and the phase field error

# Maturity N/A: @m-ownership — resource boundaries change, but authorization rules do not; existing role tests remain regression checks.
# Maturity N/A: @m-ux — no frontend or user-facing interaction changes.
# Maturity N/A: @m-outcome — no business outcome changes; this is a behavior-preserving maintenance refactor.
