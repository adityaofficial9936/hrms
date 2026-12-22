create table leave_policies(
 id uuid primary key, kind varchar(20) not null, effective date not null,
 allowance int not null check(allowance between 0 and 366), carry int not null check(carry between 0 and 366),
 monthly boolean not null, probation_allowed boolean not null, sandwich boolean not null, two_step boolean not null,
 author bigint not null references employees, created timestamp with time zone default current_timestamp not null,
 constraint leave_effective unique(kind,effective)
);
alter table leaves add column policy_id uuid references leave_policies;
alter table leaves add column duration_minutes int check(duration_minutes>0);
alter table leaves add column review_stage varchar(12) default 'Standard' not null;
alter table leaves add column delegate_id bigint references employees;
alter table leaves add column delegated_until date;
alter table leaves add column first_reviewer bigint references employees;
create table leave_ledger(
 id uuid primary key, employee bigint not null references employees, kind varchar(20) not null,
 leave_year int not null, request_id bigint references leaves, actor bigint not null references employees,
 movement varchar(24) not null, delta_minutes int not null, created timestamp with time zone default current_timestamp not null,
 unique(request_id,movement)
);
create index leave_accounts on leave_ledger(employee,leave_year,kind);
