create table activity (
                          event_id  uuid primary key,
                          task_id   uuid not null,
                          kind      text not null,              -- CREATED, COMPLETED
                          actor     text not null,
                          title     text,
                          at        timestamptz not null
);
create index idx_activity_at on activity (at desc);
create index idx_activity_task on activity (task_id);