alter table jobs add foreign key(tenant_id,recruiter) references employees(tenant_id,id),
 add foreign key(tenant_id,requested_by) references employees(tenant_id,id),
 add foreign key(tenant_id,approved_by) references employees(tenant_id,id);
alter table applications add unique(tenant_id,id);
do $$
declare t text;
begin
 foreach t in array array['hiring_events','interview_rounds','assessment_bank','test_attempts','hiring_offers'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
  execute format('create index on %I(tenant_id)',t);
  if t<>'assessment_bank' then
   execute format('alter table %I add foreign key(tenant_id,applicant) references applications(tenant_id,id)',t);
  end if;
 end loop;
end $$;
alter table hiring_events add foreign key(tenant_id,actor) references employees(tenant_id,id);
alter table interview_rounds add foreign key(tenant_id,reviewer) references employees(tenant_id,id);
alter table assessment_bank add unique(tenant_id,id),add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table test_attempts add foreign key(tenant_id,assessment) references assessment_bank(tenant_id,id),
 add foreign key(tenant_id,evaluator) references employees(tenant_id,id);
alter table hiring_offers add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id);
grant select,insert on hiring_events,assessment_bank to peoplecore_app;
grant select,insert,update on interview_rounds,test_attempts,hiring_offers to peoplecore_app;
