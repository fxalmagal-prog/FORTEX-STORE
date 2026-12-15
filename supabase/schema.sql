-- FORTEX STORE ULTIMATE database foundation. Run in Supabase SQL Editor.
create extension if not exists pgcrypto;

create or replace function public.set_updated_at()
returns trigger language plpgsql as $$
begin new.updated_at = now(); return new; end;
$$;

create table if not exists public.categories (
 id uuid primary key default gen_random_uuid(),
 name text not null unique,
 slug text not null unique,
 is_active boolean not null default true,
 created_at timestamptz not null default now()
);

create table if not exists public.apps (
 id uuid primary key default gen_random_uuid(),
 name text not null check (char_length(name) between 1 and 90),
 description text not null default '',
 version text not null default '1.0.0',
 category text not null default 'Tools',
 icon_url text not null default '',
 apk_url text not null check (apk_url like 'https://%'),
 changelog text not null default '',
 min_android text not null default 'Android 8.0+',
 is_published boolean not null default false,
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now()
);

create table if not exists public.app_releases (
 id uuid primary key default gen_random_uuid(),
 app_id uuid not null references public.apps(id) on delete cascade,
 version text not null,
 apk_url text not null check (apk_url like 'https://%'),
 changelog text not null default '',
 created_at timestamptz not null default now(),
 unique(app_id, version)
);

create table if not exists public.admin_audit (
 id bigint generated always as identity primary key,
 actor uuid not null references auth.users(id),
 action text not null,
 target_id uuid,
 details jsonb not null default '{}'::jsonb,
 created_at timestamptz not null default now()
);

drop trigger if exists apps_updated_at on public.apps;
create trigger apps_updated_at before update on public.apps
for each row execute function public.set_updated_at();

create index if not exists apps_public_updated_idx on public.apps(is_published, updated_at desc);
create index if not exists releases_app_created_idx on public.app_releases(app_id, created_at desc);

alter table public.categories enable row level security;
alter table public.apps enable row level security;
alter table public.app_releases enable row level security;
alter table public.admin_audit enable row level security;

drop policy if exists categories_public_read on public.categories;
create policy categories_public_read on public.categories
for select to anon, authenticated using (is_active = true);

drop policy if exists apps_public_read on public.apps;
create policy apps_public_read on public.apps
for select to anon, authenticated using (is_published = true);

drop policy if exists releases_public_read on public.app_releases;
create policy releases_public_read on public.app_releases
for select to anon, authenticated
using (exists(select 1 from public.apps a where a.id = app_id and a.is_published = true));

drop policy if exists categories_admin_all on public.categories;
create policy categories_admin_all on public.categories
for all to authenticated
using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

drop policy if exists apps_admin_all on public.apps;
create policy apps_admin_all on public.apps
for all to authenticated
using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

drop policy if exists releases_admin_all on public.app_releases;
create policy releases_admin_all on public.app_releases
for all to authenticated
using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

drop policy if exists audit_admin_read on public.admin_audit;
create policy audit_admin_read on public.admin_audit
for select to authenticated
using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

insert into public.categories(name, slug) values
 ('Tools','tools'), ('AI','ai'), ('Education','education'),
 ('Productivity','productivity'), ('Business','business')
on conflict (slug) do nothing;

-- Create the admin user in Authentication > Users first.
-- Replace the email below, then run this UPDATE as the project owner.
update auth.users
set raw_app_meta_data = coalesce(raw_app_meta_data, '{}'::jsonb) || '{"role":"admin"}'::jsonb
where email = 'YOUR_ADMIN_EMAIL';

-- Sign out and back in to refresh the JWT. Never expose service_role/secret keys in Android.


-- Public downloads bucket. Upload APKs from Supabase Dashboard > Storage.
-- The Android client must NEVER contain the service_role key.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'fortex-apks',
  'fortex-apks',
  true,
  157286400,
  array['application/vnd.android.package-archive','application/octet-stream']
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Public can download Fortex APKs" on storage.objects;
create policy "Public can download Fortex APKs"
on storage.objects for select
to anon, authenticated
using (bucket_id = 'fortex-apks');

drop policy if exists "Admins upload Fortex APKs" on storage.objects;
create policy "Admins upload Fortex APKs"
on storage.objects for insert
to authenticated
with check (
  bucket_id = 'fortex-apks'
  and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin'
);

drop policy if exists "Admins update Fortex APKs" on storage.objects;
create policy "Admins update Fortex APKs"
on storage.objects for update
to authenticated
using (
  bucket_id = 'fortex-apks'
  and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin'
)
with check (
  bucket_id = 'fortex-apks'
  and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin'
);

drop policy if exists "Admins delete Fortex APKs" on storage.objects;
create policy "Admins delete Fortex APKs"
on storage.objects for delete
to authenticated
using (
  bucket_id = 'fortex-apks'
  and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin'
);

-- Keep an audit trail for application record changes.
create or replace function public.audit_app_change()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  action_name text;
  target uuid;
begin
  if (auth.jwt() -> 'app_metadata' ->> 'role') <> 'admin' then
    return coalesce(new, old);
  end if;

  if TG_OP = 'INSERT' then
    action_name := 'app_created';
    target := new.id;
  elsif TG_OP = 'UPDATE' then
    action_name := 'app_updated';
    target := new.id;
  else
    action_name := 'app_deleted';
    target := old.id;
  end if;

  insert into public.admin_audit(actor, action, target_id, details)
  values (
    auth.uid(),
    action_name,
    target,
    jsonb_build_object('table', 'apps')
  );

  return coalesce(new, old);
end;
$$;

drop trigger if exists apps_audit_changes on public.apps;
create trigger apps_audit_changes
after insert or update or delete on public.apps
for each row execute function public.audit_app_change();

-- Basic admin dashboard view: aggregate counts, exposed only to admins.
create or replace view public.admin_store_stats
with (security_invoker = true)
as
select
  count(*)::bigint as total_apps,
  count(*) filter (where is_published)::bigint as published_apps,
  count(*) filter (where not is_published)::bigint as draft_apps
from public.apps;

grant select on public.admin_store_stats to authenticated;
