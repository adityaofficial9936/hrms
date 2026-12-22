create table clients (
 id uuid primary key, name varchar(100) not null,
 constraint clients_key unique(name)
);
create table projects (
 id uuid primary key, client uuid not null references clients, name varchar(100) not null, hourly numeric(14,2) not null check(hourly>=0), currency varchar(3) not null,
 constraint projects_key unique(client,name)
);
create table project_members (
 id uuid primary key, project uuid not null references projects, employee bigint not null references employees,
 constraint project_members_key unique(project,employee)
);
create table project_tasks (
 id uuid primary key, project uuid not null references projects, name varchar(100) not null,
 constraint project_tasks_key unique(project,name)
);
create table work_entries (
 id uuid primary key, task uuid not null references project_tasks, employee bigint not null references employees, worked date not null,
 minutes int not null check(minutes between 1 and 1440), billable boolean not null, description varchar(300) not null,
 state varchar(12) not null check(state in ('Draft','Submitted','Returned','Approved')),
 revision int not null default 1, reviewer bigint references employees, feedback varchar(300), check(reviewer<>employee),
 constraint work_entries_key unique(employee,worked,task,billable)
);
create table expense_types (
 id uuid primary key, name varchar(80) not null, ceiling_amount numeric(14,2) not null check(ceiling_amount>0), per_km numeric(10,2) check(per_km>0), currency varchar(3) not null,
 constraint expense_types_key unique(name,currency)
);
create table claims (
 id uuid primary key, category uuid not null references expense_types, employee bigint not null references employees, incurred date not null,
 purpose varchar(180) not null, center varchar(60) not null, project uuid references projects, receipt uuid references private_documents,
 amount numeric(14,2) not null check(amount>0), distance numeric(10,2), state varchar(12) not null default 'Submitted' check(state in ('Submitted','Reviewed','Approved','Rejected','Partial','Paid')),
 reviewer bigint references employees, finance bigint references employees, reviewed numeric(14,2), approved numeric(14,2),
 paid numeric(14,2) not null default 0, check(reviewer<>employee and finance<>employee and reviewer<>finance),
 check(reviewed between 0 and amount and approved between 0 and reviewed and paid between 0 and coalesce(approved,0)),
 constraint claims_key unique(employee,category,incurred,amount,purpose)
);
create table reimbursements (
 id uuid primary key, claim_id uuid not null references claims, actor bigint not null references employees, amount numeric(14,2) not null check(amount>0),
 reference_code varchar(80) not null, recorded timestamp with time zone default current_timestamp not null,
 constraint reimbursements_key unique(reference_code)
);
create table assets (
 id uuid primary key, tag varchar(50) not null, category varchar(60) not null, name varchar(100) not null, warranty date, holder bigint references employees,
 state varchar(14) not null default 'Available' check(state in ('Available','Issued','Maintenance','Lost','Damaged')),
 condition_note varchar(250) not null, acknowledged boolean default false not null, revision int default 1 not null,
 check((state='Issued' and holder is not null) or (state in ('Available','Maintenance') and holder is null) or state in ('Lost','Damaged')),
 constraint assets_key unique(tag)
);
create table asset_events (
 id uuid primary key, asset uuid not null references assets, revision int not null, actor bigint not null references employees,
 holder bigint references employees, action_name varchar(20) not null, condition_note varchar(250) not null, recorded timestamp with time zone not null default current_timestamp,
 constraint asset_events_key unique(asset,revision)
);
create index custody_lookup on assets(holder);
create index claim_payments on reimbursements(claim_id);
create index member_lookup on project_members(employee);
