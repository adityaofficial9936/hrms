-- Shared runtime only. Table UPDATE overrides narrower column grants.
-- Preserve SELECT, INSERT, DELETE and existing column grants on other tables.
revoke update on
  accounts, challenges, login_sessions, memberships, refresh_keys,
  employees, organization_settings, org_items, profile_changes,
  applications, jobs, hiring_agencies, hiring_offers, interview_rounds, test_attempts,
  private_documents, joining_plans, joining_tasks,
  attendance, clock_sessions, time_changes, leaves, reviews,
  flow_requests, flow_tasks, notices
from peoplecore_app;

-- Account activation and recovery use accounts, never the employee hash.
grant update(verified,password_hash,failures,locked_until,pending_authenticator,
             setup_expires,authenticator,last_step) on accounts to peoplecore_app;
grant update(id,digest,attempts,expires) on challenges to peoplecore_app;
grant update(revoked) on login_sessions to peoplecore_app;
grant update(active) on memberships to peoplecore_app;
grant update(spent) on refresh_keys to peoplecore_app;

grant update(name,department,title,joined,active,revision,employee_code,manager_id,
             employment_type,probation_end,office,grade,legal_entity,business_unit,
             cost_center,alert_email) on employees to peoplecore_app;
grant update(display_name,zone,currency,fiscal_start,working_days,prefix)
  on organization_settings to peoplecore_app;
grant update(details) on org_items to peoplecore_app;
grant update(status,reviewer) on profile_changes to peoplecore_app;

grant update(stage,hired_at,portal_hash,employee_id,pool_consent,interview,verification)
  on applications to peoplecore_app;
grant update(recruiter,hiring_cost,currency,status,approved_by) on jobs to peoplecore_app;
grant update(active) on hiring_agencies to peoplecore_app;
grant update(outcome,reviewer) on hiring_offers to peoplecore_app;
grant update(scheduled,feedback,rating,reviewer) on interview_rounds to peoplecore_app;
grant update(started,deadline,question_order,answers,submitted,automatic,score,passed,manual,review)
  on test_attempts to peoplecore_app;
grant update(employee,state,reviewer,reminded) on private_documents to peoplecore_app;
grant update(acknowledged,witness,reminded) on joining_plans to peoplecore_app;
grant update(completed) on joining_tasks to peoplecore_app;

grant update(arrival,departure,minutes_worked,late_min,early_min,extra_min,day_credit)
  on attendance to peoplecore_app;
grant update(paused,break_ms,finished,open_for) on clock_sessions to peoplecore_app;
grant update(state,reviewer) on time_changes to peoplecore_app;
grant update(delegate_id,delegated_until,duration_minutes,review_stage,first_reviewer,status)
  on leaves to peoplecore_app;
grant update(feedback,rating) on reviews to peoplecore_app;
grant update(stage,state) on flow_requests to peoplecore_app;
grant update(reminded,escalated,state,due,substitute,expires) on flow_tasks to peoplecore_app;
grant update(delivery,attempts,next_attempt,seen) on notices to peoplecore_app;

-- Abort the migration if another grant (including one inherited by the runtime
-- role) still allows reassignment of a tenant or shared employee credentials.
do $$
begin
  if exists (
    select 1 from pg_attribute a join pg_class c on c.oid=a.attrelid
    where c.relnamespace='public'::regnamespace and c.relkind in ('r','p')
      and a.attnum>0 and not a.attisdropped
      and (a.attname='tenant_id' or
           (c.relname='employees' and a.attname in ('access_role','password_hash')))
      and has_column_privilege('peoplecore_app',c.oid,a.attnum,'UPDATE')
  ) then
    raise exception 'Restricted columns remain writable by peoplecore_app';
  end if;
end $$;
