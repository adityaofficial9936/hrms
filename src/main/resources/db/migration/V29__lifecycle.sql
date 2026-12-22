create table departures(
 id uuid primary key, employee bigint not null references employees, pending_employee bigint references employees,
 submitted date not null, last_day date not null, reason varchar(400) not null, state varchar(16) not null default 'Requested',
 cutoff timestamp with time zone, approver bigint references employees, handover varchar(500), interview varchar(500),
 department_ok bigint references employees, finance_ok bigint references employees, rehire boolean,
 settlement numeric(14,2), encashment numeric(14,2), currency varchar(3) not null,
 constraint open_departure unique(pending_employee), check(last_day>=submitted),check(approver<>employee),
 check(state in ('Requested','Scheduled','Declined','Withdrawn','Archived'))
);
create index departure_access on departures(employee,cutoff);
create table benefit_plans(
 id uuid primary key, title varchar(100) not null, eligibility varchar(20) not null, opens date not null, closes date not null,
 starts date not null, ends date not null, monthly numeric(14,2) not null, currency varchar(3) not null,
 constraint plan_version unique(title,starts), check(opens<=closes and closes<=starts and starts<=ends and monthly>=0)
);
create table benefit_choices(
 id uuid primary key, employee bigint not null references employees, plan_id uuid not null references benefit_plans,
 dependents int not null check(dependents between 0 and 99), elected date not null, constraint one_choice unique(employee,plan_id)
);
create table staffing_targets(
 id uuid primary key, department varchar(80) not null, title varchar(80) not null,
 horizon date not null, seats int not null check(seats>0), budget numeric(14,2) not null check(budget>=0),
 currency varchar(3) not null,critical boolean not null, constraint position_target unique(department,title,horizon)
);
create table successors(
 id uuid primary key, author bigint not null references employees, position_id uuid not null references staffing_targets,
 candidate bigint not null references employees, readiness varchar(40) not null, check(author<>candidate),
 constraint one_nomination unique(author,position_id,candidate)
);
