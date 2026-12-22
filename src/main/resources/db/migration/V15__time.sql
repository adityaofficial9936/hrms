create table calendar_dates(
 id uuid primary key, title varchar(100) not null, event_day date not null, office varchar(100) not null,
 category varchar(20) not null, annual boolean not null,
 constraint calendar_unique unique(event_day,office,title)
);
create table roster(
 id uuid primary key, employee bigint not null references employees, work_day date not null,
 revision int not null, unique(employee,work_day,revision),
 zone varchar(80) not null, starts timestamp with time zone not null, ends timestamp with time zone not null,
 grace int not null, break_min int not null, flexible boolean not null, check(ends>starts)
);
create index roster_dates on roster(work_day,employee);
alter table attendance add column minutes_worked int;
alter table attendance add column late_min int;
alter table attendance add column early_min int;
alter table attendance add column extra_min int;
alter table attendance add column day_credit varchar(16);
alter table attendance add column zone varchar(80);
create table clock_sessions(
 id uuid primary key, employee bigint not null references employees, work_day date not null,
 zone varchar(80) not null, mode_name varchar(16) not null,
 started timestamp with time zone not null, finished timestamp with time zone,
 paused timestamp with time zone, break_ms bigint default 0 not null,
 open_for bigint unique, check((finished is null and open_for is not null and open_for=employee) or
 (finished is not null and finished>=started and open_for is null))
);
create index clock_dates on clock_sessions(employee,work_day);
create table time_changes(
 id uuid primary key, employee bigint not null references employees, work_day date not null,
 session_id uuid references clock_sessions, category varchar(12) not null,
 starts timestamp with time zone not null, ends timestamp with time zone not null, zone varchar(80) not null,
 reason varchar(300) not null, state varchar(12) default 'Pending' not null,
 reviewer bigint references employees, created timestamp with time zone default current_timestamp not null,
 revision int not null, check(ends>starts)
);
create index time_pending on time_changes(state,employee,work_day);
create table time_cutoffs(id uuid primary key, through_day date not null, author bigint not null references employees);
