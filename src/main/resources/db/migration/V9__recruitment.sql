alter table jobs add column description varchar(2000) default '' not null;
alter table jobs add column internal_only boolean default false not null;
alter table jobs add column recruiter bigint references employees(id);
alter table jobs add column requested_by bigint references employees(id);
alter table jobs add column budget numeric(14,2);
alter table jobs add column currency varchar(3);
alter table jobs add column approved_by bigint references employees(id);
alter table jobs add column hiring_cost numeric(14,2);
alter table applications add column applied_at timestamp with time zone;
alter table applications add column hired_at timestamp with time zone;
alter table applications add column summary varchar(3000);
alter table applications add column source_name varchar(150);
alter table applications add column portal_hash varchar(64);
alter table applications add column valid_until timestamp with time zone;
alter table applications add column verification varchar(30) default 'Not started' not null;
create index candidate_portal on applications(job,portal_hash);
create table hiring_events(
 id bigint generated always as identity primary key,
 applicant bigint not null references applications(id),
 actor bigint references employees(id),kind varchar(60) not null,
 detail varchar(1000) not null,created timestamp with time zone default current_timestamp not null
);
create index candidate_timeline on hiring_events(applicant,id);
create table interview_rounds(
 id uuid primary key,applicant bigint not null references applications(id),
 label varchar(80) not null, panel varchar(300) not null,
 scheduled timestamp not null, rating int check(rating between 1 and 5),
 feedback varchar(1000),reviewer bigint references employees(id)
);
create index candidate_rounds on interview_rounds(applicant,scheduled);
create table assessment_bank(
 id uuid primary key,title varchar(100) not null,minutes int not null check(minutes between 1 and 240),
 pass_percent int not null check(pass_percent between 1 and 100),penalty int not null check(penalty between 0 and 100),
 questions text not null,author bigint not null references employees(id),
 created timestamp with time zone default current_timestamp not null
);
create table test_attempts(
 id uuid primary key,applicant bigint not null references applications(id),
 assessment uuid not null references assessment_bank(id),evaluator bigint not null references employees(id),
 invited timestamp with time zone default current_timestamp not null,
 expires timestamp with time zone not null, started timestamp with time zone,deadline timestamp with time zone,
 submitted timestamp with time zone, question_order text,answers text,
 automatic int,manual int,score int,passed boolean,review varchar(1000),
 unique(applicant,assessment)
);
create table hiring_offers(
 applicant bigint primary key references applications(id),author bigint not null references employees(id),
 reviewer bigint references employees(id),terms varchar(3000) not null,
 outcome varchar(20) default 'Pending' not null check(outcome in ('Pending','Approved','Rejected','Accepted','Declined')),
 check(author<>reviewer)
);
