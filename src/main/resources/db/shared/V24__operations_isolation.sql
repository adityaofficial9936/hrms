do $$
declare t text;
begin
 foreach t in array array['clients','projects','project_members','project_tasks','work_entries','expense_types','claims','reimbursements','assets','asset_events'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table clients drop constraint clients_key, add unique(tenant_id,name);
alter table projects drop constraint projects_key, add unique(tenant_id,client,name),
 add foreign key(tenant_id,client) references clients(tenant_id,id);
alter table project_members drop constraint project_members_key, add unique(tenant_id,project,employee),
 add foreign key(tenant_id,project) references projects(tenant_id,id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table project_tasks drop constraint project_tasks_key, add unique(tenant_id,project,name),
 add foreign key(tenant_id,project) references projects(tenant_id,id);
alter table work_entries drop constraint work_entries_key, add unique(tenant_id,employee,worked,task,billable),
 add foreign key(tenant_id,task) references project_tasks(tenant_id,id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id);
alter table expense_types drop constraint expense_types_key, add unique(tenant_id,name,currency);
alter table claims drop constraint claims_key, add unique(tenant_id,employee,category,incurred,amount,purpose),
 add foreign key(tenant_id,category) references expense_types(tenant_id,id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,project) references projects(tenant_id,id),
 add foreign key(tenant_id,receipt) references private_documents(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id),
 add foreign key(tenant_id,finance) references employees(tenant_id,id);
alter table reimbursements drop constraint reimbursements_key, add unique(tenant_id,reference_code),
 add foreign key(tenant_id,claim_id) references claims(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id);
alter table assets drop constraint assets_key, add unique(tenant_id,tag),
 add foreign key(tenant_id,holder) references employees(tenant_id,id);
alter table asset_events drop constraint asset_events_key, add unique(tenant_id,asset,revision),
 add foreign key(tenant_id,asset) references assets(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id),
 add foreign key(tenant_id,holder) references employees(tenant_id,id);
grant select,insert on clients,projects,project_members,project_tasks,work_entries,expense_types,claims,reimbursements,assets,asset_events to peoplecore_app;
grant update(minutes,description,state,revision,reviewer,feedback) on work_entries to peoplecore_app;
grant update(reviewer,finance,reviewed,approved,state,paid) on claims to peoplecore_app;
grant update(holder,state,condition_note,acknowledged,revision) on assets to peoplecore_app;
insert into role_permissions values ('ADMIN','expenses.finance'),('MANAGER','operations.review'),('HR','operations.review'),('ADMIN','operations.review');
