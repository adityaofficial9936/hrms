alter table reimbursements add column preview_change uuid references pay_changes(id);
alter table reimbursements add constraint preview_link unique(preview_change);
