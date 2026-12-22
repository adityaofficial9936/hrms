do $$
declare t text;
begin
 foreach t in array array['report_snapshots','report_subscriptions'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table report_snapshots drop constraint one_delivery,add unique(tenant_id,owner_id,delivery_day),
 add foreign key(tenant_id,owner_id) references employees(tenant_id,id);
alter table report_subscriptions drop constraint subscriber,add unique(tenant_id,owner_id),
 add foreign key(tenant_id,owner_id) references employees(tenant_id,id);
grant select,insert on report_snapshots,report_subscriptions to peoplecore_app;
grant delete on report_snapshots to peoplecore_app;
grant update(enabled,due) on report_subscriptions to peoplecore_app;
insert into role_permissions values ('HR','analytics.view'),('ADMIN','analytics.view'),('ADMIN','analytics.export');
