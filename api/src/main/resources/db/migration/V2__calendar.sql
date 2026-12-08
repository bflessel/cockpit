create table calendar_entries (
                                  owner      text not null,
                                  uid        text not null,
                                  summary    text not null,
                                  starts_at  timestamptz not null,
                                  ends_at    timestamptz not null,
                                  all_day    boolean not null,
                                  primary key (owner, uid)
);
create index idx_calendar_entries_start on calendar_entries (starts_at);