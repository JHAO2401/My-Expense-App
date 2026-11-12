-- Access rules required by the cloud-only Android repository.
-- Run once in Supabase Dashboard > SQL Editor after applying 0001_shared_database.sql.

create or replace function public.current_app_user_id()
returns bigint
language sql stable security definer
set search_path = public
as $$
    select id
    from public.app_user
    where "authUserId" = auth.uid() and is_active
    limit 1;
$$;

create or replace function public.can_view_related_app_user(target_user_id bigint)
returns boolean
language sql stable security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.group_member viewer
        join public.group_member target on target."groupId" = viewer."groupId"
        where viewer."userId" = public.current_app_user_id()
          and target."userId" = target_user_id
    ) or exists (
        select 1
        from public.user_friend friend
        where friend."userId" = public.current_app_user_id()
          and friend."friendId" = target_user_id
    );
$$;

drop policy if exists app_user_read_self_or_admin on public.app_user;
create policy app_user_read_self_or_admin on public.app_user for select to authenticated
    using (
        "authUserId" = auth.uid()
        or public.is_app_admin()
        or public.can_view_related_app_user(id)
    );

drop policy if exists app_user_delete_admin_only on public.app_user;
create policy app_user_delete_admin_only on public.app_user for delete to authenticated
    using (public.is_app_admin());

-- Let an authenticated user look up one exact email for friend linking without
-- granting broad reads over the app_user directory.
create or replace function public.find_active_app_user_by_email(lookup_email text)
returns table (
    id bigint,
    email text,
    name text,
    role text,
    is_active boolean,
    failed_login_attempts integer,
    created_at bigint
)
language sql stable security definer
set search_path = public
as $$
    select u.id, u.email, u.name, u.role, u.is_active, u.failed_login_attempts, u.created_at
    from public.app_user u
    where public.current_app_user_id() is not null
      and u.is_active
      and lower(u.email) = lower(lookup_email)
    limit 1;
$$;
revoke all on function public.find_active_app_user_by_email(text) from public;
grant execute on function public.find_active_app_user_by_email(text) to authenticated;

-- App users can only create their own friend edge; the Android client stores one
-- directed edge and reads it back for the current user.
drop policy if exists friend_owner_or_admin on public.user_friend;
create policy friend_owner_or_admin on public.user_friend for all to authenticated
    using ("userId" = public.current_app_user_id() or public.is_app_admin())
    with check ("userId" = public.current_app_user_id() or public.is_app_admin());
