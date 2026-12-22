create table review_cycles(
 id uuid primary key, title varchar(100) not null, cadence varchar(12) not null,
 starts date not null, ends date not null, check(ends>=starts),
 scale_max int not null check(scale_max between 2 and 10), self_weight int not null, peer_weight int not null,
 check(self_weight>=0 and peer_weight>=0 and self_weight+peer_weight<100),
 author bigint not null references employees, closed_by bigint references employees,
 closed_at timestamp with time zone, constraint cycle_key unique(title,starts)
);
create table appraisals(
 id uuid primary key, cycle_id uuid not null references review_cycles, employee bigint not null references employees,
 lead_id bigint not null references employees, peer_id bigint references employees,
 unique(cycle_id,employee),check(employee<>lead_id and employee<>peer_id and lead_id<>peer_id),
 result numeric(5,2), summary varchar(1000), recommendation varchar(24), plan_due date,
 published_by bigint references employees, published_at timestamp with time zone
);
create table review_goals(
 id uuid primary key, appraisal uuid not null references appraisals, author bigint not null references employees,
 kind varchar(12) not null, objective varchar(300) not null, target_value int not null check(target_value>0),
 achieved int default 0 not null check(achieved>=0), unique(appraisal,objective)
);
create table evaluations(
 id uuid primary key, appraisal uuid not null references appraisals, reviewer bigint not null references employees,
 role_name varchar(12) not null, rating int not null check(rating between 1 and 10), remarks varchar(1000) not null,
 submitted timestamp with time zone default current_timestamp not null, unique(appraisal,reviewer),unique(appraisal,role_name)
);
create table courses(
 id uuid primary key, author bigint not null references employees, title varchar(100) not null,
 revision int not null, category varchar(60) not null, skill varchar(80) not null,
 lesson varchar(4000) not null, video varchar(500), material uuid references private_documents,
 question varchar(400) not null, solution varchar(120) not null,
 constraint course_key unique(title,revision)
);
create table enrollments(
 id uuid primary key, course_id uuid not null references courses, learner bigint not null references employees,
 assigned_by bigint not null references employees, due date not null, mandatory boolean not null,
 expense numeric(14,2) not null check(expense>=0), currency varchar(3) not null,
 started timestamp with time zone, attempts int default 0 not null,
 completed timestamp with time zone, certificate uuid unique, recipient varchar(100),
 stars int check(stars between 1 and 5), feedback varchar(400),
 unique(course_id,learner)
);
create index learner_calendar on enrollments(learner,due);
create index manager_reviews on appraisals(lead_id);
create index peer_reviews on appraisals(peer_id);
