do $$
declare t text;
begin
 foreach t in array array['leave_policies','leave_ledger'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table leave_policies drop constraint leave_effective, add unique(tenant_id,kind,effective),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table leaves add unique(tenant_id,id),
 add foreign key(tenant_id,policy_id) references leave_policies(tenant_id,id),
 add foreign key(tenant_id,delegate_id) references employees(tenant_id,id),
 add foreign key(tenant_id,first_reviewer) references employees(tenant_id,id);
alter table leave_ledger add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id),
 add foreign key(tenant_id,request_id) references leaves(tenant_id,id);
grant select,insert on leave_policies,leave_ledger to peoplecore_app;
