alter table employees drop constraint code_unique,
 add unique(tenant_id,employee_code),
 add foreign key(tenant_id,manager_id) references employees(tenant_id,id);
alter table departments add foreign key(tenant_id,parent_name) references departments(tenant_id,name);
do $$
declare t text;
begin
 foreach t in array array['organization_settings','org_items','employment_history','profile_changes','personnel_records'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
  execute format('create index on %I(tenant_id)',t);
 end loop;
 foreach t in array array['employment_history','profile_changes','personnel_records'] loop
  execute format('alter table %I add foreign key(tenant_id,employee) references employees(tenant_id,id)',t);
  execute format('alter table %I add foreign key(tenant_id,%I) references employees(tenant_id,id)',t,case when t='profile_changes' then 'reviewer' else 'actor' end);
 end loop;
end $$;
alter table organization_settings drop constraint settings_unique, add unique(tenant_id,singleton);
alter table org_items drop constraint item_unique, add unique(tenant_id,kind,name);
grant select,insert,update on organization_settings,org_items,profile_changes to peoplecore_app;
grant select,insert on employment_history,personnel_records to peoplecore_app;
grant update(parent_name) on departments to peoplecore_app;
