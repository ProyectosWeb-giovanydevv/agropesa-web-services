-- Tables of version 1.0 that changed later, with one company
create table company (id uuid not null primary key, name varchar(150) not null, ruc varchar(11), phone varchar(30),
    address varchar(200), profile_complete boolean not null, created_at timestamp(6) not null, version bigint,
    constraint uk_company_ruc unique (ruc));
create table account (id uuid not null primary key, company_id uuid not null, name varchar(120) not null,
    email varchar(160) not null, password_hash varchar(100), google_subject varchar(64),
    created_at timestamp(6) not null, last_login_at timestamp(6), version bigint,
    constraint uk_account_email unique (email), constraint uk_account_google_subject unique (google_subject));
insert into company values ('11111111-1111-1111-1111-111111111111', 'Acopio Antiguo', null, null, null, true,
    '2026-12-22 08:00:00', 0);
