-- Nepal Browser encrypted sync (GeckoView 0.3.42).
-- One sealed record per account and kind. The app encrypts on the phone (AES-256-GCM, key never leaves the
-- phones), so this table only ever holds ciphertext. Row-level security limits every row to its owner.
create table if not exists public.nb_sync (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  kind text not null check (kind in ('meta', 'bookmarks', 'quick', 'settings', 'history')),
  item_id text not null default 'all' check (item_id = 'all'),
  ciphertext text not null check (ciphertext like 'v1.%' and char_length(ciphertext) <= 400000),
  updated_at timestamptz not null default now(),
  primary key (user_id, kind, item_id)
);

alter table public.nb_sync enable row level security;

drop policy if exists "nb_sync owner select" on public.nb_sync;
drop policy if exists "nb_sync owner insert" on public.nb_sync;
drop policy if exists "nb_sync owner update" on public.nb_sync;
drop policy if exists "nb_sync owner delete" on public.nb_sync;
create policy "nb_sync owner select" on public.nb_sync for select to authenticated using (user_id = (select auth.uid()));
create policy "nb_sync owner insert" on public.nb_sync for insert to authenticated with check (user_id = (select auth.uid()));
create policy "nb_sync owner update" on public.nb_sync for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "nb_sync owner delete" on public.nb_sync for delete to authenticated using (user_id = (select auth.uid()));

revoke all on public.nb_sync from anon;
grant select, insert, update, delete on public.nb_sync to authenticated;

create or replace function public.nb_sync_touch() returns trigger language plpgsql set search_path = '' as $$
begin
  new.updated_at := now();
  return new;
end $$;
drop trigger if exists nb_sync_touch on public.nb_sync;
create trigger nb_sync_touch before update on public.nb_sync for each row execute function public.nb_sync_touch();

select 'nb_sync ready' as status,
       (select relrowsecurity from pg_class where oid = 'public.nb_sync'::regclass) as row_level_security,
       (select count(*) from pg_policies where tablename = 'nb_sync') as policies;
