do $$
declare t text;
begin
 foreach t in array array['support_cases','case_messages','community_posts','pulse_polls','participation'] loop
  execute format('alter table %I add column tenant_id uuid not null default active_company() references companies, add unique(tenant_id,id)',t);
  execute format('alter table %I enable row level security',t);
  execute format('alter table %I force row level security',t);
  execute format('create policy isolated on %I using(tenant_id=active_company()) with check(tenant_id=active_company())',t);
 end loop;
end $$;
alter table support_cases add foreign key(tenant_id,reporter) references employees(tenant_id,id),
 add foreign key(tenant_id,officer) references employees(tenant_id,id),
 add foreign key(tenant_id,attachment) references private_documents(tenant_id,id);
alter table case_messages add foreign key(tenant_id,ticket) references support_cases(tenant_id,id),
 add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table community_posts add foreign key(tenant_id,author) references employees(tenant_id,id),
 add foreign key(tenant_id,recipient) references employees(tenant_id,id);
alter table pulse_polls add foreign key(tenant_id,author) references employees(tenant_id,id);
alter table participation drop constraint once_per_poll, add unique(tenant_id,poll,employee),
 add foreign key(tenant_id,poll) references pulse_polls(tenant_id,id),
 add foreign key(tenant_id,employee) references employees(tenant_id,id);
grant select,insert on support_cases,case_messages,community_posts,pulse_polls,participation to peoplecore_app;
grant update(escalated,resolved,rating,revision) on support_cases to peoplecore_app;
grant update(closed,positive_count,neutral_count,negative_count) on pulse_polls to peoplecore_app;
insert into role_permissions values ('HR','support.handle'),('HR','community.publish'),('ADMIN','community.publish'),('MANAGER','team.read');
