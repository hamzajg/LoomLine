# equipment-management — specifications by example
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

Feature: equipment-management

  # Wave 1 — happy path, own scenario (no maturity tag — happy path is its own scenario)
  @w1 @happy-path
  Scenario: Register a new machine and see it in the equipment list
    Given no equipment with reference "LOOM-01" exists
    When a maintenance lead registers equipment with reference "LOOM-01",
      label "Main Loom A", type LOOM, status ACTIVE
    Then the equipment registry contains "LOOM-01" with label "Main Loom A"
      and status ACTIVE
    And listing equipment returns "LOOM-01" in the results

  # Wave 1 — list/filter (@m-data: search/pagination)
  @w1 @m-data
  Scenario: Filter equipment by type and status
    Given equipment "LOOM-01" (type LOOM, status ACTIVE) exists
    And equipment "SEW-01" (type SEWING, status INACTIVE) exists
    When a user filters equipment by type LOOM and status ACTIVE
    Then only "LOOM-01" is returned

  # Wave 2 — deactivate/reactivate (@m-failure: conflict on delete with references)
  @w2 @m-failure
  Scenario: Deactivate a machine and exclude it from routing picklists
    Given equipment "LOOM-01" (status ACTIVE) exists
    And routing step "Cut panels" references machine "LOOM-01"
    When a maintenance lead deactivates equipment "LOOM-01"
    Then equipment "LOOM-01" has status INACTIVE
    And routing picklists do not offer "LOOM-01" as an active machine

  @w2 @m-failure
  Scenario: Reject deleting equipment referenced by routing steps
    Given equipment "LOOM-01" (status ACTIVE) exists
    And routing step "Cut panels" references machine "LOOM-01"
    When a user attempts to delete equipment "LOOM-01"
    Then the request is rejected with a typed error
    And equipment "LOOM-01" still exists with status ACTIVE

  # Wave 3 — authorization + lifecycle completion (@m-ownership: roles, access control)
  @w3 @m-ownership
  Scenario: Reactivate a machine after repair
    Given equipment "LOOM-01" (status INACTIVE) exists
    When a maintenance lead reactivates equipment "LOOM-01"
    Then equipment "LOOM-01" has status ACTIVE
    And routing picklists offer "LOOM-01" as an active machine

  # Wave 3 — authorization (@m-ownership: roles, access control)
  @w3 @m-ownership
  Scenario: Maintenance lead manages equipment; planner views only
    Given a maintenance lead is signed in
    When the maintenance lead registers equipment "LOOM-02"
    Then equipment "LOOM-02" is created successfully
    And a production planner can view equipment "LOOM-02"
    And the production planner cannot register or deactivate equipment

  @w3 @m-ownership
  Scenario: Deny equipment manage without the manage grant
    Given a user without the equipment.manage grant is signed in
    When the user attempts to deactivate equipment "LOOM-01"
    Then the request is rejected with a permission-denied error

  # Wave 4 — durability after restart (@m-outcome: observable signal)
  @w4 @m-outcome
  Scenario: Equipment status survives application restart
    Given equipment "LOOM-01" (status INACTIVE) exists
    When the application restarts
    Then equipment "LOOM-01" still has status INACTIVE
    And routing picklists still exclude "LOOM-01"

  # Wave 5 — empty state and field errors (@m-ux: empty/loading/error/permission-denied)
  @w5 @m-ux
  Scenario: Empty equipment list offers a create path and shows field errors on bad input
    Given no equipment exists
    When a user opens the equipment list
    Then the list is empty and shows a create-equipment path
    And submitting a blank reference code shows a field-level error next to the reference field
