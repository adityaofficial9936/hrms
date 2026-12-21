alter table applications add column employee_id bigint unique references employees(id);
