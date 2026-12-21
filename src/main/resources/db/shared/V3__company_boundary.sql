-- Applied only by the shared profile, with an independent migration owner.
-- Never silently assign a populated pilot database to a customer.
do $$
begin
 if exists(select from employees) or exists(select from departments) or exists(select from audit) then
   raise exception 'Shared mode requires a fresh database. Import existing companies separately.';
 end if;
 if not exists(select from pg_roles where rolname='peoplecore_app' and not rolsuper and not rolbypassrls and not rolcreaterole and not rolcreatedb)
    or current_user='peoplecore_app' then
   raise exception 'Separate restricted peoplecore_app login required';
 end if;
end $$;

create table companies(
 id uuid primary key default gen_random_uuid(),
 slug varchar(64) unique not null check(slug ~ '^[a-z0-9][a-z0-9-]{1,63}$'),
 name varchar(100) not null, active boolean not null default true
);
create table accounts(
 id uuid primary key default gen_random_uuid(),
 email varchar(150) not null unique check(email=lower(email)),
 password_hash varchar(100), verified boolean not null default false,
 failures int not null default 0, locked_until timestamptz
);
create table login_sessions(
 id uuid primary key, account_id uuid not null references accounts,
 tenant_id uuid not null references companies,
 expires timestamptz not null, revoked boolean not null default false,
 created timestamptz not null default now(), device varchar(120) not null
);
create index sessions_by_account on login_sessions(account_id,expires);
create table refresh_keys(
 digest varchar(64) primary key, session_id uuid not null references login_sessions,
 spent boolean not null default false
);
create table challenges(
 id uuid primary key, account_id uuid not null references accounts,
 purpose varchar(16) not null check(purpose in ('login','activate','reset')),
 digest varchar(64) not null, attempts integer not null default 0,
 expires timestamptz not null, unique(account_id,purpose)
);
create table security_events(
 id bigint generated always as identity primary key,
 account_id uuid references accounts, tenant_id uuid references companies,
 action varchar(80) not null, created timestamptz not null default now()
);

create function active_company() returns uuid language sql stable
as $$ select nullif(current_setting('peoplecore.tenant',true),'')::uuid $$;

alter table employees drop constraint employees_department_fkey, drop constraint employees_email_key;
alter table jobs drop constraint jobs_department_fkey;
alter table departments drop constraint departments_pkey;

do $$
declare t text;
begin
 foreach t in array array['departments','employees','jobs','applications','attendance','leaves','reviews','payroll','audit'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
  execute format('create index on %I(tenant_id)',t);
 end loop;
end $$;
alter table departments add primary key(tenant_id,name);
alter table employees add unique(tenant_id,id), add unique(tenant_id,email),
 add foreign key(tenant_id,department) references departments(tenant_id,name);
alter table jobs add unique(tenant_id,id),add foreign key(tenant_id,department) references departments(tenant_id,name);
alter table applications add foreign key(tenant_id,job) references jobs(tenant_id,id),
 add foreign key(tenant_id,employee_id) references employees(tenant_id,id);
alter table attendance add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table leaves add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table payroll add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table reviews add foreign key(tenant_id,employee) references employees(tenant_id,id);

-- Control-plane directory. Access is always resolved against the authenticated account.
create table memberships(
 account_id uuid not null references accounts, tenant_id uuid not null references companies,
 employee bigint not null, active boolean not null default true,
 primary key(account_id,tenant_id),unique(tenant_id,employee),
 foreign key(tenant_id,employee) references employees(tenant_id,id)
);
create table role_permissions(role_name varchar(20), permission varchar(40), primary key(role_name,permission));
insert into role_permissions
 select r,p from unnest(array['ADMIN','HR']) r cross join unnest(array['people.write','directory.read','payroll.generate','hiring.write','leave.decide','reviews.write']) p;
insert into role_permissions values ('ADMIN','organization.write'),('ADMIN','people.disable'),('ADMIN','audit.read'),
 ('MANAGER','leave.decide'),('MANAGER','reviews.write'),('RECRUITER','hiring.write');

revoke create on schema public from public;
grant usage on schema public to peoplecore_app;
grant select on role_permissions, companies to peoplecore_app;
grant select,insert,update on accounts,login_sessions,refresh_keys,memberships to peoplecore_app;
grant select,insert,update,delete on challenges to peoplecore_app;
grant select,insert on audit,security_events,departments,payroll to peoplecore_app;
grant select,insert,update on employees,applications,jobs,attendance,leaves,reviews to peoplecore_app;

-- Operator-only provisioning. The runtime has no permission to call this function.
create function provision_company(company_slug text, company_name text, admin_email text, admin_name text)
returns uuid language plpgsql as $$
declare t uuid; a uuid; e bigint;
begin
 insert into companies(slug,name) values(company_slug,company_name) returning id into t;
 perform set_config('peoplecore.tenant',t::text,true);
 insert into departments(name) values('People');
 insert into accounts(email) values(lower(admin_email)) on conflict(email) do nothing;
 select id into a from accounts where email=lower(admin_email);
 insert into employees(name,email,department,title,joined,access_role,password_hash)
 values(admin_name,lower(admin_email),'People','Administrator',current_date,'ADMIN','!') returning id into e;
 insert into memberships(account_id,tenant_id,employee) values(a,t,e);
 insert into security_events(account_id,tenant_id,action) values(a,t,'COMPANY_PROVISIONED');
 return t;
end $$;
revoke execute on function provision_company(text,text,text,text) from public;
