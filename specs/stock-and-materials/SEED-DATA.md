# Seed data — stock-and-materials

Contract for stock reference and demo data. The versioned migration creates
the read-only stock locations in every environment. The repeatable dev/test
seed creates demo materials and opening movements; production starts without
demo materials or fabricated balances, and authorized inventory managers
create real materials and record the first receipts.

## Stock locations

| key       | label     | notes |
|-----------|-----------|-------|
| MAIN      | Main store | default receiving and issue location |
| SECONDARY | Secondary store | used to prove level scoping |

Locations are read-only reference data in v1. Codes are stable uppercase keys;
labels are display text.

## Materials

| code            | label                 | kind    | unit | supplier_ref | notes |
|-----------------|-----------------------|---------|------|--------------|-------|
| MAT-THREAD-COTTON-20   | Cotton thread 20/2    | THREAD  | kg   | SUP-001      | primary demo thread |
| MAT-SUPPLY-ZIP-40    | Zip fastener 40 cm    | SUPPLY  | pcs  | SUP-014      | primary demo supply |
| MAT-FABRIC-POPLINE-150 | Poplin fabric 150 g/m | FABRIC  | m    | SUP-027      | primary demo fabric |
| MAT-FABRIC-LINEN-200     | Linen fabric 200 g/m  | FABRIC  | m    | SUP-031      | secondary fabric for filtering |

Rules for the seed:

- Codes are unique case-insensitively and stable across environments.
- `kind` is one of `THREAD`, `SUPPLY`, `FABRIC`.
- `unit` is a non-blank display unit (`kg`, `pcs`, `m`).
- `kg` and `m` quantities use up to three decimal places; `pcs` quantities
  are whole numbers.
- `supplier_ref` is optional reference text, not a managed supplier record.
- Materials seed as `active = true`.

## Opening movements

To make demo levels non-zero without hand-editing balances, seed opening
`RECEIPT` movements with fixed UUIDs and `created_at` ordered before demo
activity:

| material         | location  | type    | quantity | reason            |
|------------------|-----------|---------|----------|-------------------|
| MAT-THREAD-COTTON-20    | MAIN      | RECEIPT | 100 kg   | opening stock     |
| MAT-THREAD-COTTON-20    | SECONDARY | RECEIPT | 40 kg    | opening stock     |
| MAT-SUPPLY-ZIP-40     | MAIN      | RECEIPT | 500 pcs  | opening stock     |
| MAT-FABRIC-POPLINE-150  | MAIN      | RECEIPT | 250 m    | opening stock     |

Opening receipts are demo data, not an import path. They must obey the same
movement validation as user-posted movements.

## Derived levels

The level read includes every active material/location pair, not only pairs
with movements. Pairs without an opening or user movement report `0`; no
synthetic zero movement is written to the immutable ledger.
