alter table public.wallet
    add column if not exists "includeSavingsInBalance" boolean not null default false;
