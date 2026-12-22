alter table hiring_agencies add column tenant_id uuid not null default active_company() references companies,
 drop constraint agency_name, add unique(tenant_id,name), add unique(tenant_id,id);
alter table hiring_agencies enable row level security;
alter table hiring_agencies force row level security;
create policy isolated on hiring_agencies using(tenant_id=active_company()) with check(tenant_id=active_company());
alter table applications add foreign key(tenant_id,agency) references hiring_agencies(tenant_id,id);
grant select,insert,update on hiring_agencies to peoplecore_app;
