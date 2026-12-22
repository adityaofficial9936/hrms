create table integration_probes(
 id uuid primary key,author bigint not null references employees,
 created timestamp with time zone not null default current_timestamp,
 state varchar(16) not null default 'Queued' check(state in ('Queued','Sending','Retry','Awaiting','Delivered','Failed','Reconcile','Cancelled','Confirmed','NotReceived')),
 attempts int not null default 0 check(attempts between 0 and 3),
 next_at timestamp with time zone not null default current_timestamp,
 reviewed_by bigint references employees, reviewed_at timestamp with time zone
);
create index pending_probe on integration_probes(state,next_at);
create table integration_receipts(
 id uuid primary key,probe_id uuid not null references integration_probes,
 received timestamp with time zone not null default current_timestamp,
 constraint one_receipt unique(probe_id)
);
create table status_keys(
 id uuid primary key,author bigint not null references employees,
 label varchar(80) not null,digest varchar(64) not null unique,
 created timestamp with time zone not null default current_timestamp,
 expires timestamp with time zone not null,revoked timestamp with time zone,revoked_by bigint references employees,
 check((revoked is null)=(revoked_by is null))
);
