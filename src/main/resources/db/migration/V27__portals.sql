create table support_cases(
 id uuid primary key, reporter bigint not null references employees, officer bigint not null references employees,
 category varchar(24) not null, priority varchar(12) not null, subject varchar(120) not null,
 attachment uuid references private_documents, created timestamp with time zone default current_timestamp not null,
 due timestamp with time zone not null, resolved timestamp with time zone, escalated boolean default false not null,
 rating int check(rating between 1 and 5), revision int default 1 not null,
 check(reporter<>officer), check(rating is null or resolved is not null),
 check(category<>'Grievance' or attachment is null)
);
create index cases_reporter on support_cases(reporter,created);
create index cases_officer on support_cases(officer,created);
create table case_messages(
 id uuid primary key, ticket uuid not null references support_cases, author bigint not null references employees,
 kind varchar(12) not null check(kind in ('Open','Reply','Internal','Resolve','Escalate')),
 message varchar(2000) not null, created timestamp with time zone default current_timestamp not null
);
create index ticket_thread on case_messages(ticket,created);
create table community_posts(
 id uuid primary key, author bigint not null references employees, recipient bigint references employees,
 kind varchar(16) not null check(kind in ('Announcement','Event','Recognition','Guide')),
 title varchar(120) not null, body varchar(2000) not null, event_day date,
 created timestamp with time zone default current_timestamp not null
);
create table pulse_polls(
 id uuid primary key, author bigint not null references employees, question varchar(240) not null,
 kind varchar(10) not null check(kind in ('Poll','Survey')), closed boolean default false not null,
 created timestamp with time zone default current_timestamp not null,
 positive_count int default 0 not null, neutral_count int default 0 not null, negative_count int default 0 not null
);
create table participation(
 id uuid primary key, poll uuid not null references pulse_polls, employee bigint not null references employees,
 constraint once_per_poll unique(poll,employee)
);
