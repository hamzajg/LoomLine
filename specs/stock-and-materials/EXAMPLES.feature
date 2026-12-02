# stock-and-materials — specifications by example
# Scenario tags @w<N> map items to delivery waves (see WAVES.md / BACKLOG.md).

Feature: stock-and-materials

  @w1 @happy-path
  Scenario: Create a material with a stable code
    Given a user with the inventory-manager role
    When they create a THREAD material with code MAT-THREAD-COTTON-20, label Cotton thread 20/2, unit kg, and supplier reference SUP-001
    Then the material is stored active and can be found by code, label, kind, and supplier reference

  @w1 @m-ownership
  Scenario: Administrator can assign the inventory-manager role
    Given an administrator is assigning roles to a user
    When they choose the inventory-manager role
    Then the role is available to assign and grants stock.view and stock.manage only

  @w1 @m-ownership
  Scenario: Inventory-manager role grants stock-only management
    Given a user has only the inventory-manager role
    When they read navigation and request stock management and production orders
    Then Stock is available with view and manage grants, while production orders are denied

  @w1
  Scenario: List and filter materials
    Given several materials exist across THREAD, SUPPLY, and FABRIC kinds
    When a user with stock.view lists materials filtered by kind SUPPLY and search text zip
    Then only matching materials are returned with code, label, kind, unit, supplier reference, and active flag

  @w1 @happy-path
  Scenario: Post a stock receipt
    Given material MAT-THREAD-COTTON-20 exists and stock location MAIN is available
    When a user with stock.manage posts a RECEIPT of 100.125 kg at MAIN
    Then the movement is stored immutably and the derived level for MAT-THREAD-COTTON-20 at MAIN is 100.125 kg

  @w1
  Scenario: Post a stock issue
    Given MAT-THREAD-COTTON-20 has a derived level of 100.125 kg at MAIN
    When a user with stock.manage posts an ISSUE of 30.125 kg at MAIN
    Then the derived level for MAT-THREAD-COTTON-20 at MAIN becomes 70 kg and the issue movement is listed

  @w1
  Scenario: Page through stock movements by cursor
    Given a material has more movements than the requested page size
    When an authorized user lists movements with a limit and follows nextCursor
    Then each page is bounded, movement IDs are not repeated, and the full history is traversed in stable order

  @w1 @edge-case
  Scenario: Reject a movement with unknown material or location
    Given no material with code UNKNOWN-MAT exists and location NOWHERE is not seeded
    When a user with stock.manage posts a RECEIPT for UNKNOWN-MAT at NOWHERE
    Then the request fails with typed field errors for material and location and no movement or level change is stored

  @w1 @edge-case
  Scenario: Reject a movement with non-positive quantity
    Given material MAT-THREAD-COTTON-20 exists and location MAIN is available
    When a user with stock.manage posts a RECEIPT with quantity 0
    Then the request fails with a typed quantity error and no movement is stored

  @w1 @edge-case
  Scenario: Reject a movement with unsupported quantity precision
    Given a material uses unit kg or pcs and location MAIN is available
    When a user with stock.manage posts a quantity with four decimal places for kg or a fractional quantity for pcs
    Then the request fails with a typed quantity error and no movement is stored

  @w1 @edge-case
  Scenario: Require an idempotency key for movement writes
    Given an authorized inventory manager submits a movement without an Idempotency-Key
    When the request is validated
    Then it is rejected with a typed validation error and no movement or level change is stored

  @w2 @happy-path
  Scenario: Post a movement from the stock screen
    Given a user with the inventory-manager role is signed in and MAT-THREAD-COTTON-20 has level 70 kg at MAIN
    When they open Stock > Movements, choose ISSUE, enter 10 kg at MAIN, and submit
    Then the stock screen shows the saved movement and the level for MAT-THREAD-COTTON-20 at MAIN becomes 60 kg without a page reload error

  @w2
  Scenario: View stock levels read-only as supervisor
    Given a production supervisor is signed in and MAT-THREAD-COTTON-20 has movements at MAIN and SECONDARY
    When they open Stock > Levels
    Then they see the derived balance for each material and location with movement history available read-only and no create, edit, post, or delete controls

  @w2 @m-ux @edge-case
  Scenario: Show an empty stock workspace with a create path
    Given no materials exist yet and a user with the inventory-manager role is signed in
    When they open Stock > Materials
    Then they see an empty state explaining that no materials exist and a clear New material action, while a supervisor sees the same empty state without the action

  @w3 @edge-case
  Scenario: Adjust stock with a required reason
    Given MAT-THREAD-COTTON-20 has a derived level of 60 kg at MAIN
    When a user with stock.manage posts an ADJUSTMENT with delta -5 kg and reason "cycle count variance"
    Then the derived level becomes 55 kg and the movement stores the signed delta and reason

  @w3 @edge-case
  Scenario: Reject an adjustment without a reason
    Given MAT-THREAD-COTTON-20 has a derived level of 60 kg at MAIN
    When a user with stock.manage posts an ADJUSTMENT with delta +2 kg and no reason
    Then the request fails with a typed reason error and no movement is stored

  @w3 @m-failure @edge-case
  Scenario: Reject an issue that would make the balance negative
    Given MAT-THREAD-COTTON-20 has a derived level of 10 kg at MAIN
    When a user with stock.manage posts an ISSUE of 11 kg at MAIN
    Then the request fails with a typed insufficient-stock error, the derived level remains 10 kg, and no movement is stored

  @w3 @edge-case
  Scenario: Reject an adjustment that would make the balance negative
    Given MAT-THREAD-COTTON-20 has a derived level of 3 kg at MAIN
    When a user with stock.manage posts an ADJUSTMENT with delta -5 kg and reason "cycle count variance"
    Then the request fails with a typed insufficient-stock error, the derived level remains 3 kg, and no movement is stored

  @w3 @edge-case
  Scenario: Block new movements for inactive materials
    Given MAT-THREAD-COTTON-20 is inactive and has readable movement history
    When a user with stock.manage attempts a RECEIPT, ISSUE, or ADJUSTMENT for it
    Then every new movement is rejected and the existing history remains unchanged and readable

  @w1
  Scenario: Retry after timeout does not duplicate a movement
    Given an inventory manager posts a RECEIPT with an idempotency key and the server commits it but the response is lost
    When the same actor retries the same normalized request with the same key
    Then the original movement is returned and the derived level includes the receipt exactly once

  @w3 @m-failure
  Scenario: Concurrent issues cannot drive a location below zero
    Given a material has a balance of 5 pcs at MAIN
    When two concurrent requests each issue 4 pcs from MAIN
    Then only one issue is accepted and the resulting balance is 1 pc

  @w1 @edge-case
  Scenario: Reject reusing an idempotency key with a different movement payload
    Given an inventory manager has posted a movement with an idempotency key
    When the same actor reuses that key for a different material, location, type, quantity, or reason
    Then the request fails with a typed conflict and no additional movement or level change is stored

  @w4 @m-data
  Scenario: Reloads preserve movements and derived levels
    Given MAT-THREAD-COTTON-20 has a RECEIPT of 100 kg at MAIN
    When the application restarts and a supervisor reloads stock levels and movement history
    Then the receipt remains immutable and the derived level is still 100 kg

  @w5 @m-outcome
  Scenario: Every active material/location pair has a derived level
    Given the four seeded materials and two seeded locations have only four opening movements
    When an authorized user reads stock levels
    Then all eight active material/location pairs are present, pairs without movements have level 0, and every non-zero level equals its movement sum

  @w3
  Scenario: Keep stock levels scoped by location
    Given MAT-THREAD-COTTON-20 has a RECEIPT of 100 kg at MAIN and a RECEIPT of 40 kg at SECONDARY
    When an authorized user reads stock levels
    Then MAIN shows 100 kg and SECONDARY shows 40 kg as separate balances for the same material

  @w3 @edge-case
  Scenario: Prevent deleting a material that has movements
    Given MAT-THREAD-COTTON-20 has at least one stock movement
    When a user with stock.manage tries to delete MAT-THREAD-COTTON-20
    Then the request fails with a typed conflict explaining that materials with movements must be deactivated, and the material remains readable

  @w3
  Scenario: Deny stock manage actions without the manage grant
    Given a user can view stock but lacks the stock manage grant
    When they try to create a material or post a movement
    Then the request is denied with the same access-denied contract used by other protected sections and no stock data changes
