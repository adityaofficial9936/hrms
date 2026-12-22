do $$
declare t text;
begin
 foreach t in array array['pay_rules','pay_terms','pay_changes','pay_checks','pay_previews'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table pay_rules drop constraint rule_version_key, add unique(tenant_id,jurisdiction,applicability,code,version_label),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table pay_terms add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table pay_changes add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,reverses) references pay_changes(tenant_id,id);
alter table pay_checks add foreign key(tenant_id,reviewer) references employees(tenant_id,id),
 add foreign key(tenant_id,rule_id) references pay_rules(tenant_id,id),
 add foreign key(tenant_id,terms_id) references pay_terms(tenant_id,id);
alter table pay_previews drop constraint preview_month, add unique(tenant_id,period_start),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
grant select,insert on pay_rules,pay_terms,pay_changes,pay_checks,pay_previews to peoplecore_app;
