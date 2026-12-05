-- MASTER RESPONDE / paggOne
-- Execute no SQL Editor do projeto Supabase.
-- A service_role key fica somente no backend Render; nunca no aplicativo Android.

create table if not exists public.paggone_payments (
  id uuid primary key default gen_random_uuid(),
  provider_payment_id text not null unique,
  reference_id text,
  amount_cents bigint not null check (amount_cents > 0),
  currency text not null default 'BRL',
  status text not null default 'pending'
    check (status in ('pending', 'paid', 'failed', 'cancelled', 'refunded')),
  provider_payload jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists paggone_payments_reference_id_idx
  on public.paggone_payments (reference_id);
create index if not exists paggone_payments_status_idx
  on public.paggone_payments (status);

create table if not exists public.paggone_webhook_events (
  id uuid primary key default gen_random_uuid(),
  provider_event_id text not null unique,
  event_type text not null default 'unknown',
  payload jsonb not null,
  received_at timestamptz not null default now(),
  processed_at timestamptz
);

create index if not exists paggone_webhook_events_type_idx
  on public.paggone_webhook_events (event_type);

alter table public.paggone_payments enable row level security;
alter table public.paggone_webhook_events enable row level security;

-- Sem políticas para acesso público: apenas o backend com service_role
-- (que ignora RLS) deve ler/gravar estas tabelas.
