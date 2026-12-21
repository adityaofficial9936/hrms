alter table departments add column parent_name varchar(80);
alter table employees add column manager_id bigint references employees(id);
alter table employees add column employment_type varchar(20) not null default 'Permanent';
alter table employees add column probation_end date;
alter table employees add column office varchar(100);
alter table employees add column legal_entity varchar(100);
alter table employees add column grade varchar(100);
alter table employees add column business_unit varchar(100);
alter table employees add column cost_center varchar(100);
alter table employees add column employee_code varchar(50);
alter table employees add column revision int not null default 0;
alter table employees add constraint code_unique unique(employee_code);
create index manager_lookup on employees(manager_id);

create table organization_settings(
 singleton int default 1 not null check(singleton=1),
 display_name varchar(100) not null, zone varchar(80) not null, currency varchar(3) not null,
 fiscal_start int not null check(fiscal_start between 1 and 12),
 working_days varchar(32) not null, prefix varchar(12) not null,
 constraint settings_unique unique(singleton)
);
create table org_items(
 id bigint generated always as identity primary key,
 kind varchar(30) not null, name varchar(100) not null, details varchar(1600) not null,
 constraint item_unique unique(kind,name)
);
create table employment_history(
 id bigint generated always as identity primary key,employee bigint not null references employees(id),
 event varchar(40) not null, details varchar(2500) not null,
 actor bigint not null references employees(id), created timestamp with time zone default current_timestamp not null
);
create index employee_events on employment_history(employee,id);
create table profile_changes(
 id bigint generated always as identity primary key,employee bigint not null references employees(id),
 phone varchar(40),emergency varchar(200),education varchar(500),previous_employment varchar(500),skills varchar(500),
 status varchar(16) not null check(status in ('Pending','Approved','Rejected')),
 reviewer bigint references employees(id), created timestamp with time zone default current_timestamp not null,
 check(reviewer is null or reviewer<>employee)
);
create index change_employee on profile_changes(employee,status,id);
create table personnel_records(
 id bigint generated always as identity primary key,employee bigint not null references employees(id),
 kind varchar(40) not null, effective date not null, details varchar(500) not null,
 amount numeric(14,2),currency varchar(3),actor bigint not null references employees(id),
 created timestamp with time zone default current_timestamp not null
);
create index record_employee on personnel_records(employee,effective);
