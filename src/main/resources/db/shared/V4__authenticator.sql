alter table accounts add column authenticator text,
 add column pending_authenticator text,
 add column setup_expires timestamptz,
 add column last_step bigint not null default -1;
