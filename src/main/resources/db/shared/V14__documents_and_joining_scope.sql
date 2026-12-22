do $$
declare t text;
begin
 foreach t in array array['private_documents','document_events','joining_templates','joining_plans','joining_tasks'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table private_documents add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,applicant) references applications(tenant_id,id),
 add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id);
alter table document_events add foreign key(tenant_id,document_id) references private_documents(tenant_id,id),
 add foreign key(tenant_id,actor) references employees(tenant_id,id);
alter table joining_templates add foreign key(tenant_id,department) references departments(tenant_id,name),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table joining_plans add foreign key(tenant_id,applicant) references applications(tenant_id,id),
 add foreign key(tenant_id,template_id) references joining_templates(tenant_id,id),
 add foreign key(tenant_id,buddy) references employees(tenant_id,id),
 add foreign key(tenant_id,witness) references employees(tenant_id,id),
 add foreign key(tenant_id,created_by) references employees(tenant_id,id);
alter table joining_tasks add foreign key(tenant_id,plan_id) references joining_plans(tenant_id,id),
 add foreign key(tenant_id,assignee) references employees(tenant_id,id);
grant select,insert on document_events,joining_templates to peoplecore_app;
grant select,insert,update on private_documents,joining_plans,joining_tasks to peoplecore_app;
