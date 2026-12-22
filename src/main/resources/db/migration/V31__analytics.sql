create table report_snapshots(
 id uuid primary key, owner_id bigint not null references employees, period_start date not null, period_end date not null,
 department varchar(80),office varchar(100), payroll boolean not null, payload text not null,
 created timestamp with time zone not null, expires timestamp with time zone not null,
 delivery_day date, constraint one_delivery unique(owner_id,delivery_day),
 check(period_start<=period_end and created<expires)
);
create index report_history on report_snapshots(owner_id,expires);
create table report_subscriptions(
 id uuid primary key, owner_id bigint not null references employees, due date not null, enabled boolean not null,
 constraint subscriber unique(owner_id)
);
