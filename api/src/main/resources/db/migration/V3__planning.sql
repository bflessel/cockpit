create table presence (
                          day     date not null,
                          person  text not null,
                          place   text not null,            -- MAISON, BUREAU, ABSENT
                          primary key (day, person)
);

create table unavailability (
                                id         uuid primary key,
                                person     text not null,
                                starts_at  timestamptz not null,
                                ends_at    timestamptz not null
);
create index idx_unavailability_start on unavailability (starts_at);

create table conflicts (
                           day        date not null,
                           rule       text not null,
                           message    text not null,
                           starts_at  timestamptz not null,
                           ends_at    timestamptz not null
);
create index idx_conflicts_day on conflicts (day);

create table notifications (
                               event_id    uuid primary key,
                               message     text not null,
                               created_at  timestamptz not null default now()
);