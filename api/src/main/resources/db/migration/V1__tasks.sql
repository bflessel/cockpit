create table tasks (
                       id          uuid primary key,
                       title       text not null,
                       assignee    text,
                       due_date    date,
                       done        boolean not null default false,
                       created_by  text not null,
                       created_at  timestamptz not null,
                       done_at     timestamptz
);

create table processed_events (
                                  event_id     uuid primary key,
                                  processed_at timestamptz not null default now()
);