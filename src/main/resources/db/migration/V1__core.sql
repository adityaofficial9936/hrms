create table departments(name varchar(80) primary key);
create table employees(
 id bigint generated always as identity primary key,
 name varchar(100) not null,email varchar(150) unique not null,
 department varchar(80) references departments(name) not null,
 title varchar(100) not null, joined date not null,
 access_role varchar(30) not null, password_hash varchar(100) not null,
 active boolean default true not null
);
create table attendance(
 employee bigint references employees(id) not null, work_day date not null,
 arrival timestamp not null, departure timestamp, primary key(employee,work_day)
);
create table leaves(
 id bigint generated always as identity primary key,employee bigint references employees(id) not null,
 kind varchar(20) not null, starts date not null, ends date not null,
 days int not null, reason varchar(400) not null,status varchar(20) default 'Pending' not null
);
create index leave_employee on leaves(employee,starts);
create table jobs(
 id bigint generated always as identity primary key,title varchar(100) not null,
 department varchar(80) references departments(name) not null, location varchar(100) not null,
 status varchar(20) default 'Open' not null
);
create table applications(
 id bigint generated always as identity primary key,job bigint references jobs(id) not null,
 name varchar(100) not null,email varchar(150) not null,stage varchar(30) default 'Applied' not null,
 interview timestamp, unique(job,email)
);
create table payroll(
 id bigint generated always as identity primary key,employee bigint references employees(id) not null,
 period varchar(7) not null,basic numeric(14,2) not null,allowances numeric(14,2) not null,
 deductions numeric(14,2) not null,net numeric(14,2) not null,unique(employee,period)
);
create table reviews(id bigint generated always as identity primary key,
 employee bigint references employees(id) not null,goal varchar(400) not null, due date not null,
 feedback varchar(400), rating int check(rating between 1 and 5));
create table audit(id bigint generated always as identity primary key,
 actor varchar(150) not null,event varchar(300) not null,created timestamp default current_timestamp);
