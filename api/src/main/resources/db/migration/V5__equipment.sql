-- Equipment management registry with lifecycle status.

create table equipment (
    id            uuid primary key,
    reference_code varchar(64) not null,
    label         text         not null,
    type          varchar(16)  not null,
    status        varchar(16)  not null,
    location_note text,
    created_at    timestamptz  not null,
    constraint equipment_type_known check (
        type in ('LOOM', 'SEWING', 'CUTTING', 'FINISHING', 'OTHER')
    ),
    constraint equipment_status_known check (
        status in ('ACTIVE', 'INACTIVE')
    ),
    constraint equipment_reference_code_nonblank check (length(trim(reference_code)) > 0),
    constraint equipment_label_nonblank check (length(trim(label)) > 0)
);

create unique index equipment_reference_code_lower_uq on equipment (lower(reference_code));
create index equipment_type_status_idx on equipment (type, status);
