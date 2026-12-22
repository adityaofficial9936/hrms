do $$
declare t text;
begin
 foreach t in array array['subscriptions','billing_invoices','billing_events','support_requests','support_reads'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table subscriptions drop constraint single_subscription, add unique(tenant_id,singleton);
alter table billing_invoices drop constraint one_open_bill, add unique(tenant_id,open_slot),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table billing_events drop constraint single_payment, add unique(tenant_id,invoice),
 add foreign key(tenant_id,invoice) references billing_invoices(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id);
alter table support_requests add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,recipient) references employees(tenant_id,id);
alter table support_reads add foreign key(tenant_id,request_id) references support_requests(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id);
grant select,insert on subscriptions,billing_invoices,billing_events,support_requests,support_reads to peoplecore_app;
grant update(tier,trial,valid_until,grace_until,daily_reports,revision) on subscriptions to peoplecore_app;
grant update(state,open_slot,starts,ends) on billing_invoices to peoplecore_app;
grant update(revoked,resolution) on support_requests to peoplecore_app;
insert into role_permissions values('ADMIN','subscription.manage');

-- Operator-only control records. No application grants or employee data.
create table provisioning_requests(
 request_id uuid primary key, company uuid not null unique references companies, owner_email varchar(150) not null,
 slug varchar(64) not null, company_name varchar(100) not null, owner_name varchar(100) not null
);
create function provision_once(request_key uuid,company_slug text,display_name text,owner_email_input text,owner_name_input text)
returns uuid language plpgsql as $$
declare saved provisioning_requests%rowtype; tenant uuid;
begin
 perform pg_advisory_xact_lock(hashtextextended(request_key::text,0));
 select * into saved from provisioning_requests where request_id=request_key;
 if found then
  if (saved.slug,saved.company_name,saved.owner_email,saved.owner_name) is distinct from
     (company_slug,display_name,lower(owner_email_input),owner_name_input) then raise exception 'Provisioning request mismatch'; end if;
  return saved.company;
 end if;
 tenant:=provision_company(company_slug,display_name,owner_email_input,owner_name_input);
 insert into provisioning_requests values(request_key,tenant,lower(owner_email_input),company_slug,display_name,owner_name_input);
 return tenant;
end $$;
revoke execute on function provision_once(uuid,text,text,text,text) from public;
create function set_company_access(target uuid, enabled boolean) returns void language plpgsql as $$
begin
 update companies set active=enabled where id=target and active<>enabled;
 if found then
  if not enabled then update login_sessions set revoked=true where tenant_id=target; end if;
  insert into security_events(tenant_id,action) values(target,case when enabled then 'COMPANY_REACTIVATED' else 'COMPANY_SUSPENDED' end);
 end if;
end $$;
revoke execute on function set_company_access(uuid,boolean) from public;
