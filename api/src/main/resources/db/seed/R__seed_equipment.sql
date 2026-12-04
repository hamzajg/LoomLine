-- Demo equipment is loaded in dev/test only; production equipment must be entered
-- by an authorized maintenance lead.

insert into equipment (id, reference_code, label, type, status, location_note, created_at) values
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1', 'LOOM-01', 'Main Loom A', 'LOOM', 'ACTIVE', 'Weaving shed, bay 1', '2026-01-01T00:00:00Z'),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2', 'SEW-01', 'Sewing Station 1', 'SEWING', 'ACTIVE', 'Assembly floor, row 3', '2026-01-01T00:00:00Z'),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa3', 'CUT-01', 'Panel Cutter', 'CUTTING', 'INACTIVE', 'Cutting shop, under repair', '2026-01-01T00:00:00Z')
on conflict do nothing;
