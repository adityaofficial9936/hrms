alter table reimbursements drop constraint preview_link,
 add unique(tenant_id,preview_change),
 add foreign key(tenant_id,preview_change) references pay_changes(tenant_id,id);
