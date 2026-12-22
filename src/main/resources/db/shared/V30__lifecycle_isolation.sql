do $$
declare t text;
begin
 foreach t in array array['departures','benefit_plans','benefit_choices','staffing_targets','successors'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table departures drop constraint open_departure, add unique(tenant_id,pending_employee),
 add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,pending_employee) references employees(tenant_id,id),
 add foreign key(tenant_id,approver) references employees(tenant_id,id),
 add foreign key(tenant_id,department_ok) references employees(tenant_id,id),
 add foreign key(tenant_id,finance_ok) references employees(tenant_id,id);
alter table benefit_plans drop constraint plan_version, add unique(tenant_id,title,starts);
alter table benefit_choices drop constraint one_choice,add unique(tenant_id,employee,plan_id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,plan_id) references benefit_plans(tenant_id,id);
alter table staffing_targets drop constraint position_target,add unique(tenant_id,department,title,horizon),
 add foreign key(tenant_id,department) references departments(tenant_id,name);
alter table successors drop constraint one_nomination,add unique(tenant_id,author,position_id,candidate),
 add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,position_id) references staffing_targets(tenant_id,id),
 add foreign key(tenant_id,candidate) references employees(tenant_id,id);
grant select,insert on departures,benefit_plans,benefit_choices,staffing_targets,successors to peoplecore_app;
grant update(state,pending_employee,cutoff,approver,handover,interview,department_ok,finance_ok,rehire,settlement,encashment,last_day) on departures to peoplecore_app;
insert into role_permissions values ('ADMIN','exit.manage'),('ADMIN','succession.manage'),('ADMIN','planning.manage'),('HR','planning.manage');
