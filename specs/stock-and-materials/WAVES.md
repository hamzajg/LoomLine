# Waves — stock-and-materials

Each wave IS an iteration: a time-boxed, independently shippable
increment — one branch, one PR, green tests, demoable outcome.
Do not start wave N+1 until wave N merges.

## Wave 1 — iteration 1

Scenarios proven by this wave:
- Create a material with a stable code
- Administrator can assign the inventory-manager role
- Inventory-manager role grants stock-only management
- List and filter materials
- Post a stock receipt
- Post a stock issue
- Page through stock movements by cursor
- Reject a movement with unknown material or location
- Reject a movement with non-positive quantity
- Reject a movement with unsupported quantity precision
- Require an idempotency key for movement writes
- Retry after timeout does not duplicate a movement
- Reject reusing an idempotency key with a different movement payload

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US1 | As an inventory manager, I want to manage material masters, so that stock items have stable codes, kinds, units, and supplier references | M | — | create/list/filter only; deactivate is the delete path once movements exist |
| US2 | As an inventory manager, I want to post stock receipts, issues, and adjustments, so that the ledger reflects physical stock movement | M | — | append-only movements; typed validation; durable actor-scoped idempotency; stable cursor pagination; kg/m precision to 3 decimals; pcs whole; adjustment reason required |
| US3 | As a production supervisor, I want to read derived stock levels by material and location, so that availability answers come from the product | S | — | level is derived from movements, never a second write model |
| US7 | As an administrator, I want to assign a dedicated inventory-manager role, so that stock changes are limited to designated users | S | — | administrator assigns the role; it grants stock.view/manage only and no unrelated section access |

## Wave 2 — iteration 2

Scenarios proven by this wave:
- Post a movement from the stock screen
- View stock levels read-only as supervisor
- Show an empty stock workspace with a create path

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US4 | As an inventory manager, I want stock screens for materials, movements, and levels, so that daily stock work does not leave the product | M | US1, US2, US3, US7 | manage vs view grants; inventory-manager role; empty states; field-level errors |
| US5 | As a production supervisor, I want stock access to stay read-only, so that only authorized managers can change inventory truth | S | US1, US2, US3, US7 | reuse section grant contract; no client-side authorization decisions |

## Wave 3 — iteration 3

Scenarios proven by this wave:
- Adjust stock with a required reason
- Reject an adjustment without a reason
- Reject an issue that would make the balance negative
- Reject an adjustment that would make the balance negative
- Block new movements for inactive materials
- Concurrent issues cannot drive a location below zero
- Keep stock levels scoped by location
- Prevent deleting a material that has movements
- Deny stock manage actions without the manage grant

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US6 | As an inventory manager, I want stock guardrails enforced, so that corrections are explicit and balances cannot silently go negative | M | US4, US5 | reason for every adjustment, no-negative issues/adjustments, inactive-material rejection, location scoping, no delete-with-history |

## Wave 4 — iteration 4

Scenarios proven by this wave:
- Reloads preserve movements and derived levels

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US8 | As a production supervisor, I want stock movements and levels to survive a reload, so that recorded availability remains trustworthy | S | US2, US3 | append-only movement history and its derived level remain consistent after restart |

## Wave 5 — iteration 5

Scenarios proven by this wave:
- Every active material/location pair has a derived level

| Item | Title | Size | Deps | Notes |
|------|-------|------|------|-------|
| US9 | As an inventory manager, I want a level for every active material/location pair, so that zero stock is explicit rather than missing | S | US3, US8 | return zero for active pairs with no movements; measure the 100% reference-material coverage target |
