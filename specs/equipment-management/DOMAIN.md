# Domain model: equipment-management

> The domain contract for this feature (D019): ubiquitous language,
> bounded contexts, aggregates and invariants. Fill every section. `simple`
> tier means the feature introduces no NEW domain concepts — say so
> explicitly and name the owning context; it is not a blank file. Deeper
> tiers are checked semantically by the spec audit and wave reviewer.

**Tier:** standard

## Ubiquitous language

- Equipment: a production machine (loom, sewing, cutting, finishing, other)
  registered and managed by the product — used in scenario/story/API/screen.
- Reference code: stable equipment code (up to 64 characters), unique across
  the registry — used in scenario/story/API/screen.
- Label: human-readable equipment name — used in scenario/story/API/screen.
- Type: equipment class (`LOOM`, `SEWING`, `CUTTING`, `FINISHING`, `OTHER`)
  — used in scenario/story/API/screen.
- Status: `ACTIVE` (available for routing) or `INACTIVE` (excluded from
  routing picklists, retained in history) — used in scenario/story/API/screen.
- Deactivate: mark equipment INACTIVE; cannot delete equipment referenced by
  routing steps — used in scenario/story/API/screen.
- Reactivate: return INACTIVE equipment to ACTIVE — used in scenario/story/API/screen.

## Bounded contexts

- Equipment context: owns Equipment aggregate, reference code, label, type,
  status, create/deactivate/reactivate lifecycle.
- Order context: owns Order and routing steps; reads equipment status for
  `machineId` validation (`machineExists`/`machineActive` ports); depends on
  Equipment context as a read-only ACL (translation: equipment reference code
  ↔ routing `machineId`).
- Identity context: owns roles and access grants; Equipment context declares
  `equipment.view` and `equipment.manage` grants; no dependency from Equipment
  to Identity beyond role resolution.
- New concepts introduced: Equipment, ReferenceCode, EquipmentType,
  EquipmentStatus (all new to this context; machine reference previously lived
  only as read-only seed data in Order context).

## Domain model

- Equipment aggregate: root entity with reference code (unique), label, type,
  status, location note, createdAt, updatedAt. Invariants: reference code
  unique; status is ACTIVE or INACTIVE; a deactivated equipment referenced by
  routing steps cannot be deleted.
- Entities / value objects added: Equipment (aggregate root).
- Transaction boundary: each equipment write (create, deactivate, reactivate)
  commits in its own transaction; no transaction spans aggregates.

## Integration style

- Equipment → Order: synchronous read-only calls — Order context validates
  routing `machineId` against equipment existence and active status; no events
  emitted by equipment.
- Strongly consistent: equipment create/deactivate/reactivate must be
  immediately visible to routing validation (read-after-write consistency).
- Eventual: none required in v1.

## External translations

- None — no external systems or models enter this context in v1.
