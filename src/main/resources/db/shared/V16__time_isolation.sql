do $$
declare t text;
begin
 foreach t in array array['calendar_dates','roster','clock_sessions','time_changes','time_cutoffs'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table calendar_dates drop constraint calendar_unique, add unique(tenant_id,event_day,office,title);
alter table roster add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table clock_sessions add foreign key(tenant_id,employee) references employees(tenant_id,id);
alter table time_changes add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id),
 add foreign key(tenant_id,session_id) references clock_sessions(tenant_id,id);
alter table time_cutoffs add foreign key(tenant_id,author) references employees(tenant_id,id);
grant select,insert on calendar_dates,roster,time_cutoffs to peoplecore_app;
grant select,insert,update on clock_sessions,time_changes to peoplecore_app;
insert into role_permissions values ('ADMIN','time.decide'),('HR','time.decide'),('MANAGER','time.decide');
