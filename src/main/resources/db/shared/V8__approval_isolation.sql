do $$
declare t text;
begin
 foreach t in array array['flow_rules','flow_requests','flow_tasks','flow_events','notices','notice_attempts'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table flow_rules drop constraint rule_version, add unique(tenant_id,label,version),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table flow_requests add foreign key(tenant_id,rule_id) references flow_rules(tenant_id,id),
 add foreign key(tenant_id,owner_id) references employees(tenant_id,id);
alter table flow_tasks add foreign key(tenant_id,request_id) references flow_requests(tenant_id,id),
 add foreign key(tenant_id,assignee) references employees(tenant_id,id),
 add foreign key(tenant_id,substitute) references employees(tenant_id,id);
alter table flow_events add foreign key(tenant_id,request_id) references flow_requests(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id);
alter table notices add foreign key(tenant_id,recipient) references employees(tenant_id,id);
alter table notice_attempts add foreign key(tenant_id,notice_id) references notices(tenant_id,id);
grant select,insert on flow_rules,flow_events,notice_attempts to peoplecore_app;
grant select,insert,update on flow_requests,flow_tasks,notices to peoplecore_app;
