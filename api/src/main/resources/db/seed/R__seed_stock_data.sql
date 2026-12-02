-- Demo inventory is loaded in dev/test only; production stock must be entered
-- by an authorized inventory manager.

insert into material (id, code, label, kind, unit, supplier_ref, active, created_at) values
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1', 'MAT-THREAD-COTTON-20', 'Cotton thread 20/2', 'THREAD', 'kg', 'SUP-001', true, '2026-01-01T00:00:00Z'),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2', 'MAT-SUPPLY-ZIP-40', 'Zip fastener 40 cm', 'SUPPLY', 'pcs', 'SUP-014', true, '2026-01-01T00:00:00Z'),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa3', 'MAT-FABRIC-POPLINE-150', 'Poplin fabric 150 g/m', 'FABRIC', 'm', 'SUP-027', true, '2026-01-01T00:00:00Z'),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa4', 'MAT-FABRIC-LINEN-200', 'Linen fabric 200 g/m', 'FABRIC', 'm', 'SUP-031', true, '2026-01-01T00:00:00Z')
on conflict do nothing;

insert into stock_movement (
    id, material_id, location_code, movement_type, quantity, reason,
    actor_id, idempotency_key, created_at
) values
    (
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb1',
        'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
        'MAIN', 'RECEIPT', 100, 'opening stock',
        'system-seed', 'seed-opening-stock:thread-main', '2026-01-01T00:00:00Z'
    ),
    (
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb2',
        'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
        'SECONDARY', 'RECEIPT', 40, 'opening stock',
        'system-seed', 'seed-opening-stock:thread-secondary', '2026-01-01T00:00:00Z'
    ),
    (
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb3',
        'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2',
        'MAIN', 'RECEIPT', 500, 'opening stock',
        'system-seed', 'seed-opening-stock:zip-main', '2026-01-01T00:00:00Z'
    ),
    (
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb4',
        'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa3',
        'MAIN', 'RECEIPT', 250, 'opening stock',
        'system-seed', 'seed-opening-stock:poplin-main', '2026-01-01T00:00:00Z'
    )
on conflict do nothing;
