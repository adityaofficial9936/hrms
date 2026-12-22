create table pay_rules(
 id uuid primary key, author bigint not null references employees, jurisdiction varchar(60) not null,
 applicability varchar(120) not null, code varchar(30) not null, version_label varchar(40) not null,
 starts date not null, ends date not null, check(ends>=starts),
 evidence text not null, created timestamp with time zone default current_timestamp not null,
 constraint rule_version_key unique(jurisdiction,applicability,code,version_label)
);
create table pay_terms(
 id uuid primary key, author bigint not null references employees, employee bigint not null references employees,
 effective date not null, revision int not null, currency varchar(3) not null, components text not null,
 created timestamp with time zone default current_timestamp not null, unique(employee,effective,revision)
);
create table pay_changes(
 id uuid primary key, author bigint not null references employees, employee bigint not null references employees,
 period_start date not null, currency varchar(3) not null, category varchar(24) not null,
 amount numeric(16,2) not null check(amount>0), reverses uuid unique references pay_changes,
 created timestamp with time zone default current_timestamp not null
);
create index pay_changes_month on pay_changes(period_start,employee);
create table pay_checks(
 id uuid primary key, reviewer bigint not null references employees, rule_id uuid references pay_rules,
 terms_id uuid references pay_terms, stage varchar(12) not null, accepted boolean not null,
 created timestamp with time zone default current_timestamp not null,
 check((rule_id is null)<>(terms_id is null)),unique(rule_id,stage),unique(terms_id,stage)
);
create table pay_previews(
 id uuid primary key, author bigint not null references employees, period_start date not null,
 currency varchar(3) not null, snapshot text not null, created timestamp with time zone default current_timestamp not null,
 constraint preview_month unique(period_start)
);
