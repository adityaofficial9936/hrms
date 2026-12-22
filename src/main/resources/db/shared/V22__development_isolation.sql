do $$
declare t text;
begin
 foreach t in array array['review_cycles','appraisals','review_goals','evaluations','courses','enrollments'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table review_cycles drop constraint cycle_key,add unique(tenant_id,title,starts),
 add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,closed_by) references employees(tenant_id,id);
alter table appraisals add foreign key(tenant_id,cycle_id) references review_cycles(tenant_id,id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id),
 add foreign key(tenant_id,lead_id) references employees(tenant_id,id),
 add foreign key(tenant_id,peer_id) references employees(tenant_id,id),
 add foreign key(tenant_id,published_by) references employees(tenant_id,id);
alter table review_goals add foreign key(tenant_id,appraisal) references appraisals(tenant_id,id),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table evaluations add foreign key(tenant_id,appraisal) references appraisals(tenant_id,id),
 add foreign key(tenant_id,reviewer) references employees(tenant_id,id);
alter table courses drop constraint course_key,add unique(tenant_id,title,revision),
 add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,material) references private_documents(tenant_id,id);
alter table enrollments add foreign key(tenant_id,course_id) references courses(tenant_id,id),
 add foreign key(tenant_id,learner) references employees(tenant_id,id),
 add foreign key(tenant_id,assigned_by) references employees(tenant_id,id);
grant select,insert on review_cycles,appraisals,review_goals,evaluations,courses,enrollments to peoplecore_app;
grant update(closed_at,closed_by) on review_cycles to peoplecore_app;
grant update(result,summary,recommendation,plan_due,published_by,published_at) on appraisals to peoplecore_app;
grant update(achieved) on review_goals to peoplecore_app;
grant update(started,attempts,completed,certificate,recipient,stars,feedback) on enrollments to peoplecore_app;
