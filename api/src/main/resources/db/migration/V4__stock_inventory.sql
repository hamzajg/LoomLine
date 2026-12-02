-- Raw-material inventory with an append-only movement ledger.

create table stock_location (
    code   varchar(32) primary key,
    label  text        not null,
    active boolean     not null default true,
    constraint stock_location_code_upper check (code = upper(code))
);

insert into stock_location (code, label) values
    ('MAIN', 'Main store'),
    ('SECONDARY', 'Secondary store');

create table material (
    id          uuid primary key,
    code        varchar(128) not null,
    label       text         not null,
    kind        varchar(16)  not null,
    unit        text         not null,
    supplier_ref text,
    active      boolean      not null default true,
    created_at  timestamptz  not null,
    constraint material_kind_known check (kind in ('THREAD', 'SUPPLY', 'FABRIC')),
    constraint material_code_nonblank check (length(trim(code)) > 0),
    constraint material_label_nonblank check (length(trim(label)) > 0),
    constraint material_unit_nonblank check (length(trim(unit)) > 0)
);

create unique index material_code_lower_uq on material (lower(code));
create index material_kind_active_idx on material (kind, active);

create table stock_movement (
    id               uuid primary key,
    material_id      uuid          not null references material (id),
    location_code    varchar(32)   not null references stock_location (code),
    movement_type    varchar(16)   not null,
    quantity         numeric(38,3) not null,
    reason           text,
    actor_id         varchar(255)  not null,
    idempotency_key  varchar(255)  not null,
    created_at       timestamptz   not null,
    constraint stock_movement_type_known check (
        movement_type in ('RECEIPT', 'ISSUE', 'ADJUSTMENT')
    ),
    constraint stock_movement_quantity_valid check (
        (movement_type in ('RECEIPT', 'ISSUE') and quantity > 0)
        or (movement_type = 'ADJUSTMENT' and quantity <> 0)
    ),
    constraint stock_movement_adjustment_reason check (
        movement_type <> 'ADJUSTMENT'
        or (reason is not null and length(trim(reason)) > 0)
    ),
    constraint stock_movement_actor_nonblank check (length(trim(actor_id)) > 0),
    constraint stock_movement_key_nonblank check (length(trim(idempotency_key)) > 0),
    constraint stock_movement_actor_key_uq unique (actor_id, idempotency_key)
);

create index stock_movement_material_location_idx
    on stock_movement (material_id, location_code, created_at);
create index stock_movement_created_id_idx
    on stock_movement (created_at desc, id desc);
create index stock_movement_material_created_id_idx
    on stock_movement (material_id, created_at desc, id desc);
