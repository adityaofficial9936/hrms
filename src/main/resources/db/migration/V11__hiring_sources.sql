create table hiring_agencies(
 id uuid primary key, name varchar(100) not null, contact varchar(150) not null,
 active boolean default true not null, constraint agency_name unique(name)
);
alter table applications add column agency uuid references hiring_agencies(id);
alter table applications add column pool_consent boolean default false not null;
alter table jobs add column min_rounds int default 0 not null check(min_rounds between 0 and 10);
alter table jobs add column require_pass boolean default false not null;
