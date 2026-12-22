create table subscriptions(
 id uuid primary key, singleton int not null default 1 check(singleton=1), tier varchar(16) not null check(tier in ('Core','Plus')),
 trial boolean not null, valid_until date not null, grace_until date not null check(grace_until>=valid_until),
 daily_reports boolean not null default true, revision int not null default 1,
 constraint single_subscription unique(singleton)
);
create table billing_invoices(
 id uuid primary key, author bigint not null references employees, tier varchar(16) not null check(tier in ('Core','Plus')),
 seats int not null check(seats>0), unit_price numeric(12,2) not null check(unit_price>0),
 amount numeric(16,2) not null check(amount=seats*unit_price), currency varchar(3) not null,
 issued date not null, state varchar(10) not null default 'Open' check(state in ('Open','Paid','Void')),
 open_slot int default 1 check(open_slot=1), starts date, ends date,
 constraint one_open_bill unique(open_slot),check((state='Open')=(open_slot is not null))
);
create table billing_events(
 id uuid primary key, invoice uuid not null references billing_invoices, actor bigint not null references employees,
 amount numeric(16,2) not null check(amount>0), currency varchar(3) not null,
 recorded timestamp with time zone default current_timestamp not null,
 constraint single_payment unique(invoice)
);
create table support_requests(
 id uuid primary key, author bigint not null references employees, subject varchar(120) not null,
 purpose varchar(350) not null, recipient bigint not null references employees, created timestamp with time zone default current_timestamp not null,
 expires timestamp with time zone not null, revoked boolean not null default false, resolution varchar(350),
 check(author<>recipient)
);
create table support_reads(
 id uuid primary key, request_id uuid not null references support_requests,actor bigint not null references employees,
 recorded timestamp with time zone default current_timestamp not null
);
create index support_recipient on support_requests(recipient,expires);
