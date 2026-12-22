do $$
declare t text;
begin
 foreach t in array array['integration_probes','integration_receipts','status_keys'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table integration_probes add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,reviewed_by) references employees(tenant_id,id);
alter table integration_receipts drop constraint one_receipt, add unique(tenant_id,probe_id),
 add foreign key(tenant_id,probe_id) references integration_probes(tenant_id,id);
grant select,insert on integration_probes,integration_receipts to peoplecore_app;
grant update(state,attempts,next_at,reviewed_by,reviewed_at) on integration_probes to peoplecore_app;
insert into role_permissions values ('ADMIN','integrations.manage');
alter table status_keys add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,revoked_by) references employees(tenant_id,id);
grant select,insert on status_keys to peoplecore_app;
grant update(revoked,revoked_by) on status_keys to peoplecore_app;
