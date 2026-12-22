create table private_documents(
 id uuid primary key, family uuid not null, revision int not null, unique(family,revision),
 employee bigint references employees(id), applicant bigint references applications(id),
 category varchar(40) not null, title varchar(120) not null, author bigint references employees(id),
 extension varchar(8) not null, digest varchar(64) not null, object_key varchar(160), payload bytea,
 check((payload is null)<>(object_key is null)),
 state varchar(20) not null check(state in ('Quarantined','Blocked','Review','Approved','Rejected','Archived')),
 reviewer bigint references employees(id), expires date, retain_until date,
 created timestamp with time zone default current_timestamp not null, reminded boolean default false not null
);
create index document_owner on private_documents(employee,created);
create index candidate_documents on private_documents(applicant,state);
create table document_events(
 id bigint generated always as identity primary key, document_id uuid not null references private_documents(id),
 actor bigint references employees(id), action_name varchar(50) not null, created timestamp with time zone default current_timestamp not null
);
create index document_log on document_events(document_id,id);
create table joining_templates(
 id uuid primary key,department varchar(80) not null, title varchar(100) not null,
 agreement varchar(3000) not null, policy varchar(3000) not null,
 hr_task varchar(200) not null,it_task varchar(200) not null,
 evidence varchar(120),author bigint not null references employees(id)
);
create table joining_plans(
 id uuid primary key,applicant bigint not null unique references applications(id),
 template_id uuid not null references joining_templates(id),
 buddy bigint not null references employees(id), induction timestamp not null,
 probation date not null, equipment varchar(200) not null,
 acknowledged timestamp with time zone, witness bigint references employees(id),
 created_by bigint not null references employees(id), created timestamp with time zone default current_timestamp not null,
 reminded boolean default false not null
);
create table joining_tasks(
 id uuid primary key,plan_id uuid not null references joining_plans(id),
 team varchar(10) not null,assignee bigint not null references employees(id), unique(plan_id,team),
 completed timestamp with time zone
);
create index task_user on joining_tasks(assignee,completed);
