create table ai_usage (
                          day     date not null,
                          person  text not null,
                          calls   int  not null,
                          primary key (day, person)
);