create table flow_rules(
 id uuid primary key, label varchar(80) not null, version int not null,
 route varchar(64) not null, hours int not null check(hours between 1 and 720),
 threshold numeric(14,2), currency varchar(3) not null, author bigint not null references employees(id),
 constraint rule_version unique(label,version)
);
create table flow_requests(
 id uuid primary key, rule_id uuid not null references flow_rules(id),
 owner_id bigint not null references employees(id), subject varchar(160) not null,
 department varchar(80) not null, amount numeric(14,2) not null,
 stage int default 1 not null, state varchar(12) default 'Pending' not null check(state in ('Pending','Approved','Rejected','Cancelled')),
 created timestamp with time zone default current_timestamp not null
);
create index flow_owner on flow_requests(owner_id,created);
create table flow_tasks(
 id uuid primary key, request_id uuid not null references flow_requests(id),
 stage int not null, required_role varchar(30) not null, assignee bigint not null references employees(id),
 substitute bigint references employees(id), expires timestamp with time zone,
 due timestamp with time zone, reminded boolean default false not null, escalated boolean default false not null,
 state varchar(12) not null check(state in ('Waiting','Pending','Approved','Rejected','Cancelled')),
 unique(request_id,required_role), check(assignee<>substitute)
);
create index flow_inbox on flow_tasks(state,due);
create table flow_events(
 id bigint generated always as identity primary key, request_id uuid not null references flow_requests(id),
 actor bigint references employees(id), action_name varchar(100) not null, note varchar(400) not null,
 created timestamp with time zone default current_timestamp not null
);
create index flow_timeline on flow_events(request_id,id);
alter table employees add column alert_email boolean default false not null;
create table notices(
 id uuid primary key, recipient bigint not null references employees(id),
 event_key varchar(120) not null, message varchar(500) not null,
 available timestamp with time zone not null, seen boolean default false not null,
 delivery varchar(20) not null check(delivery in ('In-app','Queued','Sending','Sent','Failed','Review','Skipped')),
 attempts int default 0 not null, next_attempt timestamp with time zone not null,
 unique(recipient,event_key)
);
create index notice_queue on notices(delivery,next_attempt);
create index notice_recipient on notices(recipient,available);
create table notice_attempts(
 id bigint generated always as identity primary key, notice_id uuid not null references notices(id),
 attempt int not null, outcome varchar(20) not null, created timestamp with time zone default current_timestamp not null,
 unique(notice_id,attempt)
);
