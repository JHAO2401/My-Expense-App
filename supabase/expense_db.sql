-- Moo On database installation for a new Supabase project.
-- Run this whole file in SQL Editor. The Android app uses these tables and RPCs.
-- Each function has one final definition. Financial writes and cross-user access
-- are checked here so concurrent devices share one consistent result.

begin;
set local check_function_bodies = off;
set local search_path = public;

-- Tables
-- --------------------------------------------------------------------------

create table if not exists public.app_user (
    id bigint generated always as identity not null,
    "authUserId" uuid not null,
    email text not null,
    name text not null default ''::text,
    created_at bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    "avatarPath" text,
    "avatarMimeType" text,
    "avatarPreset" text,
    constraint "app_user_authUserId_fkey" FOREIGN KEY ("authUserId") REFERENCES auth.users(id) ON DELETE CASCADE,
    constraint "app_user_authUserId_key" UNIQUE ("authUserId"),
    constraint app_user_email_key UNIQUE (email),
    constraint app_user_pkey PRIMARY KEY (id)
);

create table if not exists public.wallet (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    name text not null,
    balance double precision not null default 0,
    currency text not null default 'MYR'::text,
    color text not null default '#6200EE'::text,
    "isDefault" boolean not null default false,
    "includeSavingsInBalance" boolean not null default false,
    "cardMediaPath" text,
    "cardMediaMimeType" text,
    constraint wallet_pkey PRIMARY KEY (id),
    constraint "wallet_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.category (
    id bigint generated always as identity not null,
    "userId" bigint,
    name text not null,
    type text not null default 'EXPENSE'::text,
    icon text not null default 'wallet'::text,
    color text not null default '#6200EE'::text,
    constraint category_pkey PRIMARY KEY (id),
    constraint "category_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE SET NULL
);

create table if not exists public.budget (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    "categoryId" bigint,
    amount double precision not null,
    "periodMonth" integer not null,
    "periodType" text not null default 'MONTHLY'::text,
    "startDate" bigint not null,
    "endDate" bigint not null,
    "alertThreshold" double precision not null default 0.8,
    "timeZoneId" text not null default 'Asia/Kuala_Lumpur'::text,
    constraint "budget_categoryId_fkey" FOREIGN KEY ("categoryId") REFERENCES public.category(id) ON DELETE SET NULL,
    constraint budget_pkey PRIMARY KEY (id),
    constraint "budget_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.group_table (
    id bigint generated always as identity not null,
    name text not null,
    "createdBy" bigint not null,
    "createdAt" bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    "avatarPath" text,
    "avatarMimeType" text,
    "avatarPreset" text,
    chat jsonb not null default '{"messages": [], "revision": 0}'::jsonb,
    "groupCards" jsonb not null default '{"cards": {}, "events": []}'::jsonb,
    constraint "group_table_createdBy_fkey" FOREIGN KEY ("createdBy") REFERENCES public.app_user(id) ON DELETE CASCADE,
    constraint group_table_pkey PRIMARY KEY (id)
);

create table if not exists public.group_member (
    "groupId" bigint not null,
    "userId" bigint not null,
    "joinedAt" bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    constraint "group_member_groupId_fkey" FOREIGN KEY ("groupId") REFERENCES public.group_table(id) ON DELETE CASCADE,
    constraint group_member_pkey PRIMARY KEY ("groupId", "userId"),
    constraint "group_member_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.group_expense (
    id bigint generated always as identity not null,
    "groupId" bigint not null,
    "paidBy" bigint not null,
    amount double precision not null,
    description text not null,
    date bigint not null,
    "splitType" text not null default 'EQUAL'::text,
    "splitBill" jsonb,
    constraint "group_expense_groupId_fkey" FOREIGN KEY ("groupId") REFERENCES public.group_table(id) ON DELETE CASCADE,
    constraint "group_expense_paidBy_fkey" FOREIGN KEY ("paidBy") REFERENCES public.app_user(id) ON DELETE CASCADE,
    constraint group_expense_pkey PRIMARY KEY (id)
);

create table if not exists public.expense_share (
    "groupExpenseId" bigint not null,
    "userId" bigint not null,
    "amountOwed" double precision not null,
    "isSettled" boolean not null default false,
    constraint "expense_share_groupExpenseId_fkey" FOREIGN KEY ("groupExpenseId") REFERENCES public.group_expense(id) ON DELETE CASCADE,
    constraint expense_share_pkey PRIMARY KEY ("groupExpenseId", "userId"),
    constraint "expense_share_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.savings_goal (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    name text not null,
    "targetAmount" double precision not null,
    "currentAmount" double precision not null default 0,
    "targetDate" bigint not null,
    icon text not null default 'savings'::text,
    color text not null default '#6200EE'::text,
    "autoSaveIncome" boolean not null default false,
    "autoSaveAmount" double precision not null default 0,
    "notificationCycle" bigint not null default 0,
    constraint savings_goal_pkey PRIMARY KEY (id),
    constraint "savings_goal_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.recurring_bill (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    name text not null,
    amount double precision not null,
    "categoryId" bigint,
    "cycleType" text not null default 'MONTHLY'::text,
    "dayOfMonth" integer not null default 1,
    "nextDueDate" bigint not null,
    "isActive" boolean not null default true,
    avatar text not null default '🧾'::text,
    "completionLockedUntil" bigint not null default 0,
    constraint "recurring_bill_categoryId_fkey" FOREIGN KEY ("categoryId") REFERENCES public.category(id) ON DELETE SET NULL,
    constraint recurring_bill_pkey PRIMARY KEY (id),
    constraint "recurring_bill_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.transaction_record (
    id bigint generated always as identity not null,
    "walletId" bigint not null,
    "categoryId" bigint,
    "userId" bigint not null,
    amount double precision not null,
    type text not null default 'EXPENSE'::text,
    note text,
    date bigint not null,
    "receiptImageUri" text,
    "groupExpenseId" bigint,
    "recurringBillId" bigint,
    "splitBill" jsonb,
    constraint "transaction_record_categoryId_fkey" FOREIGN KEY ("categoryId") REFERENCES public.category(id) ON DELETE SET NULL,
    constraint "transaction_record_groupExpenseId_fkey" FOREIGN KEY ("groupExpenseId") REFERENCES public.group_expense(id) ON DELETE SET NULL,
    constraint transaction_record_pkey PRIMARY KEY (id),
    constraint "transaction_record_recurringBillId_fkey" FOREIGN KEY ("recurringBillId") REFERENCES public.recurring_bill(id) ON DELETE SET NULL,
    constraint "transaction_record_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE,
    constraint "transaction_record_walletId_fkey" FOREIGN KEY ("walletId") REFERENCES public.wallet(id) ON DELETE CASCADE
);

create table if not exists public.savings_contribution (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    "goalId" bigint,
    "walletId" bigint,
    "sourceTransactionId" bigint,
    amount double precision not null,
    source text not null default 'MANUAL'::text,
    "createdAt" bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    constraint savings_contribution_amount_check CHECK (((amount > (0)::double precision) AND (amount < 'Infinity'::double precision))),
    constraint "savings_contribution_goalId_fkey" FOREIGN KEY ("goalId") REFERENCES public.savings_goal(id) ON DELETE SET NULL,
    constraint savings_contribution_pkey PRIMARY KEY (id),
    constraint "savings_contribution_sourceTransactionId_fkey" FOREIGN KEY ("sourceTransactionId") REFERENCES public.transaction_record(id) ON DELETE SET NULL,
    constraint savings_contribution_source_check CHECK ((source = ANY (ARRAY['MANUAL'::text, 'AUTO_INCOME'::text]))),
    constraint "savings_contribution_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE,
    constraint "savings_contribution_walletId_fkey" FOREIGN KEY ("walletId") REFERENCES public.wallet(id) ON DELETE SET NULL
);

create table if not exists public.user_friend (
    "userId" bigint not null,
    "friendId" bigint not null,
    "createdAt" bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    chat jsonb not null default '{"messages": [], "revision": 0}'::jsonb,
    constraint user_friend_check CHECK (("userId" <> "friendId")),
    constraint "user_friend_friendId_fkey" FOREIGN KEY ("friendId") REFERENCES public.app_user(id) ON DELETE CASCADE,
    constraint user_friend_pkey PRIMARY KEY ("userId", "friendId"),
    constraint "user_friend_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

create table if not exists public.user_notification (
    id bigint generated always as identity not null,
    "userId" bigint not null,
    type text not null,
    "reportCount" integer not null default 0,
    "createdAt" bigint not null default ((EXTRACT(epoch FROM now()) * (1000)::numeric))::bigint,
    "isRead" boolean not null default false,
    title text not null default ''::text,
    message text not null default ''::text,
    "actorId" bigint,
    "groupId" bigint,
    status text,
    "billId" text,
    "isDismissed" boolean not null default false,
    "splitSession" jsonb,
    "eventKey" text,
    "financeDetail" jsonb,
    constraint "user_notification_actorId_fkey" FOREIGN KEY ("actorId") REFERENCES public.app_user(id) ON DELETE SET NULL,
    constraint "user_notification_groupId_fkey" FOREIGN KEY ("groupId") REFERENCES public.group_table(id) ON DELETE SET NULL,
    constraint user_notification_pkey PRIMARY KEY (id),
    constraint "user_notification_userId_fkey" FOREIGN KEY ("userId") REFERENCES public.app_user(id) ON DELETE CASCADE
);

-- Indexes
-- --------------------------------------------------------------------------

create index if not exists budget_category_idx ON public.budget USING btree ("categoryId");
create index if not exists budget_user_period_idx ON public.budget USING btree ("userId", "periodType");
create index if not exists category_user_idx ON public.category USING btree ("userId");
create index if not exists expense_share_user_idx ON public.expense_share USING btree ("userId");
create index if not exists group_expense_group_date_idx ON public.group_expense USING btree ("groupId", date DESC);
create index if not exists group_expense_payer_idx ON public.group_expense USING btree ("paidBy");
create unique index if not exists group_expense_split_request_unique ON public.group_expense USING btree ("paidBy", (("splitBill" ->> 'id'::text))) WHERE ("splitBill" IS NOT NULL);
create index if not exists group_member_user_group_idx ON public.group_member USING btree ("userId", "groupId");
create index if not exists group_creator_idx ON public.group_table USING btree ("createdBy");
create index if not exists recurring_bill_category_idx ON public.recurring_bill USING btree ("categoryId");
create index if not exists recurring_bill_user_due_idx ON public.recurring_bill USING btree ("userId", "nextDueDate");
create index if not exists savings_contribution_goal_idx ON public.savings_contribution USING btree ("goalId");
create unique index if not exists savings_contribution_income_goal_idx ON public.savings_contribution USING btree ("sourceTransactionId", "goalId") WHERE ("sourceTransactionId" IS NOT NULL);
create index if not exists savings_contribution_transaction_idx ON public.savings_contribution USING btree ("sourceTransactionId");
create index if not exists savings_contribution_user_date_idx ON public.savings_contribution USING btree ("userId", "createdAt" DESC);
create index if not exists savings_contribution_wallet_idx ON public.savings_contribution USING btree ("walletId");
create index if not exists savings_goal_user_idx ON public.savings_goal USING btree ("userId");
create index if not exists transaction_category_idx ON public.transaction_record USING btree ("categoryId");
create index if not exists transaction_group_expense_idx ON public.transaction_record USING btree ("groupExpenseId");
create index if not exists transaction_recurring_bill_idx ON public.transaction_record USING btree ("recurringBillId");
create unique index if not exists transaction_split_request_unique ON public.transaction_record USING btree ("userId", (("splitBill" ->> 'id'::text))) WHERE ("splitBill" IS NOT NULL);
create index if not exists transaction_user_date_idx ON public.transaction_record USING btree ("userId", date DESC);
create index if not exists transaction_user_type_date_idx ON public.transaction_record USING btree ("userId", type, date DESC);
create index if not exists transaction_wallet_idx ON public.transaction_record USING btree ("walletId");
create index if not exists user_friend_friend_idx ON public.user_friend USING btree ("friendId");
create unique index if not exists finance_notification_once ON public.user_notification USING btree ("userId", "eventKey") WHERE ("eventKey" IS NOT NULL);
create index if not exists notification_user_created_idx ON public.user_notification USING btree ("userId", "createdAt" DESC);
create unique index if not exists social_friend_request_pending ON public.user_notification USING btree ("userId", "actorId") WHERE ((type = 'friend_request'::text) AND (status = 'pending'::text));
create unique index if not exists social_group_invite_pending ON public.user_notification USING btree ("userId", "groupId") WHERE ((type = 'group_invite'::text) AND (status = 'pending'::text));
create index if not exists social_outgoing_requests ON public.user_notification USING btree ("actorId", status);
create index if not exists split_bill_invitation_lookup ON public.user_notification USING btree ("billId", "actorId", status) WHERE (type = 'bill_invite'::text);
create unique index if not exists split_bill_invitation_unique ON public.user_notification USING btree ("actorId", "userId", "billId") WHERE (type = 'bill_invite'::text);
create unique index if not exists split_card_approval_unique ON public.user_notification USING btree ("actorId", "userId", "billId") WHERE (type = 'bill_card_approval'::text);
create unique index if not exists split_session_owner_bill_unique ON public.user_notification USING btree ("actorId", "billId") WHERE (type = 'bill_session'::text);
create index if not exists wallet_user_idx ON public.wallet USING btree ("userId");

-- Functions - Accounts
-- --------------------------------------------------------------------------

create or replace function public.account_delete_own(p_confirm boolean, p_email text)
returns boolean
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();auth_id uuid:=auth.uid();email_address text;g record;
 card_data jsonb;chat_data jsonb;messages jsonb;message jsonb;revision bigint;modified boolean;
 n record;session jsonb;doc jsonb;field text;
begin
 if actor is null or auth_id is null then raise exception 'Sign in again before deleting your account.' using errcode='42501';end if;
 select email into email_address from public.app_user where id=actor and "authUserId"=auth_id for update;
 if not found or p_confirm is distinct from true or lower(btrim(coalesce(p_email,'')))<>lower(email_address) then
  raise exception 'Confirm permanent deletion with your account email.' using errcode='42501';end if;
 if jsonb_array_length(public.account_deletion_media())>0 then
  raise exception 'File cleanup is incomplete. Retry deleting your account.' using errcode='40001';end if;

 -- Deleting a group also deletes its chat, membership and shared bills.
 delete from public.group_table where "createdBy"=actor;
 -- Member cards and authored messages are removed from groups owned by others.
 for g in select id,"groupCards",chat from public.group_table order by id for update loop
  card_data:=g."groupCards";
  if card_data->'overview'->>'userId'=actor::text then card_data:=card_data-'overview';end if;
  card_data:=jsonb_set(card_data,'{cards}',coalesce(card_data->'cards','{}')-actor::text);
  card_data:=jsonb_set(card_data,'{events}',(select coalesce(jsonb_agg(value),'[]') from jsonb_array_elements(coalesce(card_data->'events','[]')) where value->>'userId'<>actor::text));
  card_data:=jsonb_set(card_data,'{hiddenViews}',coalesce(card_data->'hiddenViews','{}')-actor::text);
  chat_data:=g.chat;messages:='[]';revision:=coalesce((chat_data->>'revision')::bigint,0);modified:=false;
  for message in select value from jsonb_array_elements(coalesce(chat_data->'messages','[]')) loop
   if message->>'senderId'=actor::text then
    revision:=revision+1;modified:=true;
    message:=jsonb_build_object('id',message->>'id','senderId',0,'text','','deleted',true,'revision',revision,'createdAt',message->'createdAt');
   end if;
   messages:=messages||jsonb_build_array(message);
  end loop;
  if modified then chat_data:=jsonb_build_object('revision',revision,'messages',messages);end if;
  update public.group_table set "groupCards"=card_data,chat=chat_data where id=g.id and
   ("groupCards" is distinct from card_data or chat is distinct from chat_data);
 end loop;
 -- Keep other people's money records, removing the departing account's identity.
 update public.transaction_record set "splitBill"=null,note='Split bill',"receiptImageUri"=null
 where "userId"<>actor and "splitBill"->'receipt'->>'userId'=actor::text;
 update public.transaction_record set "splitBill"=public.account_forget_bill("splitBill",actor)
 where "userId"<>actor and "splitBill" is distinct from public.account_forget_bill("splitBill",actor);
 update public.group_expense set "splitBill"=public.account_forget_bill("splitBill",actor)
 where "paidBy"<>actor and "splitBill" is distinct from public.account_forget_bill("splitBill",actor);
 -- Remove the same identity from retained recent-split/session JSON.
 for n in select id,"splitSession" from public.user_notification where type='bill_session'
  and "userId"<>actor and "actorId"<>actor and "splitSession" is not null order by id for update loop
  session:=n."splitSession";doc:=session->'document';
  if exists(select 1 from jsonb_array_elements(coalesce(doc->'people','[]')) where value->>'userId'=actor::text) then
   if session->>'status'='open' then
    -- A departed participant's assignments return to unassigned, matching normal session sync.
    doc:=jsonb_set(doc,'{people}',(select coalesce(jsonb_agg(value),'[]') from jsonb_array_elements(doc->'people') where value->>'userId' is distinct from actor::text));
    doc:=jsonb_set(doc,'{portions}',(select coalesce(jsonb_agg(value),'[]') from jsonb_array_elements(coalesce(doc->'portions','[]')) where not(value->'people'?('user:'||actor))));
    doc:=jsonb_set(doc,'{paidPeople}','[]');
   end if;
   doc:=public.account_forget_bill(doc,actor);
   session:=session||jsonb_build_object('document',doc,'revision',coalesce((session->>'revision')::bigint,0)+1);
  end if;
  foreach field in array array['joined','hiddenFrom','activeClients','enteredAt','entryLease'] loop
   if session ? field then session:=jsonb_set(session,array[field],(session->field)-actor::text);end if;
  end loop;
  if session is distinct from n."splitSession" then update public.user_notification set "splitSession"=session where id=n.id;end if;
 end loop;
 perform public.person_debt_archive_account(actor);
 delete from public.user_notification where "userId"=actor or "actorId"=actor;
 delete from public.category where "userId"=actor;
 -- auth.users -> app_user cascades all remaining personal finance and social rows.
 delete from auth.users where id=auth_id;
 if not found then raise exception 'Account deletion did not finish. Retry.';end if;
 return true;
end;$fn$;

create or replace function public.account_deletion_media()
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();auth_id uuid:=auth.uid();result jsonb;
begin
 if actor is null or auth_id is null then raise exception 'Sign in again before deleting your account.' using errcode='42501';end if;
 perform public.person_debt_require_settled(actor);
 if exists(select 1 from public.group_table g where g."createdBy"=actor and public.group_has_open_split(g.id)) then
  raise exception 'group_split_in_progress' using errcode='23514';end if;
 select coalesce(jsonb_agg(jsonb_build_object('bucketId',o.bucket_id,'name',o.name)),'[]') into result
 from storage.objects o where o.bucket_id='app-media' and (
  o.owner_id=auth_id::text or
  split_part(o.name,'/',1) in ('profile','receipt') and split_part(o.name,'/',2)=actor::text or
  split_part(o.name,'/',1)='wallet' and exists(select 1 from public.wallet w where w."userId"=actor and w.id::text=split_part(o.name,'/',2)) or
  split_part(o.name,'/',1) in ('group','group-card') and exists(select 1 from public.group_table g where g."createdBy"=actor and g.id::text=split_part(o.name,'/',2)) or
  split_part(o.name,'/',1)='group-card' and split_part(o.name,'/',3)=actor::text);
 return result;
end;$fn$;

create or replace function public.account_deletion_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'self_only_files_before_account_v2';$fn$;

create or replace function public.account_forget_bill(document jsonb, actor bigint)
returns jsonb
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare result jsonb:=public.account_forget_bill_default(document,actor);key text:='user:'||actor;
begin
 if jsonb_typeof(result)='object' and jsonb_typeof(result->'percentages')='object' and (result->'percentages')?key then
  result:=jsonb_set(result,'{percentages}',((result->'percentages')-key)||
   jsonb_build_object('deleted:'||actor,result->'percentages'->key));
 end if;
 if jsonb_typeof(result->'coveredBy')='object' then
  result:=jsonb_set(result,'{coveredBy}',(select coalesce(jsonb_object_agg(
   case when borrower=key then 'deleted:'||actor else borrower end,
   case when payer=key then 'deleted:'||actor else payer end),'{}'::jsonb)
   from jsonb_each_text(result->'coveredBy') edges(borrower,payer)));
 end if;
 return result;
end;$fn$;

create or replace function public.account_forget_bill_default(document jsonb, actor bigint)
returns jsonb
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare result jsonb;entry record;
begin
 if jsonb_typeof(document)='array' then
  select coalesce(jsonb_agg(public.account_forget_bill(value,actor)),'[]') into result from jsonb_array_elements(document);
  return result;
 elsif jsonb_typeof(document)='object' then
  select coalesce(jsonb_object_agg(key,public.account_forget_bill(value,actor)),'{}') into result from jsonb_each(document);
  if result ? 'groupCardPayments' then result:=jsonb_set(result,'{groupCardPayments}',(result->'groupCardPayments')-actor::text);end if;
  if document->>'userId'=actor::text then
   result:=result||jsonb_build_object('userId',null,'name','Deleted account');
   if result ? 'groupCardName' then result:=result||jsonb_build_object('groupCardName','Deleted account');end if;
  end if;
  return result;
 elsif jsonb_typeof(document)='string' and document=to_jsonb('user:'||actor) then return to_jsonb('deleted:'||actor);
 end if;
 return document;
end;$fn$;

create or replace function public.account_media_live_owner()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 if new.bucket_id='app-media' and auth.uid() is not null then
  perform 1 from public.app_user where "authUserId"=auth.uid() for key share;
  if not found then raise exception 'This account no longer exists.' using errcode='42501';end if;
 end if;
 return new;
end;$fn$;

create or replace function public.create_app_user_for_auth_user()
returns trigger
language plpgsql security definer set search_path = 'public' as $fn$
begin
    insert into public.app_user ("authUserId", email, name)
    values (
        new.id,
        coalesce(new.email, ''),
        coalesce(new.raw_user_meta_data ->> 'name', '')
    )
    on conflict ("authUserId") do update
        set email = excluded.email;
    return new;
end;
$fn$;

create or replace function public.current_app_user_id()
returns bigint
language sql STABLE security definer set search_path = 'public' as $fn$
    select id from public.app_user where "authUserId" = auth.uid() limit 1;
$fn$;

create or replace function public.find_app_user_by_email(lookup_email text)
returns TABLE(id bigint, email text, name text, created_at bigint)
language sql STABLE security definer set search_path = 'public' as $fn$
    select u.id, u.email, u.name, u.created_at
    from public.app_user u
    where public.current_app_user_id() is not null
      and lower(u.email) = lower(lookup_email)
    limit 1;
$fn$;

create or replace function public.protect_app_user_auth_identity()
returns trigger
language plpgsql security definer set search_path = 'public' as $fn$
begin
    if auth.uid() is not null and new."authUserId" is distinct from old."authUserId" then
        raise exception 'The authentication identity cannot be changed.';
    end if;
    return new;
end;
$fn$;

-- Functions - Private media access
-- --------------------------------------------------------------------------

create or replace function public.can_read_app_media(object_name text)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare
    v_actor bigint := public.current_app_user_id();
    v_kind text := split_part(object_name, '/', 1);
    v_identifier text := split_part(object_name, '/', 2);
    v_id bigint;
begin
    if v_actor is null or v_identifier !~ '^[1-9][0-9]{0,17}$'
       or array_length(string_to_array(object_name, '/'), 1) <> 3
       or split_part(object_name, '/', 3) = '' then
        return false;
    end if;
    v_id := v_identifier::bigint;
    case v_kind
        when 'profile' then
            return exists (select 1 from public.app_user u where u.id = v_id)
                and (v_id = v_actor or public.can_view_related_app_user(v_id));
        when 'wallet' then
            return exists (select 1 from public.wallet w where w.id = v_id
                and w."userId" = v_actor);
        when 'group' then
            return exists (select 1 from public.group_table g where g.id = v_id
                and (g."createdBy" = v_actor or public.is_group_member(g.id)));
        when 'receipt' then
            return exists (select 1 from public.app_user u where u.id = v_id)
                and v_id = v_actor;
        else return false;
    end case;
end;
$fn$;

create or replace function public.can_read_group_card_media(object_name text)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();parts text[]:=string_to_array(object_name,'/');gid bigint;data jsonb;
begin
 if public.can_write_group_card_media(object_name) then return true;end if;
 if actor is null or object_name!~'^group-card/[1-9][0-9]*/(group|[1-9][0-9]*)/[a-f0-9-]+[.](png|jpg|gif|webp|bmp|heic)$' then return false;end if;
 gid:=parts[2]::bigint;
 if not exists(select 1 from public.group_member where "groupId"=gid and "userId"=actor) then return false;end if;
 select "groupCards" into data from public.group_table where id=gid;
 if parts[3]='group' then return data->'overview'->>'mediaPath'=object_name;end if;
 return exists(select 1 from public.group_member where "groupId"=gid and "userId"=parts[3]::bigint) and data->'cards'->parts[3]->>'mediaPath'=object_name;
exception when invalid_text_representation or numeric_value_out_of_range then return false;
end;$fn$;

create or replace function public.can_read_split_bill_photo(object_name text)
returns boolean
language sql STABLE security definer set search_path = '' as $fn$
    select public.current_app_user_id() is not null and object_name like 'receipt/%' and (
        exists(select 1 from public.group_expense e where public.is_group_member(e."groupId") and
            ((e."splitBill"->'receipt'->'pages') ? object_name or (e."splitBill"->'receipt'->'originalPages') ? object_name))
        or exists(select 1 from public.transaction_record t where t."groupExpenseId" is null and
            ((t."splitBill"->'receipt'->'pages') ? object_name or (t."splitBill"->'receipt'->'originalPages') ? object_name)
            and (t."userId" = public.current_app_user_id() or exists(
                select 1 from public.user_notification n where n."actorId" = t."userId" and n."userId" = public.current_app_user_id()
                and n."billId" = t."splitBill"->>'id' and n.type = 'bill_invite' and n.status = 'accepted')))
    );
$fn$;

create or replace function public.can_write_app_media(object_name text)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare
    v_actor bigint := public.current_app_user_id();
    v_kind text := split_part(object_name, '/', 1);
    v_identifier text := split_part(object_name, '/', 2);
    v_id bigint;
begin
    if v_actor is null or v_identifier !~ '^[1-9][0-9]{0,17}$'
       or array_length(string_to_array(object_name, '/'), 1) <> 3
       or split_part(object_name, '/', 3) = '' then
        return false;
    end if;
    v_id := v_identifier::bigint;
    case v_kind
        when 'profile' then
            return exists (select 1 from public.app_user u where u.id = v_id)
                and v_id = v_actor;
        when 'wallet' then
            return exists (select 1 from public.wallet w where w.id = v_id
                and w."userId" = v_actor);
        when 'group' then
            return exists (select 1 from public.group_table g where g.id = v_id
                and g."createdBy" = v_actor);
        when 'receipt' then
            return exists (select 1 from public.app_user u where u.id = v_id)
                and v_id = v_actor;
        else return false;
    end case;
end;
$fn$;

create or replace function public.can_write_group_card_media(object_name text)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();parts text[]:=string_to_array(object_name,'/');gid bigint;scope text;
begin
 if actor is null or object_name!~'^group-card/[1-9][0-9]*/(group|[1-9][0-9]*)/[a-f0-9-]+[.](png|jpg|gif|webp|bmp|heic)$' then return false;end if;
 gid:=parts[2]::bigint;scope:=parts[3];
 if not exists(select 1 from public.group_member where "groupId"=gid and "userId"=actor) then return false;end if;
 return case when scope='group' then exists(select 1 from public.group_table where id=gid and "createdBy"=actor) else scope=actor::text end;
exception when invalid_text_representation or numeric_value_out_of_range then return false;
end;$fn$;

-- Functions - Friends, groups and chat
-- --------------------------------------------------------------------------

create or replace function public.can_view_related_app_user(target_user_id bigint)
returns boolean
language sql STABLE security definer set search_path = '' as $fn$
  select exists(select 1 from public.group_member viewer join public.group_member target on target."groupId"=viewer."groupId"
    where viewer."userId"=public.current_app_user_id() and target."userId"=target_user_id)
  or exists(select 1 from public.user_friend f where f."userId"=public.current_app_user_id() and f."friendId"=target_user_id)
  or exists(select 1 from public.user_notification n where n."userId"=public.current_app_user_id()
    and n."actorId"=target_user_id and n.type in ('friend_request','friend_accepted','group_invite','group_accepted'));
$fn$;

create or replace function public.is_group_member(target_group_id bigint)
returns boolean
language sql STABLE security definer set search_path = 'public' as $fn$
    select exists (
        select 1 from public.group_member
        where "groupId" = target_group_id
          and "userId" = public.current_app_user_id()
    );
$fn$;

create or replace function public.social_can_chat(topic_name text)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id(); first_id bigint; second_id bigint;
begin
  if actor is null then return false; end if;
  if topic_name ~ '^group-chat:[1-9][0-9]{0,17}$' then
    first_id := split_part(topic_name,':',2)::bigint;
    return exists(select 1 from public.group_table where id=first_id and ("createdBy"=actor or public.is_group_member(id)));
  end if;
  if topic_name is null or topic_name !~ '^chat:[1-9][0-9]{0,17}:[1-9][0-9]{0,17}$' then return false; end if;
  first_id := split_part(topic_name,':',2)::bigint; second_id := split_part(topic_name,':',3)::bigint;
  return first_id < second_id and actor in (first_id,second_id)
    and exists(select 1 from public.user_friend where "userId"=first_id and "friendId"=second_id)
    and exists(select 1 from public.user_friend where "userId"=second_id and "friendId"=first_id);
end;
$fn$;

create or replace function public.social_chat_commit(thread_type text, target_id bigint, document jsonb)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id();
begin
  if thread_type='friend' then
    update public.user_friend set chat=document where "userId"=least(actor,target_id) and "friendId"=greatest(actor,target_id);
  elsif thread_type='group' then update public.group_table set chat=document where id=target_id;
  else raise exception 'Unknown chat type.'; end if;
end;
$fn$;

create or replace function public.social_chat_delete(thread_type text, target_id bigint, message_id uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id(); document jsonb; message jsonb; position_value integer; next_revision bigint;
begin
  document := public.social_chat_document(thread_type,target_id,true);
  select m,(ordinality-1)::integer into message,position_value
    from jsonb_array_elements(document->'messages') with ordinality as entries(m,ordinality) where m->>'id'=message_id::text;
  if message is null then raise exception 'This message is no longer available.'; end if;
  if (message->>'senderId')::bigint is distinct from actor then
    raise exception 'You can only delete your own messages.' using errcode = '42501';
  end if;
  if coalesce((message->>'deleted')::boolean,false) then return public.social_chat_event(message,actor); end if;
  -- Keep a tombstone so late retries and reconnects cannot restore deleted content.
  message := message || '{"deleted":true,"text":""}'::jsonb;
  next_revision := (document->>'revision')::bigint+1;
  message := message || jsonb_build_object('revision',next_revision);
  document := jsonb_set(jsonb_set(document,array['messages',position_value::text],message),'{revision}',to_jsonb(next_revision));
  perform public.social_chat_commit(thread_type,target_id,document);
  return public.social_chat_event(message,actor);
end;
$fn$;

create or replace function public.social_chat_delete_policy()
returns text
language sql IMMUTABLE set search_path = '' as $fn$ select 'sender_only'::text; $fn$;

create or replace function public.social_chat_document(thread_type text, target_id bigint, lock_row boolean)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id(); document jsonb;
begin
  if actor is null or target_id is null or target_id <= 0 then raise exception 'Sign in to open this chat.'; end if;
  if thread_type = 'friend' then
    if actor = target_id or not exists(select 1 from public.user_friend where "userId"=actor and "friendId"=target_id)
      or not exists(select 1 from public.user_friend where "userId"=target_id and "friendId"=actor)
      then raise exception 'Only accepted friends can use this chat.'; end if;
    if lock_row then
      select chat into document from public.user_friend
        where "userId"=least(actor,target_id) and "friendId"=greatest(actor,target_id) for update;
    else
      select chat into document from public.user_friend
        where "userId"=least(actor,target_id) and "friendId"=greatest(actor,target_id);
    end if;
  elsif thread_type = 'group' then
    if not exists(select 1 from public.group_table where id=target_id
      and ("createdBy"=actor or public.is_group_member(id))) then raise exception 'You are no longer a member of this group.'; end if;
    if lock_row then select chat into document from public.group_table where id=target_id for update;
    else select chat into document from public.group_table where id=target_id; end if;
  else raise exception 'Unknown chat type.'; end if;
  if document is null then raise exception 'This chat is no longer available.'; end if;
  return document;
end;
$fn$;

create or replace function public.social_chat_event(message jsonb, viewer bigint)
returns jsonb
language sql IMMUTABLE set search_path = '' as $fn$
  select jsonb_build_object('kind',
    case when coalesce((message->>'deleted')::boolean,false) or coalesce(message->'hiddenFor','[]'::jsonb) @> to_jsonb(array[viewer])
      then 'delete' else 'message' end,
    'id',message->>'id','senderId',(message->>'senderId')::bigint,
    'text',case when coalesce((message->>'deleted')::boolean,false)
      or coalesce(message->'hiddenFor','[]'::jsonb) @> to_jsonb(array[viewer]) then '' else message->>'text' end,
    'createdAt',(message->>'createdAt')::bigint,'revision',(message->>'revision')::bigint);
$fn$;

create or replace function public.social_chat_read(thread_type text, target_id bigint, after_revision bigint DEFAULT 0)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare document jsonb; page jsonb; total bigint; cursor_value bigint;
begin
  if after_revision is null or after_revision < 0 then raise exception 'Invalid chat cursor.'; end if;
  document := public.social_chat_document(thread_type,target_id,false);
  select count(*) into total from jsonb_array_elements(document->'messages') m where (m->>'revision')::bigint > after_revision;
  select coalesce(jsonb_agg(public.social_chat_event(m,public.current_app_user_id()) order by (m->>'revision')::bigint),'[]'::jsonb),
    max((m->>'revision')::bigint) into page,cursor_value
    from (select m from jsonb_array_elements(document->'messages') m
      where (m->>'revision')::bigint > after_revision order by (m->>'revision')::bigint limit 200) batch;
  return jsonb_build_object('events',page,'cursor',coalesce(cursor_value,after_revision),'hasMore',total>200);
end;
$fn$;

create or replace function public.social_chat_send(thread_type text, target_id bigint, message_id uuid, message_text text)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id(); document jsonb; message jsonb; next_revision bigint;
begin
  if message_id is null or message_text is null or length(btrim(message_text)) not between 1 and 2000
    then raise exception 'Use 1 to 2000 characters.'; end if;
  document := public.social_chat_document(thread_type,target_id,true);
  select m into message from jsonb_array_elements(document->'messages') m where m->>'id'=message_id::text;
  if message is not null then
    if (message->>'senderId')::bigint <> actor then raise exception 'This message ID belongs to another sender.'; end if;
    -- Retrying the same request after a timeout never creates a second message.
    return public.social_chat_event(message,actor);
  end if;
  next_revision := (document->>'revision')::bigint+1;
  message := jsonb_build_object('id',message_id::text,'senderId',actor,'text',btrim(message_text),
    'createdAt',(extract(epoch from clock_timestamp())*1000)::bigint,'revision',next_revision,'deleted',false,'hiddenFor','[]'::jsonb);
  document := jsonb_build_object('revision',next_revision,'messages',(document->'messages') || jsonb_build_array(message));
  perform public.social_chat_commit(thread_type,target_id,document);
  return public.social_chat_event(message,actor);
end;
$fn$;

create or replace function public.social_create_group(group_name text, friend_ids bigint[])
returns bigint
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    created_group bigint;
begin
    if actor is null then raise exception 'Sign in to create a group.'; end if;
    if length(trim(group_name)) not between 2 and 80 then
        raise exception 'Use 2 to 80 characters for the group name.';
    end if;
    insert into public.group_table (name, "createdBy") values (trim(group_name), actor)
        returning id into created_group;
    insert into public.group_member ("groupId", "userId") values (created_group, actor);
    perform public.social_invite_group(created_group, friend_ids);
    return created_group;
end;
$fn$;

create or replace function public.social_invite_group(target_group_id bigint, friend_ids bigint[])
returns integer
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    target_id bigint;
    group_name text;
    actor_name text;
    affected integer;
    total integer := 0;
begin
    if actor is null then raise exception 'Sign in to invite friends.'; end if;
    select name into group_name from public.group_table
        where id = target_group_id and ("createdBy" = actor or public.is_group_member(id));
    if group_name is null then raise exception 'You are no longer a member of this group.'; end if;
    if coalesce(cardinality(friend_ids), 0) > 100 then raise exception 'Select up to 100 friends.'; end if;
    select name into actor_name from public.app_user where id = actor;
    for target_id in select distinct unnest(friend_ids)
    loop
        if target_id is null or target_id = actor or not exists (
            select 1 from public.user_friend where "userId" = actor and "friendId" = target_id
        ) then raise exception 'You can only invite your own friends.'; end if;
        if exists (select 1 from public.group_member
            where "groupId" = target_group_id and "userId" = target_id) then continue; end if;
        insert into public.user_notification ("userId", type, title, message, "actorId", "groupId", status)
            values (target_id, 'group_invite', 'Group invitation',
                actor_name || ' invited you to ' || group_name || '.', actor, target_group_id, 'pending')
            on conflict ("userId", "groupId")
                where type = 'group_invite' and status = 'pending' do nothing;
        get diagnostics affected = row_count;
        total := total + affected;
    end loop;
    return total;
end;
$fn$;

create or replace function public.social_leave_group(target_group_id bigint, successor_user_id bigint DEFAULT NULL::bigint, delete_empty_group boolean DEFAULT false)
returns text
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    owner_id bigint;
    other_members bigint;
begin
    if actor is null then raise exception 'Sign in to leave a group.'; end if;
    if target_group_id is null or target_group_id <= 0 then raise exception 'Invalid group.'; end if;

    -- Serialize ownership changes and departures on the group row.
    select g."createdBy" into owner_id from public.group_table g where g.id=target_group_id for update;
    if not found then raise exception 'This group is no longer available.'; end if;
    if actor <> owner_id and not exists(select 1 from public.group_member
        where "groupId"=target_group_id and "userId"=actor) then
        raise exception 'You are no longer a member of this group.';
    end if;

    if actor=owner_id then
        select count(*) into other_members from public.group_member
            where "groupId"=target_group_id and "userId"<>actor;
        if other_members=0 then
            -- A stale owner-transfer dialog must not silently become a destructive deletion.
            if not coalesce(delete_empty_group,false) then
                raise exception 'You are now the only member. Confirm Delete & leave to continue.';
            end if;
            if successor_user_id is not null then raise exception 'The selected member is no longer available.'; end if;
            delete from public.group_table where id=target_group_id;
            return 'deleted';
        end if;
        if coalesce(delete_empty_group,false) then
            raise exception 'The group has other members now. Select a new owner before leaving.';
        end if;
        if successor_user_id is null or successor_user_id=actor or not exists(
            select 1 from public.group_member where "groupId"=target_group_id and "userId"=successor_user_id
        ) then raise exception 'Select a current member as the new owner.'; end if;
        update public.group_table set "createdBy"=successor_user_id where id=target_group_id;
    elsif successor_user_id is not null or coalesce(delete_empty_group,false) then
        raise exception 'Only the current owner can transfer or delete this group.';
    end if;

    delete from public.group_member where "groupId"=target_group_id and "userId"=actor;
    update public.user_notification set status='cancelled'
        where "groupId"=target_group_id and "actorId"=actor and type='group_invite' and status='pending';
    return case when actor=owner_id then 'transferred' else 'left' end;
end;
$fn$;

create or replace function public.social_mark_notifications_read()
returns void
language sql security definer set search_path = '' as $fn$
    update public.user_notification set "isRead" = true
    where "userId" = public.current_app_user_id() and not "isRead";
$fn$;

create or replace function public.social_mark_notifications_read_scope(notice_scope text)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id();
begin
    if actor is null then raise exception 'Sign in to view notifications.'; end if;
    if notice_scope is null or notice_scope not in ('general','social') then raise exception 'Invalid notification scope.'; end if;
    update public.user_notification set "isRead"=true
    where "userId"=actor and not "isRead"
      and ((type in ('friend_request','friend_accepted','group_invite','group_accepted')) = (notice_scope='social'));
end;
$fn$;

create or replace function public.social_protect_group_owner_membership()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare owner_id bigint;
begin
    select "createdBy" into owner_id from public.group_table where id=old."groupId" for update;
    if found and owner_id=old."userId" and exists(select 1 from public.app_user where id=owner_id) then
        raise exception 'Transfer ownership before removing the group owner.';
    end if;
    return old;
end;
$fn$;

create or replace function public.social_remove_friend(target_user_id bigint)
returns void
language sql security definer set search_path = '' as $fn$
    delete from public.user_friend where
        ("userId" = public.current_app_user_id() and "friendId" = target_user_id)
        or ("friendId" = public.current_app_user_id() and "userId" = target_user_id);
$fn$;

create or replace function public.social_request_friend(target_user_id bigint)
returns bigint
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    request_id bigint;
    actor_name text;
begin
    if actor is null then raise exception 'Sign in to add a friend.'; end if;
    if actor = target_user_id then raise exception 'You cannot add yourself.'; end if;
    if not exists (select 1 from public.app_user where id = target_user_id) then
        raise exception 'This account no longer exists.';
    end if;
    perform pg_advisory_xact_lock(hashtextextended(
        'friend:' || least(actor, target_user_id) || ':' || greatest(actor, target_user_id), 0));
    if exists (select 1 from public.user_friend
        where "userId" = actor and "friendId" = target_user_id) then
        raise exception 'You are already friends.';
    end if;
    if exists (select 1 from public.user_notification where type = 'friend_request'
        and status = 'pending' and "userId" = actor and "actorId" = target_user_id) then
        raise exception 'Respond to this friend request in Notifications.';
    end if;
    select id into request_id from public.user_notification
        where type = 'friend_request' and status = 'pending'
        and "userId" = target_user_id and "actorId" = actor;
    if request_id is not null then return request_id; end if;
    select name into actor_name from public.app_user where id = actor;
    insert into public.user_notification ("userId", type, title, message, "actorId", status)
        values (target_user_id, 'friend_request', 'Friend request',
            actor_name || ' would like to add you as a friend.', actor, 'pending')
        returning id into request_id;
    return request_id;
end;
$fn$;

create or replace function public.social_respond_request(request_id bigint, accept_request boolean)
returns text
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    notice public.user_notification%rowtype;
    actor_name text;
    group_name text;
begin
    select * into notice from public.user_notification where id = request_id
        and "userId" = actor and type in ('friend_request', 'group_invite') for update;
    if not found then raise exception 'This invitation is no longer available.'; end if;
    if notice.status is distinct from 'pending' then return coalesce(notice.status, 'cancelled'); end if;
    if notice."actorId" is null or (notice.type = 'group_invite' and notice."groupId" is null) then
        update public.user_notification set status = 'cancelled', "isRead" = true where id = request_id;
        return 'cancelled';
    end if;
    if accept_request then
        if notice.type = 'friend_request' then
            insert into public.user_friend ("userId", "friendId")
                values (actor, notice."actorId"), (notice."actorId", actor) on conflict do nothing;
        else
            if not exists (select 1 from public.group_table g where g.id = notice."groupId"
                and (g."createdBy" = notice."actorId" or exists (
                    select 1 from public.group_member m where m."groupId" = g.id and m."userId" = notice."actorId")))
                or not exists (select 1 from public.user_friend f
                    where f."userId" = notice."actorId" and f."friendId" = actor)
            then
                update public.user_notification set status = 'cancelled', "isRead" = true where id = request_id;
                return 'cancelled';
            end if;
            insert into public.group_member ("groupId", "userId") values (notice."groupId", actor) on conflict do nothing;
        end if;
    end if;
    update public.user_notification set status = case when accept_request then 'accepted' else 'declined' end,
        "isRead" = true where id = request_id;
    if accept_request then
        select name into actor_name from public.app_user where id = actor;
        if notice.type = 'group_invite' then
            select name into group_name from public.group_table where id = notice."groupId";
        end if;
        insert into public.user_notification ("userId", type, title, message, "actorId", "groupId")
            values (notice."actorId", case when notice.type = 'friend_request' then 'friend_accepted' else 'group_accepted' end,
                case when notice.type = 'friend_request' then 'Friend request accepted' else 'Group invitation accepted' end,
                case when notice.type = 'friend_request' then actor_name || ' accepted your friend request.'
                    else actor_name || ' joined ' || group_name || '.' end, actor, notice."groupId");
    end if;
    return case when accept_request then 'accepted' else 'declined' end;
end;
$fn$;

create or replace function public.social_search_people(search_name text)
returns TABLE(id bigint, name text, relationship text)
language sql STABLE security definer set search_path = '' as $fn$
  select u.id,u.name,case
    when exists(select 1 from public.user_friend f where f."userId"=public.current_app_user_id() and f."friendId"=u.id) then 'friend'
    when exists(select 1 from public.user_notification n where n.type='friend_request' and n.status='pending'
      and n."actorId"=public.current_app_user_id() and n."userId"=u.id) then 'outgoing'
    when exists(select 1 from public.user_notification n where n.type='friend_request' and n.status='pending'
      and n."actorId"=u.id and n."userId"=public.current_app_user_id()) then 'incoming'
    else 'none' end
  from public.app_user u where public.current_app_user_id() is not null and u.id <> public.current_app_user_id()
    and length(btrim(search_name)) between 1 and 50 and position(lower(btrim(search_name)) in lower(u.name)) > 0
  order by lower(u.name),u.id limit 25;
$fn$;

-- Functions - Personal finance
-- --------------------------------------------------------------------------

create or replace function public.category_display_name_key(p_name text)
returns text
language sql IMMUTABLE STRICT set search_path = '' as $fn$
 select case lower(btrim(p_name))
  when '账单' then 'bills' when '帳單' then 'bills'
  when '餐饮' then 'food & dining' when '餐飲' then 'food & dining'
  when '生活' then 'lifestyle'
  when '购物' then 'shopping' when '購物' then 'shopping'
  when '交通' then 'transport'
  when '零用钱' then 'allowance' when '零用錢' then 'allowance'
  when '其他收入' then 'other income'
  when '薪水' then 'salary'
  when '其他' then 'other'
  else lower(btrim(p_name)) end;
$fn$;

create or replace function public.category_name_guard()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if tg_op='UPDATE' and new.name is not distinct from old.name and new.type=old.type
  and new."userId" is not distinct from old."userId" then return new;end if;
 new.name:=btrim(new.name);
 if new.name is null or new.name='' then raise exception 'category_name_required' using errcode='22023';end if;
 if tg_op='UPDATE' and public.category_display_name_key(new.name)=public.category_display_name_key(old.name)
  and new.type=old.type and new."userId" is not distinct from old."userId" then return new;end if;
 if new."userId" is not null then
  perform 1 from public.app_user where id=new."userId" for update;
  if not found then raise exception 'This category is unavailable to your account.' using errcode='42501';end if;
 end if;
 if exists(select 1 from public.category c where c.type=new.type and c.id is distinct from new.id
  and (c."userId" is null or c."userId"=new."userId")
  and public.category_display_name_key(c.name)=public.category_display_name_key(new.name)) then
  raise exception 'category_name_taken' using errcode='23505',constraint='category_name_per_user_type';
 end if;
 return new;
end;$fn$;

create or replace function public.contribute_to_savings_goal(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision)
returns SETOF savings_goal
language plpgsql set search_path = '' as $fn$
declare
    v_wallet public.wallet%rowtype;
    v_goal public.savings_goal%rowtype;
begin
    if public.current_app_user_id() is null or
       p_user_id is distinct from public.current_app_user_id() then
        raise exception 'Not authorized to contribute for this user.' using errcode = '42501';
    end if;
    if p_amount is null or not (p_amount > 0 and p_amount < 'Infinity'::double precision) then
        raise exception 'Enter a finite, positive contribution amount.' using errcode = '22023';
    end if;

    -- All deposit functions lock wallet before goal to use a consistent lock order.
    select * into v_wallet from public.wallet
    where id = p_wallet_id and "userId" = p_user_id for update;
    if not found then
        raise exception 'The source wallet is unavailable.' using errcode = '22023';
    end if;
    select * into v_goal from public.savings_goal
    where id = p_goal_id and "userId" = p_user_id for update;
    if not found then
        raise exception 'The savings goal is unavailable.' using errcode = '22023';
    end if;
    if v_wallet.balance + 0.000001 < p_amount then
        raise exception 'Insufficient wallet balance.' using errcode = '22023';
    end if;

    update public.wallet set balance = balance - p_amount where id = p_wallet_id;
    update public.savings_goal set "currentAmount" = "currentAmount" + p_amount where id = p_goal_id;
    insert into public.savings_contribution ("userId", "goalId", "walletId", amount, source)
    values (p_user_id, p_goal_id, p_wallet_id, p_amount, 'MANUAL');

    return query select * from public.savings_goal where id = p_goal_id;
end;
$fn$;

create or replace function public.contribute_to_savings_goal_confirmed(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision, p_continue boolean DEFAULT false)
returns SETOF savings_goal
language plpgsql set search_path = '' as $fn$
declare v_previous text:=current_setting('myexpense.savings_consent',true);
begin
 if public.current_app_user_id() is null or p_user_id is distinct from public.current_app_user_id() then
  raise exception 'Not authorized.' using errcode='42501';
 end if;
 if coalesce(p_continue,false) then
  perform set_config('myexpense.savings_consent',jsonb_build_object(
   'userId',p_user_id,'goalId',p_goal_id,'amount',round(p_amount::numeric,2))::text,true);
 end if;
 return query select * from public.contribute_to_savings_goal(p_user_id,p_goal_id,p_wallet_id,p_amount);
 perform set_config('myexpense.savings_consent',coalesce(v_previous,''),true);
exception when others then
 perform set_config('myexpense.savings_consent',coalesce(v_previous,''),true);raise;
end;$fn$;

create or replace function public.edit_transaction(p_transaction jsonb)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare v_old public.transaction_record%rowtype;v_new public.transaction_record%rowtype;
 actor bigint:=public.current_app_user_id();
begin
 select * into v_new from jsonb_populate_record(null::public.transaction_record,p_transaction);
 if actor is null or v_new."userId" is distinct from actor then
   raise exception 'Not authorized.' using errcode='42501';
 end if;
 select * into v_old from public.transaction_record where id=v_new.id and "userId"=actor for update;
 if not found then raise exception 'Transaction unavailable.' using errcode='22023';end if;
 if not(v_new.amount>0 and v_new.amount<'Infinity'::double precision) or v_new.type not in ('EXPENSE','INCOME') then
   raise exception 'Invalid transaction amount or type.' using errcode='22023';
 end if;
 perform 1 from public.wallet where id in(v_old."walletId",v_new."walletId") and "userId"=actor order by id for update;
 if not exists(select 1 from public.wallet where id=v_new."walletId" and "userId"=actor) or
   (v_new."categoryId" is not null and not exists(select 1 from public.category
      where id=v_new."categoryId" and ("userId" is null or "userId"=actor))) then
   raise exception 'Wallet or category unavailable.' using errcode='42501';
 end if;
 update public.transaction_record set amount=v_new.amount,note=v_new.note,type=v_new.type,
   "walletId"=v_new."walletId","categoryId"=v_new."categoryId",date=v_new.date
   where id=v_old.id returning * into v_new;
 update public.wallet set balance=balance+case when v_old.type='EXPENSE' then v_old.amount else -v_old.amount end where id=v_old."walletId";
 update public.wallet set balance=balance+case when v_new.type='INCOME' then v_new.amount else -v_new.amount end where id=v_new."walletId";
 return next v_new;
end;$fn$;

create or replace function public.edit_transaction_confirmed(p_transaction jsonb, p_continue boolean DEFAULT false)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare v_row public.transaction_record%rowtype;
 v_previous text:=current_setting('myexpense.expense_consent',true);
begin
 select * into v_row from jsonb_populate_record(null::public.transaction_record,p_transaction);
 if public.current_app_user_id() is null or v_row."userId" is distinct from public.current_app_user_id() then
   raise exception 'Not authorized.' using errcode='42501';
 end if;
 v_row.date:=coalesce(v_row.date,(extract(epoch from now())*1000)::bigint);
 p_transaction:=jsonb_set(p_transaction,'{date}',to_jsonb(v_row.date));
 if coalesce(p_continue,false) then
  perform set_config('myexpense.expense_consent',jsonb_build_object('operation','UPDATE',
   'userId',v_row."userId",'walletId',v_row."walletId",'categoryId',v_row."categoryId",
   'amount',v_row.amount,'date',v_row.date,'id',v_row.id)::text,true);
 end if;
 return query select * from public.edit_transaction(p_transaction);
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);
exception when others then
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);raise;
end;$fn$;

create or replace function public.finance_advance_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer)
returns SETOF recurring_bill
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();b public.recurring_bill%rowtype;
begin
 if actor is null then raise exception 'Sign in first.' using errcode='42501';end if;
 if p_next_due_date<=p_due_date or p_next_due_date<=(extract(epoch from now())*1000)::bigint then
  raise exception 'Invalid next reminder date.' using errcode='22023';
 end if;
 update public.recurring_bill set "nextDueDate"=p_next_due_date where id=p_bill_id and "userId"=actor and "isActive"
  and "nextDueDate"=p_due_date and "cycleType"=p_cycle_type and "dayOfMonth"=p_day_of_month
  and "nextDueDate"<=(extract(epoch from now())*1000)::bigint returning * into b;
 if not found then return;end if;
 insert into public.user_notification("userId",type,title,message,"eventKey","financeDetail")
 values(actor,'BILL_REMINDER',b.name,'Your bill reminder is due.','bill:'||b.id||':'||p_due_date,
  jsonb_build_object('billName',b.name,'billId',b.id,'dueDate',p_due_date))
 on conflict("userId","eventKey") where "eventKey" is not null do nothing;
 return next b;
end;$fn$;

create or replace function public.finance_budget_settings_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('myexpense:budget:'||new."userId"::text,0));
 if not(new.amount>0 and new.amount<'Infinity'::double precision) or
    not exists(select 1 from pg_catalog.pg_timezone_names where name=new."timeZoneId") then
   raise exception 'Invalid budget amount or time zone.' using errcode='22023';
 end if;
 return new;
end;$fn$;

create or replace function public.finance_check_achievements(p_transaction_id bigint DEFAULT NULL::bigint)
returns SETOF user_notification
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();at_ms bigint:=(extract(epoch from now())*1000)::bigint;
 b public.budget%rowtype;g public.savings_goal%rowtype;n public.user_notification%rowtype;
 local_start timestamp;local_end timestamp;start_ms bigint;end_ms bigint;spent numeric;category_name text;event_key text;
begin
 if actor is null then raise exception 'Sign in first.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended('finance-notices:'||actor::text,0));
 if p_transaction_id is not null then
  select date into at_ms from public.transaction_record where id=p_transaction_id and "userId"=actor;
  if not found then raise exception 'Transaction unavailable.' using errcode='42501';end if;
 end if;
 for b in select * from public.budget where "userId"=actor order by id loop
  local_start:=date_trunc(case when b."periodType"='DAILY' then 'day' else 'month' end,to_timestamp(at_ms/1000.0) at time zone b."timeZoneId");
  local_end:=local_start+case when b."periodType"='DAILY' then interval '1 day' else interval '1 month' end;
  start_ms:=greatest((extract(epoch from (local_start at time zone b."timeZoneId"))*1000)::bigint,b."startDate");
  end_ms:=(extract(epoch from (local_end at time zone b."timeZoneId"))*1000)::bigint;
  if start_ms>=end_ms then continue;end if;
  select coalesce(sum(round(amount::numeric,2)),0) into spent from public.transaction_record where "userId"=actor and type='EXPENSE'
   and date>=start_ms and date<end_ms and (b."categoryId" is null or "categoryId"=b."categoryId");
  if spent<round(b.amount::numeric,2) then continue;end if;
  select name into category_name from public.category where id=b."categoryId";
  event_key:='budget:'||b."periodType"||':'||coalesce(b."categoryId"::text,'all')||':'||start_ms;
  if exists(select 1 from public.user_notification where "userId"=actor and "eventKey"=event_key) then continue;end if;
  -- Adopt an existing legacy notice instead of announcing the same achievement again.
  select * into n from public.user_notification where "userId"=actor and type='BUDGET_REACHED' and "eventKey" is null
   and "createdAt">=start_ms and "createdAt"<end_ms and
   (b."categoryId" is null and (message ilike '%monthly%' or message ilike '%daily%') or
    b."categoryId" is not null and position(coalesce(category_name,'') in message)>0)
   order by "createdAt" desc,id desc limit 1 for update;
  if found then
   update public.user_notification set "eventKey"=event_key,"financeDetail"=jsonb_build_object(
    'periodType',b."periodType",'categoryName',category_name,'budgetId',b.id,'periodStart',start_ms,'legacy',true)
    where id=n.id;
   continue;
  end if;
  insert into public.user_notification("userId",type,title,message,"eventKey","financeDetail")
  values(actor,'BUDGET_REACHED','Budget reached','You''ve reached your '||lower(b."periodType")||' budget.',event_key,
   jsonb_build_object('periodType',b."periodType",'categoryName',category_name,'budgetId',b.id,'periodStart',start_ms))
  on conflict("userId","eventKey") where "eventKey" is not null do nothing returning * into n;
  if found then return next n;end if;
 end loop;
 for g in select * from public.savings_goal where "userId"=actor and "currentAmount">="targetAmount" and "targetAmount">0 order by id loop
  event_key:='goal:'||g.id||':'||g."notificationCycle";
  if exists(select 1 from public.user_notification where "userId"=actor and "eventKey"=event_key) then continue;end if;
  if g."notificationCycle"=0 then
   select * into n from public.user_notification where "userId"=actor and type='SAVINGS_GOAL_REACHED' and "eventKey" is null
    and message='You''ve reached your "'||g.name||'" savings goal.' order by id desc limit 1 for update;
   if found then
    update public.user_notification set "eventKey"=event_key,"financeDetail"=jsonb_build_object('goalName',g.name,'goalId',g.id,'legacy',true)
     where id=n.id;
    continue;
   end if;
  end if;
  insert into public.user_notification("userId",type,title,message,"eventKey","financeDetail")
  values(actor,'SAVINGS_GOAL_REACHED','Savings goal achieved','You''ve reached your "'||g.name||'" savings goal.',
   'goal:'||g.id||':'||g."notificationCycle",jsonb_build_object('goalName',g.name,'goalId',g.id))
  on conflict("userId","eventKey") where "eventKey" is not null do nothing returning * into n;
  if found then return next n;end if;
 end loop;
end;$fn$;

create or replace function public.finance_complete_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer)
returns SETOF recurring_bill
language sql set search_path = '' as $fn$
 update public.recurring_bill
 set "nextDueDate"=p_next_due_date,"completionLockedUntil"=p_next_due_date
 where id=p_bill_id and "userId"=public.current_app_user_id() and "isActive"
  and "nextDueDate"=p_due_date and "cycleType"=p_cycle_type and "dayOfMonth"=p_day_of_month
  and "completionLockedUntil"<=(extract(epoch from statement_timestamp())*1000)::bigint
  and p_next_due_date>greatest(p_due_date,(extract(epoch from statement_timestamp())*1000)::bigint)
 returning *;
$fn$;

create or replace function public.finance_expense_limit_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare
 b public.budget%rowtype; v_start bigint;v_end bigint;v_spent numeric;v_old numeric;
 v_local timestamp;v_next timestamp;v_unit text;
begin
 if new.type<>'EXPENSE' then return new;end if;
 if new.amount=0 and (tg_op='INSERT' or old.amount=0)
  and public.person_debt_zero_record(new."splitBill",new."userId") then return new;end if;
 if new.amount=0 and (tg_op='INSERT' or old.amount=0)
  and public.split_zero_allocation_record(new."splitBill",new."userId") then return new;end if;
 if not(new.amount>0 and new.amount<'Infinity'::double precision) or round(new.amount::numeric,2)<=0 or
    abs(new.amount-round(new.amount::numeric,2)::double precision)>0.000001 then
   raise exception 'Invalid expense amount.' using errcode='22023';
 end if;
 -- Serializes all wallets of the same account, including receipt/split/direct-table inserts.
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('myexpense:budget:'||new."userId"::text,0));
 for b in select * from public.budget where "userId"=new."userId"
     and ("categoryId" is null or "categoryId"=new."categoryId") order by id loop
   v_unit:=case when b."periodType"='DAILY' then 'day' else 'month' end;
   v_local:=pg_catalog.date_trunc(v_unit,pg_catalog.to_timestamp(new.date/1000.0) at time zone b."timeZoneId");
   v_next:=v_local+case when v_unit='day' then interval '1 day' else interval '1 month' end;
   v_start:=greatest((extract(epoch from (v_local at time zone b."timeZoneId"))*1000)::bigint,b."startDate");
   v_end:=(extract(epoch from (v_next at time zone b."timeZoneId"))*1000)::bigint;
   if new.date<v_start or new.date>=v_end then continue;end if;
   select coalesce(sum(round(t.amount::numeric,2)),0) into v_spent from public.transaction_record t
    where t."userId"=new."userId" and t.type='EXPENSE' and t.date>=v_start and t.date<v_end
     and (b."categoryId" is null or t."categoryId"=b."categoryId")
     and (tg_op='INSERT' or t.id<>new.id);
   v_old:=0;
   if tg_op='UPDATE' and old."userId"=new."userId" and old.type='EXPENSE'
     and old.date>=v_start and old.date<v_end and (b."categoryId" is null or old."categoryId"=b."categoryId") then
     v_old:=round(old.amount::numeric,2);
   end if;
   -- Existing history may be corrected or annotated; increases require this action's consent.
   if round(new.amount::numeric,2)>v_old and v_spent+round(new.amount::numeric,2)>round(b.amount::numeric,2) then
     if public.current_app_user_id() is distinct from new."userId" or
       nullif(current_setting('myexpense.expense_consent',true),'')::jsonb is distinct from
       jsonb_build_object('operation',tg_op,'userId',new."userId",'walletId',new."walletId",
        'categoryId',new."categoryId",'amount',new.amount,'date',new.date,
        'id',case when tg_op='UPDATE' then new.id else null end) then
       raise exception 'finance_budget_limit' using errcode='22023';
     end if;
   end if;
 end loop;
 return new;
end;$fn$;

create or replace function public.finance_goal_notice_cycle()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if tg_op='INSERT' then new."notificationCycle":=0;
 else new."notificationCycle":=old."notificationCycle"+case when
  new."targetAmount" is distinct from old."targetAmount" or
  (old."currentAmount">=old."targetAmount" and new."currentAmount"<new."targetAmount") then 1 else 0 end;
 end if;
 return new;
end;$fn$;

create or replace function public.finance_savings_limit_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 if not(new."targetAmount">0 and new."targetAmount"<'Infinity'::double precision) or
    not(new."currentAmount">=0 and new."currentAmount"<'Infinity'::double precision) then
   raise exception 'Invalid savings amount.' using errcode='22023';
 end if;
 if (tg_op='INSERT' or new."currentAmount">old."currentAmount") and
    abs(new."currentAmount"-round(new."currentAmount"::numeric,2)::double precision)>0.000001 then
   raise exception 'Invalid savings amount.' using errcode='22023';
 end if;
 if round(new."currentAmount"::numeric,2)>round(new."targetAmount"::numeric,2) and
    (tg_op='INSERT' or new."currentAmount">old."currentAmount" or new."targetAmount"<old."targetAmount") then
   if tg_op<>'UPDATE' or public.current_app_user_id() is distinct from new."userId" or
      new."targetAmount" is distinct from old."targetAmount" or new."currentAmount"<=old."currentAmount" or
      nullif(current_setting('myexpense.savings_consent',true),'')::jsonb is distinct from
       jsonb_build_object('userId',new."userId",'goalId',new.id,
        'amount',round((new."currentAmount"-old."currentAmount")::numeric,2)) then
     raise exception 'finance_savings_limit' using errcode='22023';
   end if;
 end if;
 return new;
end;$fn$;

create or replace function public.record_transaction(p_transaction jsonb)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare
    v_input public.transaction_record%rowtype;
    v_created public.transaction_record%rowtype;
    v_wallet public.wallet%rowtype;
    v_goal public.savings_goal%rowtype;
    v_balance double precision;
    v_remaining double precision;
    v_deposit double precision;
begin
    select * into v_input from jsonb_populate_record(null::public.transaction_record, p_transaction);
    if public.current_app_user_id() is null or
       v_input."userId" is distinct from public.current_app_user_id() then
        raise exception 'Not authorized to record this transaction.' using errcode = '42501';
    end if;
    if v_input.amount is null or not (v_input.amount > 0 and v_input.amount < 'Infinity'::double precision) then
        raise exception 'Enter a finite, positive transaction amount.' using errcode = '22023';
    end if;
    v_input.type := coalesce(v_input.type, 'EXPENSE');
    if v_input.type not in ('INCOME', 'EXPENSE') then
        raise exception 'Unsupported transaction type.' using errcode = '22023';
    end if;

    select * into v_wallet from public.wallet
    where id = v_input."walletId" and "userId" = v_input."userId" for update;
    if not found then
        raise exception 'The wallet must belong to the transaction owner.' using errcode = '22023';
    end if;
    if v_input."categoryId" is not null and not exists (
        select 1 from public.category c where c.id = v_input."categoryId"
          and (c."userId" is null or c."userId" = v_input."userId")
    ) then
        raise exception 'The category is unavailable to the transaction owner.' using errcode = '22023';
    end if;

    insert into public.transaction_record (
        "walletId", "categoryId", "userId", amount, type, note, date,
        "receiptImageUri", "groupExpenseId", "recurringBillId"
    ) values (
        v_input."walletId", v_input."categoryId", v_input."userId", v_input.amount,
        v_input.type, v_input.note,
        coalesce(v_input.date, (extract(epoch from now()) * 1000)::bigint),
        v_input."receiptImageUri", v_input."groupExpenseId", v_input."recurringBillId"
    ) returning * into v_created;

    if v_created.type = 'INCOME' then
        v_balance := v_wallet.balance + v_created.amount;
        v_remaining := v_created.amount;
        for v_goal in
            select * from public.savings_goal
            where "userId" = v_created."userId" and "autoSaveIncome" and "autoSaveAmount" > 0
            order by id for update
        loop
            v_deposit := least(v_goal."autoSaveAmount",
                greatest(v_goal."targetAmount" - v_goal."currentAmount", 0), v_remaining);
            if v_deposit > 0 then
                update public.savings_goal set "currentAmount" = "currentAmount" + v_deposit
                where id = v_goal.id;
                insert into public.savings_contribution (
                    "userId", "goalId", "walletId", "sourceTransactionId", amount, source
                ) values (
                    v_created."userId", v_goal.id, v_created."walletId", v_created.id,
                    v_deposit, 'AUTO_INCOME'
                );
                v_balance := v_balance - v_deposit;
                v_remaining := v_remaining - v_deposit;
            end if;
        end loop;
    else
        v_balance := v_wallet.balance - v_created.amount;
    end if;
    update public.wallet set balance = v_balance where id = v_wallet.id;
    return next v_created;
end;
$fn$;

create or replace function public.record_transaction_confirmed(p_transaction jsonb, p_continue boolean DEFAULT false)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare v_row public.transaction_record%rowtype;
 v_previous text:=current_setting('myexpense.expense_consent',true);
begin
 select * into v_row from jsonb_populate_record(null::public.transaction_record,p_transaction);
 if public.current_app_user_id() is null or v_row."userId" is distinct from public.current_app_user_id() then
   raise exception 'Not authorized.' using errcode='42501';
 end if;
 v_row.date:=coalesce(v_row.date,(extract(epoch from now())*1000)::bigint);
 p_transaction:=jsonb_set(p_transaction,'{date}',to_jsonb(v_row.date));
 if coalesce(p_continue,false) then
  perform set_config('myexpense.expense_consent',jsonb_build_object('operation','INSERT',
   'userId',v_row."userId",'walletId',v_row."walletId",'categoryId',v_row."categoryId",
   'amount',v_row.amount,'date',v_row.date,'id',null)::text,true);
 end if;
 return query select * from public.record_transaction(p_transaction);
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);
exception when others then
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);raise;
end;$fn$;

create or replace function public.record_transaction_using_savings(p_transaction jsonb)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare v_input public.transaction_record%rowtype;v_wallet public.wallet%rowtype;
 v_goal public.savings_goal%rowtype;v_need double precision;v_take double precision;v_total double precision:=0;
begin
 select * into v_input from jsonb_populate_record(null::public.transaction_record,p_transaction);
 if public.current_app_user_id() is null or v_input."userId" is distinct from public.current_app_user_id() then
  raise exception 'Not authorized.' using errcode='42501';
 end if;
 if v_input.type is distinct from 'EXPENSE' or not(v_input.amount>0 and v_input.amount<'Infinity'::double precision) then
  raise exception 'Invalid expense amount.' using errcode='22023';
 end if;
 select * into v_wallet from public.wallet where id=v_input."walletId" and "userId"=v_input."userId" for update;
 if not found then raise exception 'Wallet unavailable.' using errcode='22023';end if;
 v_need:=greatest(v_input.amount-v_wallet.balance,0);
 for v_goal in select * from public.savings_goal where "userId"=v_input."userId" and "currentAmount">0 order by id for update loop
  exit when v_need<=0;
  v_take:=least(v_goal."currentAmount",v_need);
  update public.savings_goal set "currentAmount"="currentAmount"-v_take where id=v_goal.id;
  v_total:=v_total+v_take;v_need:=v_need-v_take;
 end loop;
 update public.wallet set balance=balance+v_total where id=v_wallet.id;
 return query select * from public.record_transaction(p_transaction);
end;$fn$;

create or replace function public.record_transaction_using_savings_confirmed(p_transaction jsonb, p_continue boolean DEFAULT false)
returns SETOF transaction_record
language plpgsql set search_path = '' as $fn$
declare v_row public.transaction_record%rowtype;
 v_previous text:=current_setting('myexpense.expense_consent',true);
begin
 select * into v_row from jsonb_populate_record(null::public.transaction_record,p_transaction);
 if public.current_app_user_id() is null or v_row."userId" is distinct from public.current_app_user_id() then
   raise exception 'Not authorized.' using errcode='42501';
 end if;
 v_row.date:=coalesce(v_row.date,(extract(epoch from now())*1000)::bigint);
 p_transaction:=jsonb_set(p_transaction,'{date}',to_jsonb(v_row.date));
 if coalesce(p_continue,false) then
  perform set_config('myexpense.expense_consent',jsonb_build_object('operation','INSERT',
   'userId',v_row."userId",'walletId',v_row."walletId",'categoryId',v_row."categoryId",
   'amount',v_row.amount,'date',v_row.date,'id',null)::text,true);
 end if;
 return query select * from public.record_transaction_using_savings(p_transaction);
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);
exception when others then
 perform set_config('myexpense.expense_consent',coalesce(v_previous,''),true);raise;
end;$fn$;

create or replace function public.transaction_is_visible(target_transaction_id bigint)
returns boolean
language sql STABLE security definer set search_path = 'public' as $fn$
    select exists (
        select 1 from public.transaction_record
        where id = target_transaction_id
          and "userId" = public.current_app_user_id()
    );
$fn$;

create or replace function public.validate_transaction_sources()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
    -- Editing an existing personal entry must not require rejoining its old group.
    if tg_op = 'UPDATE' then
        if new."userId" is not distinct from old."userId"
           and new."groupExpenseId" is not distinct from old."groupExpenseId"
           and new."recurringBillId" is not distinct from old."recurringBillId" then
            return new;
        end if;
    end if;
    if new."recurringBillId" is not null and not exists (
        select 1 from public.recurring_bill b
        where b.id = new."recurringBillId" and b."userId" = new."userId"
    ) then
        raise exception 'The recurring bill must belong to the transaction owner.' using errcode = '23514';
    end if;
    if new."groupExpenseId" is not null and not exists (
        select 1 from public.group_expense ge
        where ge.id = new."groupExpenseId"
          and (ge."paidBy" = new."userId" or exists (
              select 1 from public.expense_share es
              where es."groupExpenseId" = ge.id and es."userId" = new."userId"
          ))
    ) then
        raise exception 'The transaction owner must participate in the shared bill.' using errcode = '23514';
    end if;
    return new;
end;
$fn$;

create or replace function public.wallet_card_name_guard()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if tg_op='UPDATE' and new.name is not distinct from old.name and new."userId"=old."userId" then return new;end if;
 new.name:=btrim(new.name);
 if new.name is null or new.name='' then raise exception 'wallet_name_required' using errcode='22023';end if;
 if tg_op='UPDATE' and lower(new.name)=lower(btrim(old.name)) and new."userId"=old."userId" then return new;end if;
 perform 1 from public.app_user where id=new."userId" for update;
 if not found then raise exception 'This card is unavailable to your account.' using errcode='42501';end if;
 if exists(select 1 from public.wallet w where w."userId"=new."userId" and w.id is distinct from new.id
  and lower(btrim(w.name))=lower(new.name)) then
  raise exception 'wallet_name_taken' using errcode='23505',constraint='wallet_card_name_per_user';
 end if;
 return new;
end;$fn$;

create or replace function public.wallet_transfer(p_from_wallet_id bigint, p_to_wallet_id bigint, p_amount_cents bigint, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();source public.wallet%rowtype;destination public.wallet%rowtype;
 notice public.user_notification%rowtype;event_key text;fingerprint text;source_cents bigint;destination_cents bigint;
begin
 if actor is null then raise exception 'wallet_transfer_sign_in' using errcode='42501';end if;
 if p_from_wallet_id is null or p_to_wallet_id is null or p_from_wallet_id=p_to_wallet_id
  or p_amount_cents is null or p_amount_cents<=0 or p_amount_cents>100000000000000 or p_request is null then
  raise exception 'wallet_transfer_invalid' using errcode='22023';end if;
 event_key:='wallet-transfer:'||p_request::text;
 fingerprint:=p_from_wallet_id::text||':'||p_to_wallet_id::text||':'||p_amount_cents::text;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(actor::text||':'||event_key,0));
 select * into notice from public.user_notification where "userId"=actor and "eventKey"=event_key;
 if found then
  if notice.type<>'WALLET_TRANSFER' or notice."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'wallet_transfer_request_changed' using errcode='40001';end if;
 else
  -- Stable lock order also protects simultaneous opposite-direction transfers.
  perform 1 from public.wallet where "userId"=actor and id in (p_from_wallet_id,p_to_wallet_id) order by id for update;
  select * into source from public.wallet where id=p_from_wallet_id and "userId"=actor;
  if not found then raise exception 'wallet_transfer_own_cards' using errcode='42501';end if;
  select * into destination from public.wallet where id=p_to_wallet_id and "userId"=actor;
  if not found then raise exception 'wallet_transfer_own_cards' using errcode='42501';end if;
  if source.balance::text in ('NaN','Infinity','-Infinity') or destination.balance::text in ('NaN','Infinity','-Infinity')
   or abs(source.balance)>1000000000000 or abs(destination.balance)>1000000000000 then
   raise exception 'wallet_transfer_invalid' using errcode='22023';end if;
  if source.balance::numeric<p_amount_cents/100.0 then
   raise exception 'wallet_transfer_insufficient' using errcode='22023';end if;
  if abs(destination.balance::numeric+p_amount_cents/100.0)>1000000000000 then
   raise exception 'wallet_transfer_invalid' using errcode='22023';end if;
  -- Opening balances converted from another currency can retain sub-cent fractions.
  -- Move whole cents while preserving those existing fractions on both cards.
  update public.wallet set balance=source.balance::numeric-p_amount_cents/100.0 where id=source.id;
  update public.wallet set balance=destination.balance::numeric+p_amount_cents/100.0 where id=destination.id;
  source_cents:=round((source.balance::numeric-p_amount_cents/100.0)*100)::bigint;
  destination_cents:=round((destination.balance::numeric+p_amount_cents/100.0)*100)::bigint;
  -- The existing notification row is the receipt/retry key, never an income or expense.
  insert into public.user_notification("userId",type,title,message,"isRead","eventKey","financeDetail")
  values(actor,'WALLET_TRANSFER','Wallet transfer',source.name||' → '||destination.name,true,event_key,
   jsonb_build_object('fingerprint',fingerprint,'fromWalletId',source.id,'toWalletId',destination.id,
    'fromWalletName',source.name,'toWalletName',destination.name,'amountCents',p_amount_cents,
    'fromBalanceCents',source_cents,'toBalanceCents',destination_cents))
  returning * into notice;
 end if;
 return jsonb_build_object('wallets',(select coalesce(jsonb_agg(to_jsonb(w) order by w."isDefault" desc,w.name,w.id),'[]')
  from public.wallet w where w."userId"=actor),'notice',to_jsonb(notice));
end;$fn$;

-- Functions - Group cards and membership
-- --------------------------------------------------------------------------

create or replace function public.group_card_privacy_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'member_card_only_shared_overview_v2';$fn$;

create or replace function public.group_card_record_view_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'viewer_scoped';$fn$;

create or replace function public.group_cards_configure(p_group_id bigint, p_member_id bigint, p_name text, p_color text, p_budget_cents bigint, p_media_path text, p_media_mime text, p_revision bigint, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();data jsonb;card jsonb;old_card jsonb;entry jsonb;owner_id bigint;scope text;fingerprint text;
 member_name text;stamp bigint:=(extract(epoch from now())*1000)::bigint;
begin
 if actor is null then raise exception 'Sign in to set your group card.' using errcode='42501';end if;
 select "groupCards","createdBy" into data,owner_id from public.group_table where id=p_group_id for update;
 if not found or not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=actor) then
  raise exception 'This group card is unavailable to your account.' using errcode='42501';end if;
 if (p_member_id is null and actor<>owner_id) or (p_member_id is not null and p_member_id<>actor) then
  raise exception 'Only change your own card. The group owner manages the overview card.' using errcode='42501';end if;
 if p_request is null or p_revision is null or p_revision<0 or p_name is null or length(btrim(p_name)) not between 1 and 60
  or p_color is null or p_color!~'^#[a-fA-F0-9]{6}$' or (p_member_id is not null and
  (p_budget_cents is null or p_budget_cents not between 0 and 100000000000000)) or (p_member_id is null and p_budget_cents is not null) then
  raise exception 'Check your card name, design and budget.';end if;
 scope:=coalesce(p_member_id::text,'group');
 if p_media_path is not null then
  if p_media_path not like 'group-card/'||p_group_id||'/'||scope||'/%' or
   p_media_path!~'^group-card/[1-9][0-9]*/(group|[1-9][0-9]*)/[a-f0-9-]+[.](png|jpg|gif|webp|bmp|heic)$' or
   p_media_mime is null or p_media_mime not in ('image/png','image/jpeg','image/gif','image/webp','image/bmp','image/heic','image/heif') or
   not exists(select 1 from storage.objects where bucket_id='app-media' and name=p_media_path) then
   raise exception 'Choose an image from this card settings.' using errcode='42501';end if;
 elsif p_media_mime is not null then raise exception 'Choose a valid card image.';end if;
 old_card:=case when p_member_id is null then data->'overview' else data->'cards'->actor::text end;
 fingerprint:=md5(jsonb_build_object('name',btrim(p_name),'color',upper(p_color),'budget',p_budget_cents,'media',p_media_path,'mime',p_media_mime)::text);
 if old_card->>'lastRequest'=p_request::text then
  if old_card->>'requestFingerprint' is distinct from fingerprint then raise exception 'This save request has different details.' using errcode='40001';end if;
  return public.group_cards_get(p_group_id);end if;
 if coalesce((old_card->>'revision')::bigint,0)<>p_revision then raise exception 'Your card changed. Reopen its settings before saving.' using errcode='40001';end if;
 card:=coalesce(old_card,'{}')||jsonb_build_object('userId',actor,'name',btrim(p_name),'color',upper(p_color),
 'budgetCents',coalesce(p_budget_cents,0),'revision',p_revision+1,'updatedAt',stamp,
 'mediaPath',p_media_path,'mediaMimeType',p_media_mime,'lastRequest',p_request,'requestFingerprint',fingerprint);
 if p_member_id is null then data:=jsonb_set(data,'{overview}',card);
 else data:=jsonb_set(data,'{cards}',coalesce(data->'cards','{}')||jsonb_build_object(actor::text,card));end if;
 select coalesce(nullif(btrim(name),''),'Member') into member_name from public.app_user where id=actor;
 entry:=jsonb_build_object('id',p_request,'userId',actor,'memberName',member_name,'cardName',btrim(p_name),
 'kind',case when p_member_id is null then 'group_design_updated' when old_card is null then 'created'
  when (old_card->>'budgetCents')::bigint<>p_budget_cents then 'budget_updated' else 'design_updated' end,
 'scope',case when p_member_id is null then 'group' else 'member' end,
 'beforeBudgetCents',coalesce((old_card->>'budgetCents')::bigint,0),'afterBudgetCents',coalesce(p_budget_cents,0),'timestamp',stamp);
 data:=jsonb_set(data,'{events}',coalesce(data->'events','[]')||jsonb_build_array(entry));
 update public.group_table set "groupCards"=data where id=p_group_id;
 return public.group_cards_get(p_group_id);
end;$fn$;

create or replace function public.group_cards_get(p_group_id bigint)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();data jsonb;cards jsonb:='[]';events jsonb:='[]';names jsonb;spending jsonb;
 group_name text;owner_id bigint;card jsonb;entry jsonb;person bigint;money_private boolean;info_private boolean;
 overview_budget bigint:=0;overview_expense bigint:=0;overview jsonb;
begin
 if actor is null or not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=actor) then
  raise exception 'This group card is unavailable to your account.' using errcode='42501';end if;
 select "groupCards",name,"createdBy" into data,group_name,owner_id from public.group_table where id=p_group_id;
 if not found then raise exception 'This group is no longer available.' using errcode='42501';end if;
 for card in select value from jsonb_each(coalesce(data->'cards','{}')) loop
  person:=(card->>'userId')::bigint;
  if not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=person) then continue;end if;
  money_private:=person<>actor and coalesce((card->>'hideMoney')::boolean,false);
  info_private:=person<>actor and coalesce((card->>'hideInformation')::boolean,false);
  overview_budget:=overview_budget+coalesce((card->>'budgetCents')::bigint,0);
  card:=card-array['lastRequest','requestFingerprint'];
  if money_private then card:=jsonb_set(card,'{budgetCents}','0');end if;
  cards:=cards||jsonb_build_array(card||jsonb_build_object('moneyHidden',money_private,'informationHidden',info_private));
 end loop;
 overview:=coalesce(data->'overview',jsonb_build_object('userId',owner_id,'name',group_name,'color','#7968F2','budgetCents',0,'revision',0));
 -- The overview is shared; legacy overview privacy flags no longer apply.
 overview:=(overview-array['lastRequest','requestFingerprint'])||jsonb_build_object('hideMoney',false,'hideInformation',false);
 select coalesce(sum(round(s."amountOwed"::numeric*100)),0)::bigint into overview_expense
 from public.expense_share s join public.group_expense e on e.id=s."groupExpenseId"
 join public.group_member m on m."groupId"=p_group_id and m."userId"=s."userId"
 where e."groupId"=p_group_id and coalesce(data->'cards','{}') ? s."userId"::text;
 for entry in select value from jsonb_array_elements(coalesce(data->'events','[]')) loop
  person:=(entry->>'userId')::bigint;
  card:=case when entry->>'scope'='group' then overview else data->'cards'->person::text end;
  info_private:=coalesce((card->>'hideInformation')::boolean,false) and actor<>case when entry->>'scope'='group' then owner_id else person end;
  if info_private then continue;end if;
  money_private:=coalesce((card->>'hideMoney')::boolean,false) and actor<>case when entry->>'scope'='group' then owner_id else person end;
  if money_private then entry:=entry||jsonb_build_object('beforeBudgetCents',0,'afterBudgetCents',0,'moneyHidden',true);end if;
  events:=events||jsonb_build_array(entry);
 end loop;
 select coalesce(jsonb_object_agg(u.id::text,coalesce(nullif(btrim(u.name),''),'Member')),'{}') into names from public.app_user u where
 exists(select 1 from public.group_member m where m."groupId"=p_group_id and m."userId"=u.id) or
 exists(select 1 from public.expense_share s join public.group_expense e on e.id=s."groupExpenseId" where e."groupId"=p_group_id and s."userId"=u.id) or
 exists(select 1 from public.group_expense e where e."groupId"=p_group_id and e."paidBy"=u.id);
 select coalesce(jsonb_object_agg(user_id::text,cents),'{}') into spending from
 (select s."userId" user_id,sum(round(s."amountOwed"::numeric*100))::bigint cents
 from public.expense_share s join public.group_expense e on e.id=s."groupExpenseId"
 where e."groupId"=p_group_id and (s."userId"=actor or not
  (coalesce((data->'cards'->s."userId"::text->>'hideMoney')::boolean,false) or coalesce((data->'cards'->s."userId"::text->>'hideInformation')::boolean,false)))
 group by s."userId") totals;
 return jsonb_build_object('groupId',p_group_id,'groupName',group_name,'ownerId',owner_id,
 'expenseCents',spending,'cards',cards,'events',events,'names',names,'overview',overview,
 'overviewMoneyHidden',false,'overviewInformationHidden',false,
 'overviewBudgetCents',overview_budget,'overviewExpenseCents',overview_expense,
 'hiddenViews',(select coalesce(jsonb_object_agg(key,value),'{}') from jsonb_each(coalesce(data->'hiddenViews'->actor::text,'{}'))
 where key='member:'||actor::text or key='group' and actor=owner_id));
end;$fn$;

create or replace function public.group_cards_hide_record(p_group_id bigint, p_member_id bigint, p_kind text, p_record_id text)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();data jsonb;scope text;views jsonb;own_views jsonb;view_data jsonb;ids jsonb;field text;owner_id bigint;
begin
 if actor is null then raise exception 'Sign in to manage this list.' using errcode='42501';end if;
 select "groupCards","createdBy" into data,owner_id from public.group_table where id=p_group_id for update;
 if not found or not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=actor) then
  raise exception 'This group card is unavailable to your account.' using errcode='42501';end if;
 if (p_member_id is null and actor<>owner_id) or (p_member_id is not null and p_member_id<>actor) then
  raise exception 'Only delete records from your own member card. Only the group owner can delete overview records.' using errcode='42501';end if;
 if p_kind is null or p_kind not in ('expense','activity') or p_record_id is null or length(p_record_id) not between 1 and 64
  or (p_member_id is not null and p_member_id<=0) then
  raise exception 'Choose an expense or activity from this list.' using errcode='42501';end if;
 if p_kind='expense' then
  if p_record_id!~'^[1-9][0-9]{0,18}$' then raise exception 'This expense is unavailable.' using errcode='42501';end if;
  if not exists(select 1 from public.group_expense e where e.id=p_record_id::bigint and e."groupId"=p_group_id
   and (p_member_id is null or exists(select 1 from public.expense_share s where s."groupExpenseId"=e.id and s."userId"=p_member_id and s."amountOwed">0))) then
   raise exception 'This expense is unavailable in this list.' using errcode='42501';end if;
  field:='expenses';
 else
  if not exists(select 1 from jsonb_array_elements(coalesce(data->'events','[]'::jsonb)) e
   where e->>'id'=p_record_id and (p_member_id is null or (e->>'userId')::bigint=p_member_id and coalesce(e->>'scope','member')='member')) then
   raise exception 'This activity is unavailable in this list.' using errcode='42501';end if;
  field:='activity';
 end if;
 scope:=case when p_member_id is null then 'group' else 'member:'||p_member_id::text end;
 views:=coalesce(data->'hiddenViews','{}'::jsonb);
 own_views:=coalesce(views->actor::text,'{}'::jsonb);
 view_data:=coalesce(own_views->scope,'{"expenses":[],"activity":[]}'::jsonb);
 ids:=coalesce(view_data->field,'[]'::jsonb);
 if not ids @> jsonb_build_array(p_record_id) then
  view_data:=jsonb_set(view_data,array[field],ids||jsonb_build_array(p_record_id));
  own_views:=jsonb_set(own_views,array[scope],view_data);
  views:=jsonb_set(views,array[actor::text],own_views);
  update public.group_table set "groupCards"=jsonb_set(data,'{hiddenViews}',views) where id=p_group_id;
 end if;
 return public.group_cards_get(p_group_id);
end;$fn$;

create or replace function public.group_cards_protect()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if current_user in ('authenticated','anon') then
  if tg_op='INSERT' then
   if new."groupCards" is distinct from '{"cards":{},"events":[]}'::jsonb then
    raise exception 'Create your own group card through its settings.' using errcode='42501';end if;
  elsif new."groupCards" is distinct from old."groupCards" then
   raise exception 'Only update your own group card through its settings.' using errcode='42501';
  end if;
 end if;
 return new;
end;$fn$;

create or replace function public.group_cards_save(p_group_id bigint, p_name text, p_color text, p_budget_cents bigint, p_revision bigint, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();card jsonb;
begin
 select "groupCards"->'cards'->actor::text into card from public.group_table where id=p_group_id;
 return public.group_cards_configure(p_group_id,actor,p_name,p_color,p_budget_cents,card->>'mediaPath',card->>'mediaMimeType',p_revision,p_request);
end;$fn$;

create or replace function public.group_cards_set_privacy(p_group_id bigint, p_member_id bigint, p_hide_money boolean, p_hide_information boolean, p_revision bigint, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();data jsonb;card jsonb;fingerprint text;
begin
 select "groupCards" into data from public.group_table where id=p_group_id for update;
 if actor is null or not found or not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=actor) or
  p_member_id is distinct from actor then
  raise exception 'Only change privacy for your own member card.' using errcode='42501';end if;
 if p_hide_money is null or p_hide_information is null or p_request is null or p_revision is null then raise exception 'Check the privacy settings.';end if;
 card:=data->'cards'->actor::text;
 if card is null then raise exception 'Add your group card first.';end if;
 fingerprint:=md5(jsonb_build_object('hideMoney',p_hide_money,'hideInformation',p_hide_information)::text);
 if card->>'lastRequest'=p_request::text then
  if card->>'requestFingerprint' is distinct from fingerprint then raise exception 'This save request has different details.' using errcode='40001';end if;
  return public.group_cards_get(p_group_id);end if;
 if coalesce((card->>'revision')::bigint,0)<>p_revision then raise exception 'Your card changed. Reopen its settings before saving.' using errcode='40001';end if;
 card:=card||jsonb_build_object('hideMoney',p_hide_money,'hideInformation',p_hide_information,'revision',p_revision+1,
  'updatedAt',(extract(epoch from now())*1000)::bigint,'lastRequest',p_request,'requestFingerprint',fingerprint);
 data:=jsonb_set(data,'{cards}',coalesce(data->'cards','{}')||jsonb_build_object(actor::text,card));
 update public.group_table set "groupCards"=data where id=p_group_id;
 return public.group_cards_get(p_group_id);
end;$fn$;

create or replace function public.group_has_open_split(p_group_id bigint)
returns boolean
language sql security definer set search_path = '' as $fn$
 select exists(select 1 from public.user_notification n where n.type='bill_session'
  and n."groupId"=p_group_id and n."splitSession"->>'status'='open');
$fn$;

create or replace function public.group_member_balance_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 -- Card edits use this same group lock; recheck the balance at the actual removal.
 perform 1 from public.group_table where id=old."groupId" for update;
 -- Group deletion cascades, account cleanup and self-departures keep their existing rules.
 if found and actor is not null and old."userId"<>actor
  and public.group_member_has_balance(old."groupId",old."userId") then
  raise exception 'group_member_has_balance' using errcode='23514';end if;
 return old;
end;$fn$;

create or replace function public.group_member_has_balance(p_group_id bigint, p_user_id bigint)
returns boolean
language sql security definer set search_path = '' as $fn$
 select coalesce((g."groupCards"->'cards'->p_user_id::text->>'budgetCents')::bigint,0)::numeric
  <> coalesce((select sum(round(s."amountOwed"::numeric*100))
   from public.expense_share s join public.group_expense e on e.id=s."groupExpenseId"
   where e."groupId"=g.id and s."userId"=p_user_id),0)
 from public.group_table g where g.id=p_group_id;
$fn$;

create or replace function public.group_member_removal_blocked(p_group_id bigint, p_user_id bigint)
returns boolean
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 if actor is null or p_user_id=actor or not exists(
  select 1 from public.group_table g join public.group_member m on m."groupId"=g.id
  where g.id=p_group_id and g."createdBy"=actor and m."userId"=p_user_id) then
  raise exception 'This member is unavailable for removal.' using errcode='42501';end if;
 return coalesce(public.group_member_has_balance(p_group_id,p_user_id),true);
end;$fn$;

create or replace function public.group_removal_blocked(p_group_id bigint)
returns boolean
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 if actor is null or not exists(select 1 from public.group_table g where g.id=p_group_id
  and (g."createdBy"=actor or exists(select 1 from public.group_member m where m."groupId"=g.id and m."userId"=actor))) then
  raise exception 'This group is unavailable to your account.' using errcode='42501';end if;
 return public.group_has_open_split(p_group_id);
end;$fn$;

create or replace function public.group_split_departure_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 -- A self-departure is blocked; group/account cascades retain their normal cleanup.
 if old."userId"=public.current_app_user_id() then
  perform 1 from public.group_table where id=old."groupId" for update;
  if found and public.group_has_open_split(old."groupId") then
   raise exception 'group_split_in_progress' using errcode='23514';end if;
 end if;
 return old;
end;$fn$;

create or replace function public.group_split_lifecycle_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 if tg_op='UPDATE' then
  if new."createdBy" is not distinct from old."createdBy" then return new;end if;
 end if;
 if public.group_has_open_split(old.id) then
  raise exception 'group_split_in_progress' using errcode='23514';end if;
 if tg_op='DELETE' then return old;end if;
 return new;
end;$fn$;

create or replace function public.group_split_publish_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 if new.type='bill_session' then
  if new."groupId" is not null and new."splitSession"->>'status'='open' then
   perform 1 from public.group_table where id=new."groupId" for update;
   if not found or not exists(select 1 from public.group_member
    where "groupId"=new."groupId" and "userId"=new."actorId") then
    raise exception 'This group is no longer available for the split.' using errcode='42501';end if;
  end if;
 end if;
 return new;
end;$fn$;

-- Functions - Loans and settlements
-- --------------------------------------------------------------------------

create or replace function public.person_debt_archive_account(actor bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare r record;peer bigint;doc jsonb;field text;
begin
 perform public.person_debt_require_settled(actor);
 for r in select id,"userId","actorId","financeDetail" from public.user_notification where type='DEBT_LOAN'
  and ("userId"=actor or "actorId"=actor) order by id for update loop
  peer:=case when r."userId"=actor then r."actorId" else r."userId" end;
  if peer is null or peer=actor then continue;end if;
  doc:=r."financeDetail";
  if doc->'lender'->>'userId'=actor::text then doc:=doc-array['sourceWalletId','sourceWalletName'];end if;
  foreach field in array array['lender','borrower'] loop
   if doc->field->>'userId'=actor::text then
    doc:=jsonb_set(doc,array[field],jsonb_build_object('id','deleted:'||actor,'name','Deleted user','userId',null));
   end if;
  end loop;
  update public.user_notification set "userId"=peer,"actorId"=null,"financeDetail"=doc where id=r.id;
 end loop;
end;$fn$;

create or replace function public.person_debt_journal_guard()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if current_user not in('authenticated','anon') then
  if tg_op='DELETE' then return old;else return new;end if;
 end if;
 if tg_op='DELETE' and old.type in('DEBT_LOAN','DEBT_RECEIPT') then return null;end if;
 if tg_op='DELETE' and old.type='DEBT_NOTICE' then return old;end if;
 if (tg_op<>'INSERT' and old.type in('DEBT_LOAN','DEBT_RECEIPT','DEBT_NOTICE')) or
    (tg_op<>'DELETE' and new.type in('DEBT_LOAN','DEBT_RECEIPT','DEBT_NOTICE')) then
  if tg_op='UPDATE' and (to_jsonb(new)-array['isRead','isDismissed'])=(to_jsonb(old)-array['isRead','isDismissed']) then return new;end if;
  raise exception 'Use the personal loan actions to change this journal.' using errcode='42501';
 end if;
 if tg_op='DELETE' then return old;else return new;end if;
end;$fn$;

create or replace function public.person_debt_lend(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_given_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_cost_cents bigint DEFAULT NULL::bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();quote jsonb;person jsonb;lender jsonb;peer_id bigint;
 receipt_cents bigint;base_cents bigint;funded_receipt bigint;funded_base bigint;principal_receipt bigint;principal bigint;change_cents bigint;
 stamp bigint:=(extract(epoch from now())*1000)::bigint;fingerprint text;previous public.user_notification%rowtype;
 r record;left_cents bigint;offset_cents bigint:=0;take_cents bigint;event jsonb;payload jsonb;pair text;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if p_request is null or p_given_cents is null or p_given_cents not between 1 and 100000000000000
  or (p_cost_cents is not null and p_cost_cents not between 1 and 100000000000000) then
  raise exception 'debt_amount' using errcode='22023';end if;
 fingerprint:=md5(jsonb_build_array('LEND',p_owner_id,p_bill_id,p_person,p_wallet_id,p_given_cents,p_remaining_cents,p_basis)::text
  ||case when p_cost_cents is null then '' else '|cost:'||p_cost_cents::text end);
 perform pg_advisory_xact_lock(hashtextextended('debt-request:'||actor||':'||p_request,0));
 select * into previous from public.user_notification where "userId"=actor and "eventKey"='debt-op:'||p_request;
 if found then
  if previous.type<>'DEBT_RECEIPT' or previous."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'debt_request_changed' using errcode='40001';end if;
  return public.person_debt_result(actor,(previous."financeDetail"->>'amountCents')::bigint,
   coalesce((previous."financeDetail"->>'changeReceiptCents')::bigint,0));
 end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 quote:=public.person_debt_quote_core(p_owner_id,p_bill_id,p_person,actor);
 if p_basis is distinct from quote->'basis' or p_remaining_cents is distinct from (quote->>'remainingBaseCents')::bigint then
  raise exception 'debt_changed' using errcode='40001';end if;
 person:=quote->'person';peer_id:=(person->>'userId')::bigint;
 if p_person !~ '^(user:[1-9][0-9]*|guest:[A-Za-z0-9-]+)$' then raise exception 'debt_access' using errcode='42501';end if;
 pair:=case when peer_id is null then actor||':'||p_person else least(actor,peer_id)||':'||greatest(actor,peer_id) end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 receipt_cents:=(quote->>'remainingReceiptCents')::bigint;base_cents:=(quote->>'remainingBaseCents')::bigint;
 if receipt_cents<=0 or base_cents<=0 then raise exception 'debt_already_funded' using errcode='22023';end if;
 if p_cost_cents>receipt_cents then raise exception 'debt_amount' using errcode='22023';end if;
 principal_receipt:=least(p_given_cents,coalesce(p_cost_cents,receipt_cents));change_cents:=p_given_cents-principal_receipt;
 funded_receipt:=(quote->>'shareReceiptCents')::bigint-receipt_cents;
 funded_base:=(quote->>'shareBaseCents')::bigint-base_cents;
 principal:=round((quote->>'shareBaseCents')::numeric*(funded_receipt+principal_receipt)/(quote->>'shareReceiptCents')::numeric)::bigint-funded_base;
 if principal not between 1 and base_cents then raise exception 'debt_amount' using errcode='22023';end if;
 perform public.person_debt_move_cash(actor,p_wallet_id,peer_id,principal,false);
 select jsonb_build_object('id','user:'||actor,'name',name,'userId',id) into lender from public.app_user where id=actor;
 -- Opposite loans cancel in oldest-first order. The cash movement still records the actual new loan.
 left_cents:=principal;
 for r in select id,"financeDetail" doc from public.user_notification where type='DEBT_LOAN'
  and "financeDetail"->'lender'->>'id'=p_person and "financeDetail"->'borrower'->>'id'='user:'||actor
  and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update loop
  exit when left_cents=0;
  take_cents:=least(left_cents,(r.doc->>'remainingCents')::bigint);
  event:=jsonb_build_object('id',p_request,'kind','OFFSET','cents',take_cents,'actorId',actor,'timestamp',stamp);
  update public.user_notification set "financeDetail"=r.doc||jsonb_build_object(
   'remainingCents',(r.doc->>'remainingCents')::bigint-take_cents,
   'offsetCents',coalesce((r.doc->>'offsetCents')::bigint,0)+take_cents,'updatedAt',stamp,
   'events',coalesce(r.doc->'events','[]')||jsonb_build_array(event)) where id=r.id;
  left_cents:=left_cents-take_cents;offset_cents:=offset_cents+take_cents;
 end loop;
 payload:=jsonb_build_object('id',p_request,'lender',lender,'borrower',person,'principalCents',principal,
  'sourceWalletId',p_wallet_id,'sourceWalletName',(select name from public.wallet where id=p_wallet_id),
  'costReceiptCents',coalesce(p_cost_cents,receipt_cents),
  'remainingCents',left_cents,'offsetCents',offset_cents,'repaidCents',0,
  'ownerId',p_owner_id,'billId',p_bill_id,'merchant',quote->>'merchant','currency',quote->>'currency',
  'givenReceiptCents',p_given_cents,'principalReceiptCents',principal_receipt,'changeReceiptCents',change_cents,
  'createdAt',stamp,'updatedAt',stamp,'events',jsonb_build_array(jsonb_build_object(
   'id',p_request,'kind','LEND','cents',principal,'actorId',actor,'timestamp',stamp)));
 insert into public.user_notification("userId","actorId",type,title,message,"billId","isRead","isDismissed","eventKey","financeDetail")
 values(actor,peer_id,'DEBT_LOAN','Owed',person->>'name',p_bill_id,true,true,'debt-loan:'||actor||':'||p_request,payload);
 insert into public.user_notification("userId",type,title,message,"isRead","isDismissed","eventKey","financeDetail")
 values(actor,'DEBT_RECEIPT','Loan recorded','',true,true,'debt-op:'||p_request,
  jsonb_build_object('fingerprint',fingerprint,'kind','LEND','amountCents',principal,'changeReceiptCents',change_cents));
 if peer_id is not null then
  insert into public.user_notification("userId","actorId",type,title,message,"eventKey","financeDetail")
  values(peer_id,actor,'DEBT_NOTICE','Loan received','A personal loan was added to your default wallet.',
   'debt-notice:'||actor||':'||p_request,jsonb_build_object('kind','LEND','amountCents',principal,'personName',lender->>'name'));
 end if;
 return public.person_debt_result(actor,principal,change_cents);
end;$fn$;

create or replace function public.person_debt_list()
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 return public.person_debt_private_list(actor);
end;$fn$;

create or replace function public.person_debt_move_cash(actor bigint, wallet_id bigint, peer_id bigint, cents bigint, receive_cash boolean)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare own public.wallet%rowtype;peer public.wallet%rowtype;destination bigint;
begin
 if cents is null or cents not between 1 and 100000000000000 then raise exception 'debt_amount' using errcode='22023';end if;
 -- Serialize both directions and account deletion without exposing another person's wallets.
 perform 1 from public.app_user where id in(actor,peer_id) order by id for update;
 if not receive_cash and peer_id is not null then
  select id into destination from public.wallet where "userId"=peer_id order by "isDefault" desc,id limit 1;
  if destination is null then raise exception 'debt_wallet: recipient needs a personal wallet' using errcode='22023';end if;
 end if;
 perform 1 from public.wallet where id in(wallet_id,destination) order by id for update;
 select * into own from public.wallet where id=wallet_id and "userId"=actor;
 if not found then raise exception 'debt_wallet' using errcode='42501';end if;
 if own.balance::text in('NaN','Infinity','-Infinity') or abs(own.balance)>1000000000000 then
  raise exception 'debt_amount' using errcode='22023';end if;
 if not receive_cash and own.balance::numeric<cents/100.0 then raise exception 'debt_insufficient' using errcode='22023';end if;
 if receive_cash and abs(own.balance::numeric+cents/100.0)>1000000000000 then raise exception 'debt_amount' using errcode='22023';end if;
 if destination is not null then
  select * into peer from public.wallet where id=destination and "userId"=peer_id;
  if not found then raise exception 'debt_wallet' using errcode='42501';end if;
  if peer.balance::text in('NaN','Infinity','-Infinity') or abs(peer.balance::numeric+cents/100.0)>1000000000000 then
   raise exception 'debt_amount' using errcode='22023';end if;
  update public.wallet set balance=peer.balance::numeric+cents/100.0 where id=destination;
 end if;
 update public.wallet set balance=own.balance::numeric+case when receive_cash then cents/100.0 else -cents/100.0 end where id=own.id;
end;$fn$;

create or replace function public.person_debt_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'personal_loans_bilateral_v1';$fn$;

create or replace function public.person_debt_private_list(actor bigint)
returns jsonb
language sql STABLE security definer set search_path = '' as $fn$
 select coalesce(jsonb_agg(case when n."financeDetail"->'lender'->>'userId'=actor::text then n."financeDetail"
  else n."financeDetail"-array['sourceWalletId','sourceWalletName'] end order by n."createdAt" desc,n.id desc),'[]')
 from public.user_notification n where n.type='DEBT_LOAN' and
 (n."userId"=actor or n."actorId"=actor);
$fn$;

create or replace function public.person_debt_quote(p_owner_id bigint, p_bill_id text, p_person text)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 return public.person_debt_quote_core(p_owner_id,p_bill_id,p_person,actor);
end;$fn$;

create or replace function public.person_debt_quote_core(p_owner_id bigint, p_bill_id text, p_person text, actor bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;doc jsonb;person jsonb;share jsonb;
 receipt_cents bigint;base_cents bigint;funded bigint;funded_receipt bigint;
begin
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id;
 if not found or not public.split_session_access(n,actor,false) or n."splitSession"->>'status' not in('open','saved')
  or not(coalesce(n."splitSession"->'joined','[]')?actor::text) then
  raise exception 'debt_access' using errcode='42501';end if;
 doc:=public.split_recent_document(n);
 select value into person from jsonb_array_elements(doc->'people') where value->>'id'=p_person;
 if person is null or p_person='user:'||actor or not exists(
  select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||actor) then
  raise exception 'debt_access' using errcode='42501';end if;
 select value into share from jsonb_array_elements(public.split_bill_quote(doc)) where value->>'personId'=p_person;
 receipt_cents:=(share->>'totalCents')::bigint;base_cents:=(share->>'baseCents')::bigint;
 if receipt_cents is null or receipt_cents<=0 or base_cents<=0 then raise exception 'debt_amount' using errcode='22023';end if;
 select coalesce(sum(("financeDetail"->>'principalCents')::bigint),0) into funded
 from public.user_notification where type='DEBT_LOAN' and "financeDetail"->>'ownerId'=p_owner_id::text
 and "financeDetail"->>'billId'=p_bill_id and "financeDetail"->'borrower'->>'id'=p_person
 and "financeDetail"->>'recordOnly' is distinct from 'true';
 funded:=least(funded,base_cents);
 funded_receipt:=least(receipt_cents,round(receipt_cents::numeric*funded/base_cents)::bigint);
 return jsonb_build_object('ownerId',p_owner_id,'billId',p_bill_id,'person',person,
  'currency',doc->'receipt'->>'currency','merchant',doc->'receipt'->>'merchant',
  'shareReceiptCents',receipt_cents,'shareBaseCents',base_cents,
  'remainingReceiptCents',receipt_cents-funded_receipt,'remainingBaseCents',base_cents-funded,
  'basis',public.split_session_card_basis(doc));
end;$fn$;

create or replace function public.person_debt_require_settled(actor bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
begin
 if exists(select 1 from public.user_notification where type='DEBT_LOAN' and ("userId"=actor or "actorId"=actor)
  and ("financeDetail"->>'remainingCents')::bigint>0) then
  raise exception 'debt_account_outstanding' using errcode='23514';end if;
end;$fn$;

create or replace function public.person_debt_result(actor bigint, principal bigint DEFAULT 0, change_cents bigint DEFAULT 0)
returns jsonb
language sql STABLE security definer set search_path = '' as $fn$
 select jsonb_build_object('loans',public.person_debt_private_list(actor),
 'wallets',(select coalesce(jsonb_agg(to_jsonb(w) order by w."isDefault" desc,w.name,w.id),'[]') from public.wallet w where w."userId"=actor),
 'principalCents',principal,'changeReceiptCents',change_cents);
$fn$;

create or replace function public.person_debt_settle(p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();own_key text;peer_id bigint;total bigint;cents bigint;left_cents bigint;
 fingerprint text;previous public.user_notification%rowtype;r record;take_cents bigint;stamp bigint:=(extract(epoch from now())*1000)::bigint;pair text;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if p_request is null or p_kind is null or p_kind not in('REPAY','RECEIVE') or p_expected_cents is null
  or p_expected_cents<=0 or p_amount_cents is null or p_amount_cents not between 1 and 100000000000000
  or p_person is null or p_person='user:'||actor or p_person!~'^(user:[1-9][0-9]*|guest:[A-Za-z0-9-]+)$' then
  raise exception 'debt_amount' using errcode='22023';end if;
 fingerprint:=md5(jsonb_build_array(p_kind,p_person,p_wallet_id,p_amount_cents,p_expected_cents,p_full)::text);
 perform pg_advisory_xact_lock(hashtextextended('debt-request:'||actor||':'||p_request,0));
 select * into previous from public.user_notification where "userId"=actor and "eventKey"='debt-op:'||p_request;
 if found then
  if previous.type<>'DEBT_RECEIPT' or previous."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'debt_request_changed' using errcode='40001';end if;
  return public.person_debt_result(actor,(previous."financeDetail"->>'amountCents')::bigint,0);
 end if;
 own_key:='user:'||actor;
 peer_id:=case when p_person like 'user:%' then split_part(p_person,':',2)::bigint else null end;
 pair:=case when peer_id is null then actor||':'||p_person else least(actor,peer_id)||':'||greatest(actor,peer_id) end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 select coalesce(sum(("financeDetail"->>'remainingCents')::bigint),0) into total from public.user_notification
 where type='DEBT_LOAN' and "financeDetail"->'lender'->>'id'=case when p_kind='RECEIVE' then own_key else p_person end
 and "financeDetail"->'borrower'->>'id'=case when p_kind='RECEIVE' then p_person else own_key end
 and (p_wallet_id is null or "financeDetail"->>'recordOnly' is distinct from 'true');
 if total=0 then raise exception 'debt_settled' using errcode='22023';end if;
 if total<>p_expected_cents then raise exception 'debt_changed' using errcode='40001';end if;
 cents:=case when coalesce(p_full,false) then total else p_amount_cents end;
 if cents<=0 or cents>total then raise exception 'debt_amount' using errcode='22023';end if;
 -- The current app records repayments made outside the wallet ledger.
 if p_wallet_id is not null then
  perform public.person_debt_move_cash(actor,p_wallet_id,peer_id,cents,p_kind='RECEIVE');
 end if;
 left_cents:=cents;
 for r in select id,"financeDetail" doc from public.user_notification where type='DEBT_LOAN'
  and "financeDetail"->'lender'->>'id'=case when p_kind='RECEIVE' then own_key else p_person end
  and "financeDetail"->'borrower'->>'id'=case when p_kind='RECEIVE' then p_person else own_key end
  and (p_wallet_id is null or "financeDetail"->>'recordOnly' is distinct from 'true')
  and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update loop
  exit when left_cents=0;take_cents:=least(left_cents,(r.doc->>'remainingCents')::bigint);
  update public.user_notification set "financeDetail"=r.doc||jsonb_build_object(
   'remainingCents',(r.doc->>'remainingCents')::bigint-take_cents,
   'repaidCents',coalesce((r.doc->>'repaidCents')::bigint,0)+take_cents,'updatedAt',stamp,
   'events',coalesce(r.doc->'events','[]')||jsonb_build_array(jsonb_build_object(
    'id',p_request,'kind',p_kind,'cents',take_cents,'actorId',actor,'timestamp',stamp))) where id=r.id;
  left_cents:=left_cents-take_cents;
 end loop;
 insert into public.user_notification("userId",type,title,message,"isRead","isDismissed","eventKey","financeDetail")
 values(actor,'DEBT_RECEIPT','Repayment recorded','',true,true,'debt-op:'||p_request,
  jsonb_build_object('fingerprint',fingerprint,'kind',p_kind,'amountCents',cents));
 if peer_id is not null then
  insert into public.user_notification("userId","actorId",type,title,message,"eventKey","financeDetail")
  values(peer_id,actor,'DEBT_NOTICE','Repayment recorded','Your personal debt balance was updated.',
   'debt-notice:'||actor||':'||p_request,jsonb_build_object('kind',p_kind,'amountCents',cents,
   'personName',(select name from public.app_user where id=actor)));
 end if;
 return public.person_debt_result(actor,cents,0);
end;$fn$;

create or replace function public.person_debt_snapshot()
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 return public.person_debt_result(actor);
end;$fn$;

create or replace function public.person_debt_wallet_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
begin
 if exists(select 1 from public.app_user where id=old."userId") and old.balance<>0 then
  raise exception 'wallet_balance_nonzero' using errcode='23514';end if;
 return old;
end;$fn$;

create or replace function public.person_debt_zero_record(doc jsonb, person bigint)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;cents bigint;
begin
 if coalesce(doc->>'allocationMode','DEFAULT')<>'DEFAULT'
  or not(coalesce(doc->'paidPeople','[]')?('user:'||person))
  or not exists(select 1 from public.user_notification where type='DEBT_LOAN'
   and "financeDetail"->>'ownerId'=doc->'receipt'->>'userId' and "financeDetail"->>'billId'=doc->>'id') then return false;end if;
 select * into n from public.user_notification where type='bill_session'
  and "actorId"=(doc->'receipt'->>'userId')::bigint and "billId"=doc->>'id';
 if not found or n."splitSession"->>'status' not in('open','saved')
  or not(coalesce(n."splitSession"->'joined','[]')?person::text)
  or public.split_session_card_basis(doc) is distinct from public.split_session_card_basis(n."splitSession"->'document') then return false;end if;
 select (value->>'baseCents')::bigint into cents from jsonb_array_elements(public.split_bill_quote(doc))
  where value->>'personId'='user:'||person;
 return coalesce(cents=0,false);
exception when others then return false;
end;$fn$;

create or replace function public.split_debt_fund(p_owner_id bigint, p_bill_id text, p_person text, p_kind text, p_wallet_id bigint, p_given_cents bigint, p_cost_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_items jsonb)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();quote jsonb;person jsonb;self_person jsonb;lender jsonb;borrower jsonb;peer_id bigint;
 funded_receipt bigint;funded_base bigint;principal_receipt bigint;principal bigint;change_cents bigint;capacity bigint;
 stamp bigint:=(extract(epoch from now())*1000)::bigint;fingerprint text;previous public.user_notification%rowtype;
 r record;left_cents bigint;offset_cents bigint:=0;take_cents bigint;event jsonb;payload jsonb;pair text;item jsonb;
 details jsonb:='[]';left_receipt bigint;peer_notice bigint;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if p_request is null or p_kind is null or p_kind not in('LEND','GUEST_BORROW') or p_given_cents is null
  or p_given_cents not between 1 and 100000000000000 or p_cost_cents is null
  or p_cost_cents not between 1 and 100000000000000 then raise exception 'debt_amount' using errcode='22023';end if;
 if jsonb_typeof(p_items) is distinct from 'array' then raise exception 'debt_items' using errcode='22023';end if;
 if jsonb_array_length(p_items) not between 1 and 200 or exists(select 1 from jsonb_array_elements_text(p_items) v where v!~'^[0-9]{1,3}$')
  or (select count(distinct v) from jsonb_array_elements_text(p_items) v)<>jsonb_array_length(p_items) then
  raise exception 'debt_items' using errcode='22023';end if;
 fingerprint:=md5(jsonb_build_array('ITEM_LOAN',p_owner_id,p_bill_id,p_person,p_kind,p_wallet_id,p_given_cents,p_cost_cents,p_remaining_cents,p_basis,p_items)::text);
 perform pg_advisory_xact_lock(hashtextextended('debt-request:'||actor||':'||p_request,0));
 select * into previous from public.user_notification where "userId"=actor and "eventKey"='debt-op:'||p_request;
 if found then
  if previous.type<>'DEBT_RECEIPT' or previous."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'debt_request_changed' using errcode='40001';end if;
  return public.person_debt_result(actor,(previous."financeDetail"->>'amountCents')::bigint,
   coalesce((previous."financeDetail"->>'changeReceiptCents')::bigint,0));
 end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 quote:=public.split_debt_quote_core(p_owner_id,p_bill_id,p_person,p_kind,actor);
 if p_basis is distinct from quote->'basis' or p_remaining_cents is distinct from (quote->>'remainingBaseCents')::bigint then
  raise exception 'debt_changed' using errcode='40001';end if;
 if (quote->>'remainingReceiptCents')::bigint<=0 or (quote->>'remainingBaseCents')::bigint<=0 then
  raise exception 'debt_already_funded' using errcode='22023';end if;
 if exists(select 1 from jsonb_array_elements_text(p_items) chosen where not exists(
  select 1 from jsonb_array_elements(quote->'items') i where i->>'itemIndex'=chosen and (i->>'remainingCents')::bigint>0)) then
  raise exception 'debt_items' using errcode='22023';end if;
 select least(sum((i->>'remainingCents')::bigint),(quote->>'remainingReceiptCents')::bigint) into capacity
  from jsonb_array_elements(quote->'items') i where p_items@>jsonb_build_array((i->>'itemIndex')::integer);
 if p_cost_cents>capacity then raise exception 'debt_items' using errcode='22023';end if;
 principal_receipt:=least(p_given_cents,p_cost_cents);change_cents:=p_given_cents-principal_receipt;
 funded_receipt:=(quote->>'shareReceiptCents')::bigint-(quote->>'remainingReceiptCents')::bigint;
 funded_base:=(quote->>'shareBaseCents')::bigint-(quote->>'remainingBaseCents')::bigint;
 principal:=round((quote->>'shareBaseCents')::numeric*(funded_receipt+principal_receipt)/(quote->>'shareReceiptCents')::numeric)::bigint-funded_base;
 if principal not between 1 and (quote->>'remainingBaseCents')::bigint then raise exception 'debt_amount' using errcode='22023';end if;
 select jsonb_build_object('id','user:'||actor,'name',name,'userId',id) into self_person from public.app_user where id=actor;
 person:=quote->'person';
 lender:=case when p_kind='GUEST_BORROW' then person else self_person end;
 borrower:=case when p_kind='GUEST_BORROW' then self_person else person end;
 peer_id:=(person->>'userId')::bigint;
 pair:=case when peer_id is null then actor||':'||p_person else least(actor,peer_id)||':'||greatest(actor,peer_id) end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 perform public.person_debt_move_cash(actor,p_wallet_id,peer_id,principal,p_kind='GUEST_BORROW');
 left_receipt:=principal_receipt;
 for item in select value from jsonb_array_elements(quote->'items') loop
  if not(p_items@>jsonb_build_array((item->>'itemIndex')::integer)) then continue;end if;
  take_cents:=least(left_receipt,(item->>'remainingCents')::bigint);
  if take_cents>0 then details:=details||jsonb_build_array((item-'remainingCents')||jsonb_build_object('receiptCents',take_cents));end if;
  left_receipt:=left_receipt-take_cents;
 end loop;
 if left_receipt<>0 then raise exception 'debt_items' using errcode='22023';end if;
 left_cents:=principal;
 for r in select id,"financeDetail" doc from public.user_notification where type='DEBT_LOAN'
  and "financeDetail"->'lender'->>'id'=borrower->>'id' and "financeDetail"->'borrower'->>'id'=lender->>'id'
  and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update loop
  exit when left_cents=0;take_cents:=least(left_cents,(r.doc->>'remainingCents')::bigint);
  event:=jsonb_build_object('id',p_request,'kind','OFFSET','cents',take_cents,'actorId',actor,'timestamp',stamp);
  update public.user_notification set "financeDetail"=r.doc||jsonb_build_object(
   'remainingCents',(r.doc->>'remainingCents')::bigint-take_cents,
   'offsetCents',coalesce((r.doc->>'offsetCents')::bigint,0)+take_cents,'updatedAt',stamp,
   'events',coalesce(r.doc->'events','[]')||jsonb_build_array(event)) where id=r.id;
  left_cents:=left_cents-take_cents;offset_cents:=offset_cents+take_cents;
 end loop;
 payload:=jsonb_build_object('id',p_request,'lender',lender,'borrower',borrower,'principalCents',principal,
  'remainingCents',left_cents,'offsetCents',offset_cents,'repaidCents',0,'ownerId',p_owner_id,'billId',p_bill_id,
  'merchant',quote->>'merchant','currency',quote->>'currency','givenReceiptCents',p_given_cents,
  'principalReceiptCents',principal_receipt,'changeReceiptCents',change_cents,'costReceiptCents',p_cost_cents,
  'createdAt',stamp,'updatedAt',stamp,'items',details,'itemBasis',p_basis,
  'events',jsonb_build_array(jsonb_build_object('id',p_request,'kind','LEND','cents',principal,'actorId',actor,'timestamp',stamp)));
 if p_kind='LEND' then payload:=payload||jsonb_build_object('sourceWalletId',p_wallet_id,
  'sourceWalletName',(select name from public.wallet where id=p_wallet_id));end if;
 insert into public.user_notification("userId","actorId",type,title,message,"billId","isRead","isDismissed","eventKey","financeDetail")
 values(actor,peer_id,'DEBT_LOAN','Owed',person->>'name',p_bill_id,true,true,'debt-loan:'||actor||':'||p_request,payload);
 insert into public.user_notification("userId",type,title,message,"isRead","isDismissed","eventKey","financeDetail")
 values(actor,'DEBT_RECEIPT','Loan recorded','',true,true,'debt-op:'||p_request,
  jsonb_build_object('fingerprint',fingerprint,'kind',p_kind,'amountCents',principal,'changeReceiptCents',change_cents));
 if peer_id is not null then
  insert into public.user_notification("userId","actorId",type,title,message,"eventKey","financeDetail")
  values(peer_id,actor,'DEBT_NOTICE','Loan received','A personal loan was added to your default wallet.',
   'debt-notice:'||actor||':'||p_request,jsonb_build_object('kind','LEND','amountCents',principal,'personName',self_person->>'name'));
 end if;
 return public.person_debt_result(actor,principal,change_cents);
end;$fn$;

create or replace function public.split_debt_items(doc jsonb, borrower text)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare quote jsonb:=public.split_bill_quote(doc);own jsonb;person jsonb;item jsonb;part jsonb;
 idx integer;key text;mode text:=coalesce(doc->>'allocationMode','DEFAULT');weights jsonb;
 remaining jsonb:='{}';raw jsonb:='[]';totals jsonb:='{}';result jsonb:='[]';allocation record;
 quantity numeric;own_quantity numeric;weight numeric;amount bigint;own_amount bigint;used bigint;
begin
 select value into own from jsonb_array_elements(quote) where value->>'personId'=borrower;
 if own is null then raise exception 'debt_access' using errcode='42501';end if;
 for part in select value from jsonb_array_elements(quote) loop
  remaining:=remaining||jsonb_build_object(part->>'personId',(part->>'subtotalCents')::bigint);
 end loop;
 for item,idx in select value,(ordinality-1)::integer from jsonb_array_elements(doc->'receipt'->'items') with ordinality loop
  quantity:=(item->>'quantity')::numeric;weights:='[]';own_quantity:=0;
  for person in select value from jsonb_array_elements(doc->'people') loop
   key:=person->>'id';
   if mode='DEFAULT' then
    select coalesce(sum(round((value->>'quantity')::numeric/jsonb_array_length(value->'people'),24)),0) into weight
     from jsonb_array_elements(doc->'portions') where (value->>'itemIndex')::integer=idx and value->'people'?key;
    if key=borrower then own_quantity:=weight;end if;
   else
    weight:=(remaining->>key)::numeric;
    if key=borrower then own_quantity:=round(quantity*case when mode='EQUAL' then 1.0/jsonb_array_length(doc->'people')
     else (doc->'percentages'->>key)::numeric/10000 end,12);end if;
   end if;
   weights:=weights||jsonb_build_array(jsonb_build_object('id',key,'weight',weight));
  end loop;
  own_amount:=0;
  for allocation in select * from public.split_bill_apportion(round((item->>'amount')::numeric*100)::bigint,weights) loop
   if allocation.person_id=borrower then own_amount:=allocation.cents;end if;
   if mode<>'DEFAULT' then remaining:=jsonb_set(remaining,array[allocation.person_id],
    to_jsonb((remaining->>allocation.person_id)::bigint-allocation.cents));end if;
  end loop;
  if own_quantity>0 or own_amount>0 then raw:=raw||jsonb_build_array(jsonb_build_object(
   'itemIndex',idx,'name',item->>'name','quantity',trim_scale(own_quantity)::text,'subtotalCents',own_amount));end if;
 end loop;
 weights:='[]';
 for item in select value from jsonb_array_elements(raw) loop
  weights:=weights||jsonb_build_array(jsonb_build_object('id',item->>'itemIndex',
   'weight',case when (own->>'subtotalCents')::bigint>0 then (item->>'subtotalCents')::numeric else (item->>'quantity')::numeric end));
 end loop;
 for allocation in select * from public.split_bill_apportion((own->>'totalCents')::bigint,weights) loop
  totals:=totals||jsonb_build_object(allocation.person_id,allocation.cents);
 end loop;
 for item in select value from jsonb_array_elements(raw) loop
  amount:=coalesce((totals->>(item->>'itemIndex'))::bigint,0);
  select coalesce(sum((funded->>'receiptCents')::bigint),0) into used
   from public.user_notification n cross join lateral jsonb_array_elements(coalesce(n."financeDetail"->'items','[]')) funded
   where n.type='DEBT_LOAN' and n."financeDetail"->>'ownerId'=doc->'receipt'->>'userId'
   and n."financeDetail"->>'billId'=doc->>'id' and n."financeDetail"->'borrower'->>'id'=borrower
   and n."financeDetail"->'itemBasis'=public.split_session_card_basis(doc)
   and funded->>'itemIndex'=item->>'itemIndex';
  result:=result||jsonb_build_array(item||jsonb_build_object('totalCents',amount,'remainingCents',greatest(amount-used,0)));
 end loop;
 return result;
end;$fn$;

create or replace function public.split_debt_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'itemized_guest_loans_v2';$fn$;

create or replace function public.split_debt_quote(p_owner_id bigint, p_bill_id text, p_person text, p_kind text)
returns jsonb
language sql security definer set search_path = '' as $fn$
 select public.split_debt_quote_core(p_owner_id,p_bill_id,p_person,p_kind,public.current_app_user_id());
$fn$;

create or replace function public.split_debt_quote_core(p_owner_id bigint, p_bill_id text, p_person text, p_kind text, actor bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;doc jsonb;person jsonb;borrower text;share jsonb;
 receipt_cents bigint;base_cents bigint;funded bigint;funded_receipt bigint;
begin
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id;
 if actor is null or not found or not public.split_session_access(n,actor,false)
  or n."splitSession"->>'status' not in('open','saved') or not(coalesce(n."splitSession"->'joined','[]')?actor::text) then
  raise exception 'debt_access' using errcode='42501';end if;
 doc:=public.split_recent_document(n);
 select value into person from jsonb_array_elements(doc->'people') where value->>'id'=p_person;
 if person is null or not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||actor)
  or p_kind is null or p_kind not in('LEND','GUEST_BORROW') or p_person='user:'||actor then
  raise exception 'debt_access' using errcode='42501';end if;
 if p_kind='GUEST_BORROW' and (person->>'userId' is not null or p_person!~'^guest:[a-f0-9-]{36}$') then
  raise exception 'debt_access' using errcode='42501';end if;
 borrower:=case when p_kind='GUEST_BORROW' then 'user:'||actor else p_person end;
 select value into share from jsonb_array_elements(public.split_bill_quote(doc)) where value->>'personId'=borrower;
 receipt_cents:=(share->>'totalCents')::bigint;base_cents:=(share->>'baseCents')::bigint;
 if receipt_cents is null or receipt_cents<0 or base_cents<0 then raise exception 'debt_amount' using errcode='22023';end if;
 select coalesce(sum(("financeDetail"->>'principalCents')::bigint),0),
  coalesce(sum(("financeDetail"->>'principalReceiptCents')::bigint),0) into funded,funded_receipt
  from public.user_notification where type='DEBT_LOAN' and "financeDetail"->>'ownerId'=p_owner_id::text
  and "financeDetail"->>'billId'=p_bill_id and "financeDetail"->'borrower'->>'id'=borrower
 and "financeDetail"->>'recordOnly' is distinct from 'true';
 return jsonb_build_object('ownerId',p_owner_id,'billId',p_bill_id,'person',person,
  'currency',doc->'receipt'->>'currency','merchant',doc->'receipt'->>'merchant',
  'shareReceiptCents',receipt_cents,'shareBaseCents',base_cents,
  'remainingReceiptCents',greatest(receipt_cents-funded_receipt,0),'remainingBaseCents',greatest(base_cents-funded,0),
  'basis',public.split_session_card_basis(doc),'items',public.split_debt_items(doc,borrower));
end;$fn$;

create or replace function public.split_debt_record(p_owner_id bigint, p_bill_id text, p_person text, p_borrow boolean, p_cents bigint, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare
 actor bigint:=public.current_app_user_id();
 session_row public.user_notification%rowtype;
 previous public.user_notification%rowtype;
 doc jsonb; own jsonb; peer jsonb; lender jsonb; borrower jsonb;
 peer_id bigint; pair text; fingerprint text; detail jsonb;
 stamp bigint:=(extract(epoch from now())*1000)::bigint;
 remaining bigint; applied bigint; other record;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if p_request is null or p_cents is null or p_cents not between 1 and 100000000000000
  or p_owner_id is null or coalesce(length(p_bill_id),0) not between 1 and 80
  or p_person is null or p_borrow is null or p_person='user:'||actor then
  raise exception 'debt_amount' using errcode='22023';end if;

 fingerprint:=md5(jsonb_build_array('RECORD_LOAN',p_owner_id,p_bill_id,p_person,p_borrow,p_cents)::text);
 perform pg_advisory_xact_lock(hashtextextended('debt-request:'||actor||':'||p_request,0));
 select * into previous from public.user_notification where "userId"=actor and "eventKey"='debt-op:'||p_request;
 if found then
  if previous.type<>'DEBT_RECEIPT' or previous."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'debt_request_changed' using errcode='40001';end if;
  return public.person_debt_result(actor,p_cents,0);
 end if;

 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into session_row from public.user_notification
 where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id;
 if not found or not public.split_session_access(session_row,actor,false)
  or session_row."splitSession"->>'status' not in('open','saved')
  or not(coalesce(session_row."splitSession"->'joined','[]')?actor::text) then
  raise exception 'debt_access' using errcode='42501';end if;

 doc:=public.split_recent_document(session_row);
 select value into own from jsonb_array_elements(doc->'people') where value->>'id'='user:'||actor;
 select value into peer from jsonb_array_elements(doc->'people') where value->>'id'=p_person;
 if own is null or peer is null then raise exception 'debt_access' using errcode='42501';end if;

 lender:=case when p_borrow then peer else own end;
 borrower:=case when p_borrow then own else peer end;
 peer_id:=(peer->>'userId')::bigint;
 pair:=case when peer_id is null then actor||':'||p_person else least(actor,peer_id)||':'||greatest(actor,peer_id) end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 perform 1 from public.app_user where id in(actor,peer_id) order by id for update;
 if not exists(select 1 from public.app_user where id=actor)
  or (peer_id is not null and not exists(select 1 from public.app_user where id=peer_id)) then
  raise exception 'debt_access' using errcode='42501';end if;

 remaining:=p_cents;
 for other in select id,"financeDetail" as value from public.user_notification
  where type='DEBT_LOAN' and "financeDetail"->'lender'->>'id'=borrower->>'id'
   and "financeDetail"->'borrower'->>'id'=lender->>'id'
   and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update loop
  exit when remaining=0;
  applied:=least(remaining,(other.value->>'remainingCents')::bigint);
  update public.user_notification set "financeDetail"=other.value||jsonb_build_object(
   'remainingCents',(other.value->>'remainingCents')::bigint-applied,
   'offsetCents',coalesce((other.value->>'offsetCents')::bigint,0)+applied,'updatedAt',stamp,
   'events',coalesce(other.value->'events','[]')||jsonb_build_array(jsonb_build_object(
    'id',p_request,'kind','OFFSET','cents',applied,'actorId',actor,'timestamp',stamp))) where id=other.id;
  remaining:=remaining-applied;
 end loop;

 detail:=jsonb_build_object('id',p_request,'lender',lender,'borrower',borrower,'recordOnly',true,
  'principalCents',p_cents,'remainingCents',remaining,'offsetCents',p_cents-remaining,
  'ownerId',p_owner_id,'billId',p_bill_id,'merchant',coalesce(doc->'receipt'->>'merchant',''),
  'currency','MYR','givenReceiptCents',p_cents,'principalReceiptCents',p_cents,'changeReceiptCents',0,
  'createdAt',stamp,'updatedAt',stamp,'events',jsonb_build_array(jsonb_build_object(
   'id',p_request,'kind','LEND','cents',p_cents,'actorId',actor,'timestamp',stamp)));
 insert into public.user_notification("userId","actorId",type,title,message,"billId","isRead","isDismissed","eventKey","financeDetail")
 values(actor,peer_id,'DEBT_LOAN','Owed',peer->>'name',p_bill_id,true,true,'debt-loan:'||actor||':'||p_request,detail);
 insert into public.user_notification("userId",type,title,message,"isRead","isDismissed","eventKey","financeDetail")
 values(actor,'DEBT_RECEIPT','Loan recorded','',true,true,'debt-op:'||p_request,
  jsonb_build_object('fingerprint',fingerprint,'kind','RECORD_LOAN','amountCents',p_cents));
 if peer_id is not null then
  insert into public.user_notification("userId","actorId",type,title,message,"eventKey","financeDetail")
  values(peer_id,actor,'DEBT_NOTICE','Loan recorded','A personal loan was recorded.',
   'debt-notice:'||actor||':'||p_request,jsonb_build_object(
    'kind',case when p_borrow then 'BORROW' else 'LEND' end,'amountCents',p_cents,'personName',own->>'name'));
 end if;
 return public.person_debt_result(actor,p_cents,0);
end;$fn$;

create or replace function public.split_debt_remove(p_loan_id uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare
 actor bigint:=public.current_app_user_id();
 stamp bigint:=(extract(epoch from now())*1000)::bigint;
 loan public.user_notification%rowtype;
 peer text; pair text;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 select * into loan from public.user_notification
 where "userId"=actor and type='DEBT_LOAN' and "eventKey"='debt-loan:'||actor||':'||p_loan_id
  and "financeDetail"->>'recordOnly'='true';
 if not found then raise exception 'debt_access' using errcode='42501';end if;
 peer:=case when loan."financeDetail"->'lender'->>'id'='user:'||actor
  then loan."financeDetail"->'borrower'->>'id' else loan."financeDetail"->'lender'->>'id' end;
 pair:=case when loan."actorId" is null then actor||':'||peer
  else least(actor,loan."actorId")||':'||greatest(actor,loan."actorId") end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 update public.user_notification n
 set "financeDetail"=n."financeDetail"||jsonb_build_object('remainingCents',0,'updatedAt',stamp,'voided',true,
  'events',n."financeDetail"->'events'||jsonb_build_array(jsonb_build_object(
   'id',p_loan_id,'kind','VOID','cents',(n."financeDetail"->>'principalCents')::bigint,'actorId',actor,'timestamp',stamp)))
 where "userId"=actor and type='DEBT_LOAN' and "eventKey"='debt-loan:'||actor||':'||p_loan_id
  and "financeDetail"->>'recordOnly'='true' and "financeDetail"->>'paidWithSplit' is distinct from 'true'
  and "financeDetail"->>'remainingCents'="financeDetail"->>'principalCents';
 if not found and not exists(select 1 from public.user_notification
  where "userId"=actor and type='DEBT_LOAN' and "eventKey"='debt-loan:'||actor||':'||p_loan_id
   and "financeDetail"->'events' @> '[{"kind":"VOID"}]'::jsonb) then
  raise exception 'debt_changed' using errcode='40001';end if;
 return public.person_debt_result(actor,0,0);
end;$fn$;

create or replace function public.split_debt_settle(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();own_key text;peer_id bigint;total bigint;cents bigint;left_cents bigint;
 fingerprint text;previous public.user_notification%rowtype;r record;take_cents bigint;stamp bigint:=(extract(epoch from now())*1000)::bigint;pair text;
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if p_owner_id is null or p_owner_id<=0 or coalesce(length(p_bill_id),0) not between 1 and 80
  or p_request is null or p_kind is null or p_kind not in('REPAY','RECEIVE') or p_expected_cents is null
  or p_expected_cents<=0 or p_amount_cents is null or p_amount_cents not between 1 and 100000000000000
  or p_person is null or p_person='user:'||actor or p_person!~'^(user:[1-9][0-9]*|guest:[A-Za-z0-9-]+)$' then
  raise exception 'debt_amount' using errcode='22023';end if;
 fingerprint:=md5(jsonb_build_array('BILL_SETTLEMENT',p_owner_id,p_bill_id,p_kind,p_person,p_wallet_id,p_amount_cents,p_expected_cents,p_full)::text);
 perform pg_advisory_xact_lock(hashtextextended('debt-request:'||actor||':'||p_request,0));
 select * into previous from public.user_notification where "userId"=actor and "eventKey"='debt-op:'||p_request;
 if found then
  if previous.type<>'DEBT_RECEIPT' or previous."financeDetail"->>'fingerprint' is distinct from fingerprint then
   raise exception 'debt_request_changed' using errcode='40001';end if;
  return public.person_debt_result(actor,(previous."financeDetail"->>'amountCents')::bigint,0);
 end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 own_key:='user:'||actor;
 peer_id:=case when p_person like 'user:%' then split_part(p_person,':',2)::bigint else null end;
 pair:=case when peer_id is null then actor||':'||p_person else least(actor,peer_id)||':'||greatest(actor,peer_id) end;
 perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 select coalesce(sum(("financeDetail"->>'remainingCents')::bigint),0) into total from public.user_notification
 where type='DEBT_LOAN' and "financeDetail"->>'ownerId'=p_owner_id::text
 and "financeDetail"->>'billId'=p_bill_id and "financeDetail"->'lender'->>'id'=case when p_kind='RECEIVE' then own_key else p_person end
 and "financeDetail"->'borrower'->>'id'=case when p_kind='RECEIVE' then p_person else own_key end
 and (p_wallet_id is null or "financeDetail"->>'recordOnly' is distinct from 'true');
 if total=0 then raise exception 'debt_settled' using errcode='22023';end if;
 if total<>p_expected_cents then raise exception 'debt_changed' using errcode='40001';end if;
 cents:=case when coalesce(p_full,false) then total else p_amount_cents end;
 if cents<=0 or cents>total then raise exception 'debt_amount' using errcode='22023';end if;
 -- The current app records repayments made outside the wallet ledger.
 if p_wallet_id is not null then
  perform public.person_debt_move_cash(actor,p_wallet_id,peer_id,cents,p_kind='RECEIVE');
 end if;
 left_cents:=cents;
 for r in select id,"financeDetail" doc from public.user_notification where type='DEBT_LOAN' and "financeDetail"->>'ownerId'=p_owner_id::text
  and "financeDetail"->>'billId'=p_bill_id
  and "financeDetail"->'lender'->>'id'=case when p_kind='RECEIVE' then own_key else p_person end
  and "financeDetail"->'borrower'->>'id'=case when p_kind='RECEIVE' then p_person else own_key end
  and (p_wallet_id is null or "financeDetail"->>'recordOnly' is distinct from 'true')
  and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update loop
  exit when left_cents=0;take_cents:=least(left_cents,(r.doc->>'remainingCents')::bigint);
  update public.user_notification set "financeDetail"=r.doc||jsonb_build_object(
   'remainingCents',(r.doc->>'remainingCents')::bigint-take_cents,
   'repaidCents',coalesce((r.doc->>'repaidCents')::bigint,0)+take_cents,'updatedAt',stamp,
   'events',coalesce(r.doc->'events','[]')||jsonb_build_array(jsonb_build_object(
    'id',p_request,'kind',p_kind,'cents',take_cents,'actorId',actor,'timestamp',stamp))) where id=r.id;
  left_cents:=left_cents-take_cents;
 end loop;
 insert into public.user_notification("userId",type,title,message,"isRead","isDismissed","eventKey","financeDetail")
 values(actor,'DEBT_RECEIPT','Repayment recorded','',true,true,'debt-op:'||p_request,
  jsonb_build_object('fingerprint',fingerprint,'kind',p_kind,'amountCents',cents));
 if peer_id is not null then
  insert into public.user_notification("userId","actorId",type,title,message,"eventKey","financeDetail")
  values(peer_id,actor,'DEBT_NOTICE','Repayment recorded','Your personal debt balance was updated.',
   'debt-notice:'||actor||':'||p_request,jsonb_build_object('kind',p_kind,'amountCents',cents,
   'personName',(select name from public.app_user where id=actor)));
 end if;
 return public.person_debt_result(actor,cents,0);
end;$fn$;

create or replace function public.split_debt_settlement_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'bill_scoped_settlement_v1';$fn$;

create or replace function public.split_debt_status(p_bills jsonb)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();item jsonb;owner_id bigint;bill_id text;n public.user_notification%rowtype;
 allowed boolean;loan_count bigint;outstanding bigint;result jsonb:='[]';
begin
 if actor is null then raise exception 'debt_access' using errcode='42501';end if;
 if jsonb_typeof(p_bills) is distinct from 'array' then raise exception 'debt_amount' using errcode='22023';end if;
 if jsonb_array_length(p_bills)>100 then raise exception 'debt_amount' using errcode='22023';end if;
 for item in select value from jsonb_array_elements(p_bills) loop
  if coalesce(item->>'ownerId','')!~'^[1-9][0-9]{0,17}$' or coalesce(length(item->>'billId'),0) not between 1 and 80 then
   raise exception 'debt_amount' using errcode='22023';end if;
  owner_id:=(item->>'ownerId')::bigint;bill_id:=item->>'billId';
  select * into n from public.user_notification where type='bill_session' and "actorId"=owner_id and "billId"=bill_id;
  allowed:=found and public.split_session_access(n,actor,false);
  allowed:=coalesce(allowed,false) or exists(select 1 from public.user_notification j where j.type='DEBT_LOAN'
   and (j."userId"=actor or j."actorId"=actor) and j."financeDetail"->>'ownerId'=owner_id::text and j."financeDetail"->>'billId'=bill_id)
   or exists(select 1 from public.group_expense e join public.group_member m on m."groupId"=e."groupId" and m."userId"=actor
    where e."splitBill"->>'id'=bill_id and e."splitBill"->'receipt'->>'userId'=owner_id::text);
  if not allowed then raise exception 'debt_access' using errcode='42501';end if;
  select count(*),coalesce(sum((j."financeDetail"->>'remainingCents')::bigint),0) into loan_count,outstanding
   from public.user_notification j where j.type='DEBT_LOAN' and j."financeDetail"->>'ownerId'=owner_id::text
   and j."financeDetail"->>'billId'=bill_id and j."financeDetail"->>'voided' is distinct from 'true';
  result:=result||jsonb_build_array(jsonb_build_object('ownerId',owner_id,'billId',bill_id,'hasLoans',loan_count>0,'outstandingCents',outstanding));
 end loop;
 return result;
end;$fn$;

create or replace function public.split_debt_summary(p_owner_id bigint, p_bill_id text)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;doc jsonb;
begin
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id;
 if actor is null or not found or not public.split_session_access(n,actor,false)
  or not(coalesce(n."splitSession"->'joined','[]')?actor::text) then raise exception 'debt_access' using errcode='42501';end if;
 doc:=public.split_recent_document(n);
 if not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||actor) then
  raise exception 'debt_access' using errcode='42501';end if;
 return (select coalesce(jsonb_agg(j."financeDetail"-array['sourceWalletId','sourceWalletName','itemBasis','events']
  order by j."createdAt",j.id),'[]') from public.user_notification j where j.type='DEBT_LOAN'
  and j."financeDetail"->>'ownerId'=p_owner_id::text and j."financeDetail"->>'billId'=p_bill_id);
end;$fn$;

-- Functions - Receipt splits and payments
-- --------------------------------------------------------------------------

create or replace function public.receipt_amount_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'strict_cent_match';$fn$;

create or replace function public.receipt_require_matched(receipt jsonb)
returns void
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare item jsonb;fee jsonb;v numeric;items_total numeric:=0;base numeric;paid numeric;fees numeric:=0;tax numeric:=0;discount numeric:=0;
 unsigned_number text:='^[0-9]+([.][0-9]{1,12})?$';signed_number text:='^-?[0-9]+([.][0-9]{1,12})?$';expected numeric;unit text;
begin
 if jsonb_typeof(receipt) is distinct from 'object' or jsonb_typeof(receipt->'items') is distinct from 'array' then
  raise exception 'Check the receipt and its item amounts.';end if;
 if jsonb_array_length(receipt->'items')=0 then raise exception 'Complete the receipt item names, quantities and amounts.';end if;
 for item in select value from jsonb_array_elements(receipt->'items') loop
  if coalesce(item->>'amount','')!~unsigned_number then raise exception 'Check the receipt item amounts.';end if;
  items_total:=items_total+round((item->>'amount')::numeric,2);
 end loop;
 if nullif(btrim(receipt->>'subtotal'),'') is null then base:=items_total;
 elsif receipt->>'subtotal'!~unsigned_number then raise exception 'Enter a valid item subtotal.';
 else base:=round((receipt->>'subtotal')::numeric,2);end if;
 if base<>items_total then raise exception 'Item amounts do not match the receipt subtotal. Review the receipt.';end if;
 if coalesce(receipt->>'total','')!~unsigned_number then raise exception 'Enter a valid positive receipt total.';end if;
 paid:=round((receipt->>'total')::numeric,2);
 if paid<=0 or paid>1000000000000 then raise exception 'Enter a valid positive receipt total.';end if;
 if jsonb_typeof(coalesce(nullif(receipt->'charges','null'::jsonb),'[]'::jsonb))<>'array' then raise exception 'Check the receipt fees.';end if;
 for fee in select value from jsonb_array_elements(coalesce(nullif(receipt->'charges','null'::jsonb),'[]'::jsonb)) loop
  unit:=coalesce(fee->>'unit','AMOUNT');
  if length(btrim(coalesce(fee->>'name','')))=0 or coalesce(fee->>'amount','')!~signed_number or unit not in ('AMOUNT','PERCENT') then
   raise exception 'Check the tax, fees and discount values.';end if;
  v:=(fee->>'amount')::numeric;
  if unit='PERCENT' then
   if v<0 or v>100 then raise exception 'Check the tax, fees and discount values.';end if;
   fees:=fees+base*v/100;
  else fees:=fees+v;end if;
 end loop;
 if nullif(btrim(receipt->>'tax'),'') is not null then
  unit:=coalesce(receipt->>'taxUnit','AMOUNT');
  if receipt->>'tax'!~unsigned_number or unit not in ('AMOUNT','PERCENT') then raise exception 'Check the tax, fees and discount values.';end if;
  tax:=(receipt->>'tax')::numeric;
  if unit='PERCENT' then
   if tax>100 then raise exception 'Check the tax, fees and discount values.';end if;
   tax:=(base+fees)*tax/100;
  end if;
 end if;
 if nullif(btrim(receipt->>'discount'),'') is not null then
  unit:=coalesce(receipt->>'discountUnit','AMOUNT');
  if receipt->>'discount'!~unsigned_number or unit not in ('AMOUNT','PERCENT') then raise exception 'Check the tax, fees and discount values.';end if;
  discount:=(receipt->>'discount')::numeric;
  if unit='PERCENT' then
   if discount>100 then raise exception 'Check the tax, fees and discount values.';end if;
   discount:=base*discount/100;
  end if;
 end if;
 expected:=round(base+fees+tax-discount,2);
 if paid<>expected then raise exception 'Total paid does not match items, fees, tax and discount. Review the receipt.';end if;
end;$fn$;

create or replace function public.save_receipt_split(p_document jsonb, p_wallet_id bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;result jsonb;
begin
 if actor is null or (p_document->'receipt'->>'userId')::bigint is distinct from actor then
  raise exception 'Only the host can save this split.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(actor||':'||(p_document->>'id'),0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=actor and "billId"=p_document->>'id' for update;
 if found then
  if n."splitSession"->>'status'<>'saved' and public.split_session_card_basis(n."splitSession"->'document') is distinct from public.split_session_card_basis(p_document) then
   raise exception 'The split changed. Review the latest bill before saving.' using errcode='40001';end if;
  result:=public.split_session_save(n."billId",(n."splitSession"->>'revision')::bigint,p_wallet_id);
  return jsonb_build_object('groupExpenseId',result->'groupExpenseId','transactionId',result->'transactionId');
 end if;
 p_document:=p_document-'coveredBy';
 perform public.split_require_all_payments(p_document);
 return public.split_save_receipt_confirmed_core(p_document,p_wallet_id);
end;$fn$;

create or replace function public.split_allocation_expense_metadata()
returns trigger
language plpgsql set search_path = '' as $fn$
declare mode text:=coalesce(new."splitBill"->>'allocationMode','DEFAULT');old_mode text;
begin
 if tg_op='UPDATE' then
  old_mode:=coalesce(old."splitBill"->>'allocationMode','DEFAULT');
  if current_user in('authenticated','anon') and (mode<>'DEFAULT' or old_mode<>'DEFAULT') and
   (mode is distinct from old_mode or coalesce(new."splitBill"->'percentages','{}') is distinct from coalesce(old."splitBill"->'percentages','{}')) then
   raise exception 'Use the split confirmation before changing saved allocations.' using errcode='42501';end if;
 end if;
 if mode='EQUAL' then new."splitType":='EQUAL';
 elsif mode='PERCENTAGE' then new."splitType":='PERCENT';end if;
 return new;
end;$fn$;

create or replace function public.split_allocation_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'default_equal_percentage_v1';$fn$;

create or replace function public.split_allocation_session_guard()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare doc jsonb;previous jsonb;mode text;old_mode text;current_people jsonb;previous_people jsonb;percentages jsonb;
begin
 if new.type<>'bill_session' or new."splitSession" is null then return new;end if;
 doc:=new."splitSession"->'document';
 if doc is null then return new;end if;
 mode:=coalesce(doc->>'allocationMode','DEFAULT');
 if tg_op='UPDATE' then
  previous:=old."splitSession"->'document';old_mode:=coalesce(previous->>'allocationMode','DEFAULT');
 end if;
 if mode='DEFAULT' and coalesce(old_mode,'DEFAULT')='DEFAULT' then return new;end if;
 select coalesce(jsonb_agg(value->>'id' order by ordinality),'[]') into current_people
  from jsonb_array_elements(doc->'people') with ordinality;
 select coalesce(jsonb_agg(value->>'id' order by ordinality),'[]') into previous_people
  from jsonb_array_elements(coalesce(previous->'people','[]')) with ordinality;
 if mode='PERCENTAGE' and previous is not null and current_people is distinct from previous_people then
  select coalesce(jsonb_object_agg(key,value),'{}') into percentages
   from jsonb_each(coalesce(doc->'percentages','{}')) where current_people?key;
  doc:=doc||jsonb_build_object('percentages',percentages);
 end if;
 if mode<>'DEFAULT' then
  if previous is not null and old_mode=mode and previous->'portions' is distinct from doc->'portions' then
   raise exception 'split_mode_items_read_only' using errcode='22023';end if;
  perform public.split_allocation_validate(doc,false);
 end if;
 if previous is not null and (mode is distinct from old_mode or
  coalesce(previous->'percentages','{}') is distinct from coalesce(doc->'percentages','{}') or current_people is distinct from previous_people) then
  doc:=doc||jsonb_build_object('paidPeople','[]'::jsonb,'groupCardPayments','{}'::jsonb);
 end if;
 new."splitSession":=jsonb_set(new."splitSession",'{document}',doc);
 return new;
end;$fn$;

create or replace function public.split_allocation_validate(doc jsonb, complete boolean)
returns void
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare mode text:=coalesce(doc->>'allocationMode','DEFAULT');entry record;total bigint:=0;
begin
 if mode='DEFAULT' then return;end if;
 if mode not in('EQUAL','PERCENTAGE') then raise exception 'split_mode_invalid' using errcode='22023';end if;
 if jsonb_typeof(doc->'portions') is distinct from 'array' or jsonb_array_length(doc->'portions')<>0 then
  raise exception 'split_mode_items_read_only' using errcode='22023';end if;
 if mode='EQUAL' then return;end if;
 if jsonb_typeof(coalesce(doc->'percentages','{}'))<>'object' then
  raise exception 'split_percent_invalid' using errcode='22023';end if;
 for entry in select key,value from jsonb_each(coalesce(doc->'percentages','{}')) loop
  if not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'=entry.key)
   or jsonb_typeof(entry.value)<>'number' or entry.value::text!~'^[0-9]{1,5}$' then
   raise exception 'split_percent_invalid' using errcode='22023';end if;
  if (entry.value::text)::integer>10000 then raise exception 'split_percent_invalid' using errcode='22023';end if;
  total:=total+(entry.value::text)::integer;
 end loop;
 if total>10000 then raise exception 'split_percent_overflow' using errcode='22023';end if;
 if complete and total<>10000 then raise exception 'split_percent_incomplete' using errcode='22023';end if;
end;$fn$;

create or replace function public.split_automatic_quote(p_document jsonb)
returns jsonb
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare validation_doc jsonb;parts jsonb;validated jsonb;weights jsonb;subshares jsonb:='{}';shares jsonb:='{}';
 result jsonb:='[]';subtotal bigint;total bigint;base bigint;allocation record;
begin
 perform public.split_allocation_validate(p_document,true);
 -- Synthetic complete portions validate receipt totals, identities and rates using
 -- the original Default calculator; they are never stored in the actual document.
 select coalesce(jsonb_agg(jsonb_build_object('id','validation-'||ordinality,'itemIndex',ordinality-1,
  'quantity',value->>'quantity','people',jsonb_build_array(p_document->'people'->0->>'id')) order by ordinality),'[]')
 into parts from jsonb_array_elements(p_document->'receipt'->'items') with ordinality;
 validation_doc:=p_document||jsonb_build_object('allocationMode','DEFAULT','percentages','{}'::jsonb,'portions',parts);
 validated:=public.split_bill_quote_default(validation_doc);
 select sum((value->>'subtotalCents')::bigint),sum((value->>'totalCents')::bigint),sum((value->>'baseCents')::bigint)
 into subtotal,total,base from jsonb_array_elements(validated);
 select jsonb_agg(jsonb_build_object('id',value->>'id','weight',
  case when p_document->>'allocationMode'='EQUAL' then 1
  else coalesce((p_document->'percentages'->>(value->>'id'))::integer,0) end) order by ordinality)
 into weights from jsonb_array_elements(p_document->'people') with ordinality;
 for allocation in select * from public.split_bill_apportion(subtotal,weights) loop
  subshares:=subshares||jsonb_build_object(allocation.person_id,allocation.cents);
 end loop;
 for allocation in select * from public.split_bill_apportion(total,weights) loop
  shares:=shares||jsonb_build_object(allocation.person_id,allocation.cents);
 end loop;
 for allocation in select * from public.split_bill_apportion(base,weights) loop
  result:=result||jsonb_build_array(jsonb_build_object('personId',allocation.person_id,
   'subtotalCents',subshares->allocation.person_id,'totalCents',shares->allocation.person_id,'baseCents',allocation.cents));
 end loop;
 return result;
end;$fn$;

create or replace function public.split_bill_apportion(p_total bigint, p_weights jsonb)
returns TABLE(person_id text, cents bigint)
language sql IMMUTABLE set search_path = '' as $fn$
    with weights as (
        select value->>'id' id, (value->>'weight')::numeric weight, ordinality n
        from jsonb_array_elements(p_weights) with ordinality
    ), exact as (
        select *, case when sum(weight) over () > 0
            then p_total * weight / sum(weight) over () else 0 end share from weights
    ), ranked as (
        select *, floor(share)::bigint base,
            row_number() over (order by share - floor(share) desc, n) priority
        from exact
    )
    select id, base + case when priority <= p_total - sum(base) over () and
        (select sum(weight) from weights) > 0 then 1 else 0 end
    from ranked order by n;
$fn$;

create or replace function public.split_bill_invitations(p_bill_id text)
returns TABLE(id bigint, "userId" bigint, name text, status text)
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id();
begin
    if actor is null then raise exception 'Sign in to view invitations.' using errcode = '42501'; end if;
    update public.user_notification n set status = 'expired'
        where n."actorId" = actor and n."billId" = p_bill_id and n.type = 'bill_invite' and n.status = 'pending'
        and n."createdAt" < (extract(epoch from now()) * 1000)::bigint - 86400000;
    return query select n.id, n."userId", coalesce(u.name, 'Friend'), n.status
        from public.user_notification n join public.app_user u on u.id = n."userId"
        where n."actorId" = actor and n."billId" = p_bill_id and n.type = 'bill_invite' order by n.id;
end;
$fn$;

create or replace function public.split_bill_quote(p_document jsonb)
returns jsonb
language plpgsql IMMUTABLE set search_path = '' as $fn$
begin
 if coalesce(p_document->>'allocationMode','DEFAULT')<>'DEFAULT' then return public.split_automatic_quote(p_document);end if;
 return public.split_bill_quote_default(p_document);
end;$fn$;

create or replace function public.split_bill_quote_default(p_document jsonb)
returns jsonb
language plpgsql IMMUTABLE set search_path = '' as $fn$
declare
    receipt jsonb := p_document->'receipt';
    people jsonb := p_document->'people';
    portions jsonb := p_document->'portions';
    person jsonb;
    item jsonb;
    portion jsonb;
    key text;
    idx integer;
    qty numeric;
    allocated numeric;
    weight numeric;
    weights jsonb;
    gross jsonb := '{}'::jsonb;
    fallback jsonb := '{}'::jsonb;
    final_shares jsonb := '{}'::jsonb;
    result jsonb := '[]'::jsonb;
    line_cents bigint;
    subtotal bigint := 0;
    total_cents bigint;
    base_total bigint;
    allocation record;
    number_pattern text := '^[0-9]+(\.[0-9]{1,12})?$';
begin
    perform public.receipt_require_matched(receipt);
    if jsonb_typeof(p_document) is distinct from 'object' or
       coalesce(p_document->>'id', '') !~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$' or
       jsonb_typeof(receipt) is distinct from 'object' or
       coalesce(length(btrim(receipt->>'merchant')), 0) not between 1 and 200 or
       coalesce(receipt->>'currency', '') !~ '^[A-Z]{3}$' or
       coalesce(receipt->>'total', '') !~ number_pattern or
       jsonb_typeof(people) is distinct from 'array' or
       jsonb_typeof(portions) is distinct from 'array' then
        raise exception 'Check the receipt and people on this bill.';
    end if;
    if jsonb_array_length(people) not between 2 and 50 or jsonb_array_length(portions) > 500 or
       jsonb_typeof(receipt->'items') is distinct from 'array' then
        raise exception 'Add the receipt items and at least one other person.';
    end if;
    if jsonb_array_length(receipt->'items') not between 1 and 200 or
       (receipt->>'total')::numeric <= 0 or (receipt->>'total')::numeric > 1000000000000 or
       coalesce(p_document->>'exchangeRate', '') !~ number_pattern then
        raise exception 'Check the receipt total and exchange rate.';
    end if;
    if (p_document->>'exchangeRate')::numeric <= 0 or (p_document->>'exchangeRate')::numeric > 1000000 or
       (receipt->>'total')::numeric < .01 or
       (receipt->>'total')::numeric * (p_document->>'exchangeRate')::numeric > 1000000000000 then
        raise exception 'Check the exchange rate.';
    end if;
    if (select count(distinct value->>'id') from jsonb_array_elements(people)) <> jsonb_array_length(people) then
        raise exception 'Each person can appear only once.';
    end if;
    for person in select value from jsonb_array_elements(people) loop
        key := person->>'id';
        if coalesce(length(btrim(person->>'name')), 0) not between 1 and 80 then
            raise exception 'Enter a name for each person.';
        end if;
        if person->>'userId' is not null then
            if (person->>'userId') !~ '^[1-9][0-9]{0,17}$' or key is distinct from 'user:' || (person->>'userId') then
                raise exception 'Invalid account on this bill.';
            end if;
        elsif coalesce(key, '') !~ '^guest:[a-f0-9-]{36}$' then
            raise exception 'Invalid guest on this bill.';
        end if;
        gross := jsonb_set(gross, array[key], '0'::jsonb);
        fallback := jsonb_set(fallback, array[key], '0'::jsonb);
    end loop;
    for portion in select value from jsonb_array_elements(portions) loop
        if coalesce(portion->>'itemIndex', '') !~ '^[0-9]{1,3}$' or
           (portion->>'itemIndex')::integer >= jsonb_array_length(receipt->'items') or
           coalesce(portion->>'quantity', '') !~ number_pattern or
           (portion->>'quantity')::numeric <= 0 or
           jsonb_typeof(portion->'people') is distinct from 'array' then
            raise exception 'Check the item assignments.';
        end if;
        if jsonb_array_length(portion->'people') = 0 or
           (select count(distinct value) from jsonb_array_elements_text(portion->'people')) <> jsonb_array_length(portion->'people') or
           exists(select 1 from jsonb_array_elements_text(portion->'people') p where not gross ? p.value) then
            raise exception 'Choose valid people for every item assignment.';
        end if;
    end loop;
    for idx in 0..jsonb_array_length(receipt->'items') - 1 loop
        item := receipt->'items'->idx;
        if coalesce(length(btrim(item->>'name')), 0) = 0 or
           coalesce(item->>'quantity', '') !~ number_pattern or
           coalesce(item->>'amount', '') !~ number_pattern then
            raise exception 'Check the item names, quantities and amounts.';
        end if;
        qty := (item->>'quantity')::numeric;
        if qty <= 0 or qty > 1000000000000 or (item->>'amount')::numeric > 1000000000000 then
            raise exception 'Check the item quantities and amounts.';
        end if;
        select coalesce(sum((value->>'quantity')::numeric), 0) into allocated
            from jsonb_array_elements(portions) where (value->>'itemIndex')::integer = idx;
        if allocated <> qty then raise exception 'Assign all item quantities before confirming.'; end if;
        weights := '[]'::jsonb;
        for person in select value from jsonb_array_elements(people) loop
            key := person->>'id';
            select coalesce(sum(round((value->>'quantity')::numeric / jsonb_array_length(value->'people'), 24)), 0)
                into weight from jsonb_array_elements(portions)
                where (value->>'itemIndex')::integer = idx and (value->'people') ? key;
            weights := weights || jsonb_build_array(jsonb_build_object('id', key, 'weight', weight));
            fallback := jsonb_set(fallback, array[key], to_jsonb((fallback->>key)::numeric + weight));
        end loop;
        line_cents := round((item->>'amount')::numeric * 100)::bigint;
        subtotal := subtotal + line_cents;
        for allocation in select * from public.split_bill_apportion(line_cents, weights) loop
            gross := jsonb_set(gross, array[allocation.person_id],
                to_jsonb((gross->>allocation.person_id)::bigint + allocation.cents));
        end loop;
    end loop;
    if nullif(receipt->>'subtotal', '') is not null and
        (coalesce(receipt->>'subtotal', '') !~ number_pattern or abs(subtotal / 100.0 - (receipt->>'subtotal')::numeric) > .05) then
        raise exception 'Item amounts do not match the receipt subtotal. Review the receipt.';
    end if;
    total_cents := round((receipt->>'total')::numeric * 100)::bigint;
    base_total := round(total_cents * (p_document->>'exchangeRate')::numeric)::bigint;
    weights := '[]'::jsonb;
    for person in select value from jsonb_array_elements(people) loop
        key := person->>'id';
        weights := weights || jsonb_build_array(jsonb_build_object('id', key,
            'weight', case when subtotal > 0 then gross->key else fallback->key end));
    end loop;
    for allocation in select * from public.split_bill_apportion(total_cents, weights) loop
        final_shares := jsonb_set(final_shares, array[allocation.person_id], to_jsonb(allocation.cents));
    end loop;
    weights := '[]'::jsonb;
    for person in select value from jsonb_array_elements(people) loop
        key := person->>'id';
        weights := weights || jsonb_build_array(jsonb_build_object('id', key, 'weight', final_shares->key));
    end loop;
    for allocation in select * from public.split_bill_apportion(base_total, weights) loop
        result := result || jsonb_build_array(jsonb_build_object('personId', allocation.person_id,
            'subtotalCents', gross->allocation.person_id, 'totalCents', final_shares->allocation.person_id,
            'baseCents', allocation.cents));
    end loop;
    return result;
end;
$fn$;

create or replace function public.split_bill_record_personal(p_actor bigint, p_document jsonb, p_expense_id bigint, p_wallet_id bigint, p_cents bigint)
returns bigint
language plpgsql security definer set search_path = '' as $fn$
declare tx_id bigint;
begin
    -- Group expenses belong only to group cards, including requests from older clients.
    if p_document->>'groupId' is not null then return null;end if;
    select id into tx_id from public.transaction_record
        where "userId" = p_actor and "splitBill"->>'id' = p_document->>'id';
    if tx_id is not null then return tx_id; end if;
    perform 1 from public.wallet where id = p_wallet_id and "userId" = p_actor for update;
    if not found then raise exception 'Choose one of your own wallets.'; end if;
    insert into public.transaction_record("walletId", "userId", amount, type, note, date, "receiptImageUri", "groupExpenseId", "splitBill")
        values(p_wallet_id, p_actor, p_cents / 100.0, 'EXPENSE', 'Split bill: ' || (p_document->'receipt'->>'merchant'),
            coalesce((p_document->'receipt'->>'purchaseDate')::bigint, (extract(epoch from now()) * 1000)::bigint),
            p_document->'receipt'->'pages'->>0, p_expense_id, p_document)
        returning id into tx_id;
    update public.wallet set balance = balance - p_cents / 100.0 where id = p_wallet_id;
    return tx_id;
end;
$fn$;

create or replace function public.split_cancel_invitation(p_bill_id text, p_friend_id bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id();
begin
    if actor is null then raise exception 'Sign in to cancel an invitation.' using errcode = '42501'; end if;
    perform pg_advisory_xact_lock(hashtextextended(actor || ':' || p_bill_id, 0));
    if exists(select 1 from public.transaction_record where "userId" = actor and "splitBill"->>'id' = p_bill_id) then
        raise exception 'This bill is already saved. Its participants cannot be removed.';
    end if;
    update public.user_notification set status = 'cancelled', "isRead" = false, "isDismissed" = false,
        title = 'Bill invitation cancelled', message = 'This split bill invitation has been cancelled.'
        where "actorId" = actor and "billId" = p_bill_id and type = 'bill_invite' and status in ('pending','accepted')
        and (p_friend_id is null or "userId" = p_friend_id);
end;
$fn$;

create or replace function public.split_confirm_custom_payment(p_document_id text, p_person_id text, p_confirmed boolean)
returns void
language plpgsql security definer set search_path = '' as $fn$
begin perform public.split_confirm_custom_payment_v2(p_document_id,public.current_app_user_id(),p_person_id,p_confirmed);end;$fn$;

create or replace function public.split_confirm_custom_payment_v2(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean)
returns void
language plpgsql security definer set search_path = '' as $fn$
begin perform public.split_confirm_custom_payment_v3(p_document_id,p_owner_id,p_person_id,p_confirmed,(select id from public.wallet where "userId"=public.current_app_user_id() order by "isDefault" desc,id limit 1));end;$fn$;

create or replace function public.split_confirm_custom_payment_v3(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean, p_wallet_id bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();doc jsonb;tx public.transaction_record%rowtype;cents bigint;
begin
 doc:=public.split_custom_bill(p_document_id,p_owner_id);
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_document_id,0));
 select * into tx from public.transaction_record where "userId"=p_owner_id and "groupExpenseId" is null and "splitBill"->>'id'=p_document_id for update;
 if not found then raise exception 'This bill is no longer available.';end if;
 doc:=tx."splitBill";
 if not coalesce(p_confirmed,false) then raise exception 'Confirmed payment cannot be undone.';end if;
 -- Authorization is checked even on an idempotent retry.
 if actor is null or not exists(select 1 from jsonb_array_elements(doc->'people') p where p->>'id'=p_person_id and
  (p->>'userId'=actor::text or actor=p_owner_id and p->>'userId' is null)) then raise exception 'Only confirm your own App payment.' using errcode='42501';end if;
 if doc->'paidPeople'?p_person_id then return;end if;
 perform public.split_recent_payment_gate(doc,p_person_id);
 doc:=jsonb_set(doc,'{paidPeople}',(doc->'paidPeople')||jsonb_build_array(p_person_id));
 if actor<>p_owner_id then
  select (value->>'baseCents')::bigint into cents from jsonb_array_elements(public.split_bill_quote(doc)) where value->>'personId'='user:'||actor;
  perform public.split_bill_record_personal(actor,doc,null,p_wallet_id,cents);
 end if;
 update public.transaction_record set "splitBill"=doc where id=tx.id;
end;$fn$;

create or replace function public.split_confirm_group_payment(p_expense_id bigint, p_confirmed boolean)
returns void
language plpgsql security definer set search_path = '' as $fn$
begin perform public.split_confirm_group_payment_v2(p_expense_id,p_confirmed,null);end;$fn$;

create or replace function public.split_confirm_group_payment_v2(p_expense_id bigint, p_confirmed boolean, p_wallet_id bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();e public.group_expense%rowtype;cents bigint;settled boolean;payment jsonb;
begin
 select * into e from public.group_expense where id=p_expense_id for update;
 if actor is null or not found or not public.is_group_member(e."groupId") then raise exception 'This is not your bill.' using errcode='42501';end if;
 select "isSettled" into settled from public.expense_share where "groupExpenseId"=e.id and "userId"=actor;
 if not found then raise exception 'This is not your share.' using errcode='42501';end if;
 if e."splitBill" is not null then
  if not coalesce(p_confirmed,false) then raise exception 'Confirmed payment cannot be undone.';end if;
  if settled then return;end if;
  if p_wallet_id is not null then raise exception 'Group splits use your group card.';end if;
  perform public.split_recent_payment_gate(e."splitBill",'user:'||actor);
  select (value->>'baseCents')::bigint into cents from jsonb_array_elements(public.split_bill_quote(e."splitBill")) where value->>'personId'='user:'||actor;
  payment:=public.split_group_card_snapshot(e."groupId",actor,cents);
  update public.group_expense set "splitBill"="splitBill"||jsonb_build_object(
   'groupCardPayments',coalesce("splitBill"->'groupCardPayments','{}'::jsonb)||jsonb_build_object(actor::text,payment),
   'paidPeople',(select coalesce(jsonb_agg(distinct p),'[]'::jsonb) from jsonb_array_elements_text(
    coalesce("splitBill"->'paidPeople','[]'::jsonb)||jsonb_build_array('user:'||actor)) p))
   where id=e.id;
 end if;
 update public.expense_share set "isSettled"=coalesce(p_confirmed,false) where "groupExpenseId"=e.id and "userId"=actor;
end;$fn$;

create or replace function public.split_cover_lock_pairs(doc jsonb)
returns void
language plpgsql set search_path = '' as $fn$
declare pair text;
begin
 for pair in select distinct case when borrower like 'user:%'
   then least(split_part(payer,':',2)::bigint,split_part(borrower,':',2)::bigint)||':'||
        greatest(split_part(payer,':',2)::bigint,split_part(borrower,':',2)::bigint)
   else split_part(payer,':',2)||':'||borrower end as pair_key
  from jsonb_each_text(coalesce(doc->'coveredBy','{}')) as edges(borrower,payer)
  order by pair_key
 loop
  perform pg_advisory_xact_lock(hashtextextended('person-debt:'||pair,0));
 end loop;
end;$fn$;

create or replace function public.split_cover_plan(plan jsonb, people jsonb)
returns jsonb
language sql IMMUTABLE set search_path = '' as $fn$
 select coalesce(jsonb_object_agg(edges.borrower,edges.payer),'{}'::jsonb)
 from jsonb_each_text(coalesce(plan,'{}'::jsonb)) edges(borrower,payer)
 where exists(select 1 from jsonb_array_elements(people) p where p->>'id'=edges.borrower)
  and exists(select 1 from jsonb_array_elements(people) p where p->>'id'=edges.payer and p->>'userId' is not null);
$fn$;

create or replace function public.split_cover_record_debts(doc jsonb)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare
 edge record; opposite record; lender jsonb; borrower jsonb; detail jsonb;
 original jsonb; items jsonb; request uuid; lender_id bigint; borrower_id bigint;
 principal bigint; receipt_cents bigint; remaining bigint; applied bigint;
 owner_id bigint:=(doc->'receipt'->>'userId')::bigint; bill_id text:=doc->>'id';
 stamp bigint:=(extract(epoch from now())*1000)::bigint;
begin
 if coalesce(doc->'coveredBy','{}')='{}' then return;end if;
 original:=public.split_bill_quote(doc);
 for edge in select key as borrower_key,value as lender_key from jsonb_each_text(doc->'coveredBy') order by key loop
  select value into lender from jsonb_array_elements(doc->'people') where value->>'id'=edge.lender_key;
  select value into borrower from jsonb_array_elements(doc->'people') where value->>'id'=edge.borrower_key;
  select (value->>'baseCents')::bigint,(value->>'totalCents')::bigint into principal,receipt_cents
   from jsonb_array_elements(original) where value->>'personId'=edge.borrower_key;
  if lender is null or borrower is null or principal is null then
   raise exception 'The covered share changed. Review the latest split.' using errcode='40001';end if;
  if principal=0 then continue;end if;
  lender_id:=(lender->>'userId')::bigint;
  borrower_id:=(borrower->>'userId')::bigint;
  request:=gen_random_uuid();
  remaining:=principal;

  -- The payer funds the full share. Only the separate bilateral debt is offset.
  for opposite in select id,"financeDetail" as row_detail from public.user_notification
   where type='DEBT_LOAN' and "financeDetail"->'lender'->>'id'=edge.borrower_key
    and "financeDetail"->'borrower'->>'id'=edge.lender_key
    and ("financeDetail"->>'remainingCents')::bigint>0 order by "createdAt",id for update
  loop
   exit when remaining=0;
   applied:=least(remaining,(opposite.row_detail->>'remainingCents')::bigint);
   update public.user_notification set "financeDetail"=opposite.row_detail||jsonb_build_object(
    'remainingCents',(opposite.row_detail->>'remainingCents')::bigint-applied,
    'offsetCents',coalesce((opposite.row_detail->>'offsetCents')::bigint,0)+applied,'updatedAt',stamp,
    'events',coalesce(opposite.row_detail->'events','[]')||jsonb_build_array(jsonb_build_object(
     'id',request,'kind','OFFSET','cents',applied,'actorId',lender_id,'timestamp',stamp))) where id=opposite.id;
   remaining:=remaining-applied;
  end loop;
  select coalesce(jsonb_agg((item-'remainingCents')||jsonb_build_object('receiptCents',(item->>'totalCents')::bigint)
   order by (item->>'itemIndex')::integer),'[]'::jsonb) into items
   from jsonb_array_elements(public.split_debt_items(doc,edge.borrower_key)) i(item);
  detail:=jsonb_build_object(
   'id',request,'lender',lender,'borrower',borrower,'principalCents',principal,'remainingCents',remaining,
   'offsetCents',principal-remaining,'repaidCents',0,'ownerId',owner_id,'billId',bill_id,
   'merchant',coalesce(doc->'receipt'->>'merchant',''),'currency',doc->'receipt'->>'currency',
   'givenReceiptCents',receipt_cents,'principalReceiptCents',receipt_cents,'changeReceiptCents',0,
   'createdAt',stamp,'updatedAt',stamp,'recordOnly',true,'paidWithSplit',true,'items',items,
   'events',jsonb_build_array(jsonb_build_object('id',request,'kind','LEND','cents',principal,'actorId',lender_id,'timestamp',stamp)));
  insert into public.user_notification("userId","actorId",type,title,message,"billId","isRead","isDismissed","eventKey","financeDetail")
  values(lender_id,borrower_id,'DEBT_LOAN','Owed',borrower->>'name',bill_id,true,true,
   'debt-loan:'||lender_id||':'||request,detail);
 end loop;
end;$fn$;

create or replace function public.split_covered_without_card(doc jsonb, person text, cents bigint)
returns boolean
language sql IMMUTABLE set search_path = '' as $fn$
 select cents=0 and coalesce(doc->'coveredBy','{}'::jsonb)<>'{}'::jsonb;
$fn$;

create or replace function public.split_custom_bill(p_bill_id text, p_owner_id bigint)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint := public.current_app_user_id(); document jsonb;
begin
    if actor is null then raise exception 'Sign in to view this bill.' using errcode = '42501'; end if;
    select "splitBill" into document from public.transaction_record where "userId" = p_owner_id and "groupExpenseId" is null
        and "splitBill"->>'id' = p_bill_id and ("splitBill"->'receipt'->>'userId')::bigint = p_owner_id;
    if document is null then
        select "splitBill" into document from public.transaction_record where "userId" = actor and "groupExpenseId" is null
            and "splitBill"->>'id' = p_bill_id and ("splitBill"->'receipt'->>'userId')::bigint = p_owner_id;
    end if;
    if document is null or (actor <> p_owner_id and not exists(
        select 1 from public.user_notification where "actorId" = p_owner_id and "userId" = actor and "billId" = p_bill_id
        and type = 'bill_invite' and status = 'accepted'
    ) and not exists(select 1 from public.transaction_record where "userId" = actor and "splitBill"->>'id' = p_bill_id
        and ("splitBill"->'receipt'->>'userId')::bigint = p_owner_id)) then
        raise exception 'This bill is unavailable to your account.' using errcode = '42501';
    end if;
    return document;
end;
$fn$;

create or replace function public.split_dismiss_notification(p_notification_id bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
begin
    if public.current_app_user_id() is null then raise exception 'Sign in to dismiss notifications.' using errcode = '42501'; end if;
    update public.user_notification set "isDismissed" = true, "isRead" = true
        where id = p_notification_id and "userId" = public.current_app_user_id() and type like 'bill_%' and status <> 'pending';
    if not found then raise exception 'This notification cannot be dismissed.'; end if;
end;
$fn$;

create or replace function public.split_group_card_records_protect()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if current_user in('authenticated','anon') then
  if tg_op='INSERT' then
   if new."splitBill"?'groupCardPayments' then raise exception 'Use your group card confirmation.' using errcode='42501';end if;
  elsif new."splitBill"->'groupCardPayments' is distinct from old."splitBill"->'groupCardPayments' then
   raise exception 'Use your group card confirmation.' using errcode='42501';
  end if;
 end if;
 return new;
end;$fn$;

create or replace function public.split_group_card_snapshot(p_group_id bigint, p_actor bigint, p_cents bigint)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare card jsonb;
begin
 if p_actor is null or not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=p_actor) then
  raise exception 'This group card is unavailable to your account.' using errcode='42501';end if;
 select "groupCards"->'cards'->p_actor::text into card from public.group_table where id=p_group_id;
 if card is null then raise exception 'Set up your group card in Members before confirming this bill.';end if;
 return jsonb_build_object('groupId',p_group_id,'userId',p_actor,'cardName',card->>'name','color',card->>'color',
  'baseCents',p_cents,'confirmedAt',(extract(epoch from now())*1000)::bigint);
end;$fn$;

create or replace function public.split_guard_bill_notifications()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
    if current_user in ('authenticated', 'anon') then
        if tg_op = 'INSERT' then
            if new.type like 'bill_%' then raise exception 'Use the bill invitation functions.' using errcode = '42501'; end if;
        elsif tg_op = 'UPDATE' then
            if (old.type like 'bill_%' or new.type like 'bill_%') and
                (to_jsonb(new) - array['isRead','isDismissed']) is distinct from
                (to_jsonb(old) - array['isRead','isDismissed']) then
                raise exception 'Bill invitations can only be answered through their action.' using errcode = '42501';
            end if;
        elsif old.type like 'bill_%' then
            raise exception 'Dismiss bill notifications instead of deleting their acceptance record.' using errcode = '42501';
        end if;
    end if;
    if tg_op = 'DELETE' then return old; end if;
    return new;
end;
$fn$;

create or replace function public.split_guard_receipt_updates()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
    if current_user in ('authenticated','anon') and (old."splitBill" is not null or new."splitBill" is not null) and
        (new."splitBill" is distinct from old."splitBill" or new.amount is distinct from old.amount or
         new.type is distinct from old.type or new."userId" is distinct from old."userId" or
         new."groupExpenseId" is distinct from old."groupExpenseId" or new."receiptImageUri" is distinct from old."receiptImageUri") then
        raise exception 'Saved receipt split amounts and attachments cannot be rewritten.' using errcode = '42501';
    end if;
    return new;
end;
$fn$;

create or replace function public.split_invite_friend(p_bill_id text, p_friend_id bigint, p_title text)
returns bigint
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    notice_id bigint;
    sender_name text;
    old_status text;
begin
    if actor is null then raise exception 'Sign in to invite a friend.' using errcode = '42501'; end if;
    if coalesce(p_bill_id, '') !~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$' then raise exception 'Invalid bill invitation.'; end if;
    if actor = p_friend_id or not exists(select 1 from public.user_friend where "userId" = actor and "friendId" = p_friend_id) then
        raise exception 'Choose one of your current friends.';
    end if;
    perform pg_advisory_xact_lock(hashtextextended(actor || ':' || p_bill_id, 0));
    if exists(select 1 from public.transaction_record where "userId" = actor and "splitBill"->>'id' = p_bill_id) then
        raise exception 'This bill is already saved. Start a new bill to invite more people.';
    end if;
    select id, status into notice_id, old_status from public.user_notification
        where "actorId" = actor and "userId" = p_friend_id and "billId" = p_bill_id and type = 'bill_invite' for update;
    if old_status in ('pending','accepted') then return notice_id; end if;
    if (select count(*) from public.user_notification where "actorId" = actor and "billId" = p_bill_id
        and type = 'bill_invite' and status in ('pending','accepted')) >= 49 then raise exception 'This bill already has enough people.'; end if;
    select coalesce(nullif(btrim(name), ''), 'A friend') into sender_name from public.app_user where id = actor;
    if notice_id is null then
        insert into public.user_notification("userId", type, title, message, "actorId", status, "billId", "createdAt", "isRead", "isDismissed")
            values(p_friend_id, 'bill_invite', 'Split bill invitation',
                sender_name || ' invited you to join ' || left(coalesce(nullif(btrim(p_title), ''), 'a split bill'), 200) || '.',
                actor, 'pending', p_bill_id, (extract(epoch from now()) * 1000)::bigint, false, false)
            returning id into notice_id;
    else
        update public.user_notification set status = 'pending', title = 'Split bill invitation',
            message = sender_name || ' invited you to join ' || left(coalesce(nullif(btrim(p_title), ''), 'a split bill'), 200) || '.',
            "createdAt" = (extract(epoch from now()) * 1000)::bigint, "isRead" = false, "isDismissed" = false
            where id = notice_id;
    end if;
    return notice_id;
end;
$fn$;

create or replace function public.split_notify_ready()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare person jsonb;
begin
    if new."splitBill" is not null and new."groupExpenseId" is null and
        new."userId" = (new."splitBill"->'receipt'->>'userId')::bigint then
        for person in select value from jsonb_array_elements(new."splitBill"->'people') loop
            if person->>'userId' is not null and (person->>'userId')::bigint <> new."userId" then
                insert into public.user_notification("userId", type, title, message, "actorId", status, "billId", "createdAt", "isRead")
                    values((person->>'userId')::bigint, 'bill_ready', 'Your split bill is ready',
                        'View your share of ' || (new."splitBill"->'receipt'->>'merchant') || '.',
                        new."userId", 'info', new."splitBill"->>'id', (extract(epoch from now()) * 1000)::bigint, false);
            end if;
        end loop;
    end if;
    return new;
end;
$fn$;

create or replace function public.split_payment_quote(doc jsonb)
returns jsonb
language sql IMMUTABLE set search_path = '' as $fn$
 with shares as (select value from jsonb_array_elements(public.split_bill_quote(doc))),
 paid as (
  select coalesce(doc->'coveredBy'->>(value->>'personId'),value->>'personId') as payer,
   sum((value->>'baseCents')::bigint) as base, sum((value->>'totalCents')::bigint) as receipt
  from shares group by 1
 )
 select coalesce(jsonb_agg(value||jsonb_build_object('baseCents',coalesce(base,0),'totalCents',coalesce(receipt,0))),'[]')
 from shares left join paid on payer=(shares.value->>'personId');
$fn$;

create or replace function public.split_recent_can_enter(n user_notification, actor bigint)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare doc jsonb:=public.split_recent_document(n);entered boolean:=coalesce(n."splitSession"->'joined','[]'::jsonb)?actor::text;
begin
 if not public.split_session_access(n,actor,true) or n."splitSession"->>'status' not in('open','saved') then return false;end if;
 if n."actorId"=actor then return true;end if;
 if public.split_session_active_people(n) @> jsonb_build_array(actor) then return false;end if;
 if doc->'paidPeople'?('user:'||actor) then return false;end if;
 if entered or n."splitSession"->>'status'='saved' then
  return coalesce(public.split_recent_deadline(n,actor)>(extract(epoch from now())*1000)::bigint,false);
 end if;
 return exists(select 1 from public.user_notification i where i."actorId"=n."actorId" and i."userId"=actor and i."billId"=n."billId"
  and (i.type='bill_reminder' and i."createdAt">(extract(epoch from now())*1000)::bigint-60000 or (i.type='bill_invite' and (i.status='accepted' or i.status='pending' and i."createdAt">=(extract(epoch from now())*1000)::bigint-86400000))));
end;$fn$;

create or replace function public.split_recent_deadline(n user_notification, actor bigint)
returns bigint
language sql STABLE security definer set search_path = '' as $fn$
 select max("createdAt")+60000 from public.user_notification where type='bill_reminder'
 and "actorId"=n."actorId" and "userId"=actor and "billId"=n."billId"
 and "createdAt">coalesce((n."splitSession"->'enteredAt'->>actor::text)::bigint,-1);
$fn$;

create or replace function public.split_recent_document(n user_notification)
returns jsonb
language plpgsql STABLE security definer set search_path = '' as $fn$
declare doc jsonb; paid jsonb; expense_id bigint:=(n."splitSession"->'result'->>'groupExpenseId')::bigint;
begin
 if n."splitSession"->>'status'<>'saved' then return public.split_session_card_document(n);end if;
 if expense_id is not null then
  select "splitBill" into doc from public.group_expense where id=expense_id;
  select coalesce(jsonb_agg('user:'||"userId" order by "userId"),'[]'::jsonb) into paid
   from public.expense_share where "groupExpenseId"=expense_id and "isSettled";
  if doc is not null then return jsonb_set(doc,'{paidPeople}',paid);end if;
 else
  select "splitBill" into doc from public.transaction_record where "userId"=n."actorId" and "groupExpenseId" is null and "splitBill"->>'id'=n."billId" limit 1;
  if doc is not null then return doc;end if;
 end if;
 return n."splitSession"->'document';
end;$fn$;

create or replace function public.split_recent_final_payment()
returns trigger
language plpgsql set search_path = '' as $fn$
begin
 if tg_table_name='expense_share' then
  if exists(select 1 from public.group_expense where id=old."groupExpenseId" and "splitBill" is not null) then
   if old."isSettled" and not new."isSettled" then raise exception 'Confirmed payment cannot be undone.';end if;
   if old."isSettled" is distinct from new."isSettled" and current_user in('authenticated','anon') then raise exception 'Use your split payment action.' using errcode='42501';end if;
  end if;
 else
  if old."splitBill" is not null then
   if exists(select 1 from jsonb_array_elements_text(old."splitBill"->'paidPeople') p where not(new."splitBill"->'paidPeople'?p)) then raise exception 'Confirmed payment cannot be undone.';end if;
   if old."splitBill"->'paidPeople' is distinct from new."splitBill"->'paidPeople' and current_user in('authenticated','anon') then raise exception 'Use your split payment action.' using errcode='42501';end if;
  end if;
 end if;
 return new;
end;$fn$;

create or replace function public.split_recent_payment_gate(doc jsonb, person text)
returns void
language plpgsql STABLE security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();owner_id bigint:=(doc->'receipt'->>'userId')::bigint;n public.user_notification%rowtype;
begin
 if actor is null or not exists(select 1 from jsonb_array_elements(doc->'people') p where p->>'id'=person and
  (p->>'userId'=actor::text or actor=owner_id and p->>'userId' is null)) then raise exception 'Only confirm your own App payment.' using errcode='42501';end if;
 if actor=owner_id then return;end if;
 select * into n from public.user_notification where type='bill_session' and "actorId"=owner_id and "billId"=doc->>'id';
 if not found or not public.split_session_access(n,actor,false) or n."splitSession"->>'status' not in('open','saved') or
 not(coalesce(n."splitSession"->'enteredAt','{}'::jsonb)?actor::text or public.split_recent_can_enter(n,actor)) then raise exception 'Ask the host to Call you in. Rejoin is available for 60 seconds after each Call.' using errcode='42501';end if;
end;$fn$;

create or replace function public.split_remind_person(p_bill_id text, p_user_id bigint, p_title text, p_group_id bigint)
returns bigint
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;doc jsonb;sender text;notice_id bigint;
begin
 if actor is null or actor=p_user_id then raise exception 'Choose another participant.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(actor||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=actor and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) or n."splitSession"->>'status' not in('open','saved')
  or n."groupId" is distinct from p_group_id then raise exception 'Open your shared split before calling participants.' using errcode='42501';end if;
 n:=public.split_session_sync(n);doc:=public.split_recent_document(n);
 if public.split_session_active_people(n) @> jsonb_build_array(p_user_id) then
  raise exception 'This participant is already in the split.';end if;
 if p_group_id is not null then
  if not exists(select 1 from public.group_member where "groupId"=p_group_id and "userId"=p_user_id) then raise exception 'Choose a current group member.' using errcode='42501';end if;
 elsif not exists(select 1 from public.user_friend where "userId"=actor and "friendId"=p_user_id) or not exists(
  select 1 from public.user_notification where type='bill_invite' and "actorId"=actor and "userId"=p_user_id and "billId"=p_bill_id and status in('pending','accepted')) then
  raise exception 'Invite this friend first.' using errcode='42501';
 end if;
 if n."splitSession"->>'status'='saved' and not exists(select 1 from jsonb_array_elements(doc->'people') p where p->>'id'='user:'||p_user_id) then
  raise exception 'This member is not on the saved split.' using errcode='42501';end if;
 if doc->'paidPeople'?('user:'||p_user_id) then raise exception 'This participant has already confirmed payment.';end if;
 select coalesce(nullif(btrim(name),''),'The host') into sender from public.app_user where id=actor;
 insert into public.user_notification("userId",type,title,message,"actorId","groupId",status,"billId","createdAt","isRead")
 values(p_user_id,'bill_reminder','Join the split bill',sender||' called you to '||left(coalesce(p_title,'a split bill'),200)||'. Rejoin is open for 60 seconds.',
 actor,p_group_id,'info',p_bill_id,(extract(epoch from now())*1000)::bigint,false) returning id into notice_id;
 return notice_id;
end;$fn$;

create or replace function public.split_require_all_payments(doc jsonb)
returns void
language plpgsql STABLE security definer set search_path = '' as $fn$
declare person jsonb;missing text[]:='{}';owner_id bigint:=(doc->'receipt'->>'userId')::bigint;
 digest text:=md5(public.split_session_card_basis(doc)::text);group_id bigint:=(doc->>'groupId')::bigint;
begin
 if owner_id is distinct from public.current_app_user_id() then raise exception 'Only the host can save this split.' using errcode='42501';end if;
 for person in select value from jsonb_array_elements(doc->'people') loop
  if not(coalesce(doc->'paidPeople','[]'::jsonb)?(person->>'id')) or
   (person->>'userId' is not null and ((person->>'userId')::bigint<>owner_id or coalesce(doc->'coveredBy','{}')<>'{}')
    and not exists(
    select 1 from public.user_notification a where a.type='bill_card_approval' and a."actorId"=owner_id
    and a."billId"=doc->>'id' and a."userId"=(person->>'userId')::bigint and a.status='accepted'
    and a."splitSession"->>'basis'=digest and
    (group_id is null and a."splitSession"->>'groupId' is null or a."splitSession"->>'groupId'=group_id::text))) then
   missing:=array_append(missing,coalesce(nullif(btrim(person->>'name'),''),'Participant'));
  end if;
 end loop;
 if cardinality(missing)>0 then raise exception 'Waiting for payment confirmation: %',array_to_string(missing,', ');end if;
end;$fn$;

create or replace function public.split_respond_invitation(p_notification_id bigint, p_accept boolean)
returns text
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    notice public.user_notification%rowtype;
    person_name text;
    result text;
begin
    if actor is null then raise exception 'Sign in to respond.' using errcode = '42501'; end if;
    select * into notice from public.user_notification where id = p_notification_id and type = 'bill_invite' and "userId" = actor;
    if not found then raise exception 'This is not your invitation.' using errcode = '42501'; end if;
    perform pg_advisory_xact_lock(hashtextextended(notice."actorId" || ':' || notice."billId", 0));
    select * into notice from public.user_notification where id = p_notification_id for update;
    if notice.status <> 'pending' then return notice.status; end if;
    if notice."createdAt" < (extract(epoch from now()) * 1000)::bigint - 86400000 or
       not exists(select 1 from public.user_friend where "userId" = actor and "friendId" = notice."actorId") or
       exists(select 1 from public.transaction_record where "userId" = notice."actorId" and "splitBill"->>'id' = notice."billId") then
        update public.user_notification set status = 'expired', "isRead" = true where id = notice.id;
        return 'expired';
    end if;
    result := case when coalesce(p_accept, false) then 'accepted' else 'declined' end;
    update public.user_notification set status = result, "isRead" = true where id = notice.id;
    select coalesce(nullif(btrim(name), ''), 'Your friend') into person_name from public.app_user where id = actor;
    insert into public.user_notification("userId", type, title, message, "actorId", status, "billId", "createdAt", "isRead")
        values(notice."actorId", 'bill_reply',
            case when p_accept then 'Bill invitation accepted' else 'Bill invitation declined' end,
            person_name || case when p_accept then ' joined your split bill.' else ' declined your split bill invitation.' end,
            actor, result, notice."billId", (extract(epoch from now()) * 1000)::bigint, false);
    return result;
end;
$fn$;

create or replace function public.split_save_receipt_confirmed_core(p_document jsonb, p_wallet_id bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare
    actor bigint := public.current_app_user_id();
    group_id bigint := (p_document->>'groupId')::bigint;
    document_id text := p_document->>'id';
    person jsonb;
    card jsonb;
    quote jsonb;
    share jsonb;
    expense_id bigint;
    tx_id bigint;
    existing jsonb;
    own_cents bigint;
    path text;
    paid jsonb := coalesce(p_document->'paidPeople', '[]'::jsonb);
begin
    if actor is null then raise exception 'Sign in before saving a split bill.' using errcode = '42501'; end if;
    if octet_length(p_document::text) > 2000000 then raise exception 'This bill is too large.'; end if;
    quote := public.split_payment_quote(p_document);
    if (p_document->'receipt'->>'userId')::bigint is distinct from actor or
       (select count(*) from jsonb_array_elements(p_document->'people') where value->>'id' = 'user:' || actor) <> 1 then
        raise exception 'The bill must include your account.' using errcode = '42501';
    end if;
    if jsonb_typeof(paid) is distinct from 'array' then raise exception 'Invalid payment confirmations.'; end if;
    if exists(select 1 from jsonb_array_elements_text(paid) p where not exists(
        select 1 from jsonb_array_elements(p_document->'people') u where u.value->>'id' = p.value)) then
        raise exception 'Invalid payment confirmations.';
    end if;
    if group_id is not null and not public.is_group_member(group_id) then
        raise exception 'You are no longer a member of this group.' using errcode = '42501';
    end if;
    for person in select value from jsonb_array_elements(p_document->'people') loop
        if group_id is not null then
            if person->>'userId' is null or not exists(select 1 from public.group_member
                where "groupId" = group_id and "userId" = (person->>'userId')::bigint) then
                raise exception 'Group membership changed. Review the people on this bill.';
            end if;
        elsif person->>'userId' is not null and (person->>'userId')::bigint <> actor and not exists(
            select 1 from public.user_friend where "userId" = actor and "friendId" = (person->>'userId')::bigint
        ) then raise exception 'Choose one of your current friends or add a guest.'; end if;
    end loop;
    if group_id is not null and exists(select 1 from jsonb_array_elements_text(paid) p where p.value <> 'user:' || actor) then
        raise exception 'You can confirm only your own payment.' using errcode = '42501';
    end if;
    if jsonb_typeof(p_document->'receipt'->'pages') is distinct from 'array' or
       jsonb_typeof(p_document->'receipt'->'originalPages') is distinct from 'array' then
        raise exception 'Add a receipt photo.';
    end if;
    if jsonb_array_length(p_document->'receipt'->'pages') > 20 or
       jsonb_array_length(p_document->'receipt'->'originalPages') > 20 or
       (jsonb_array_length(p_document->'receipt'->'pages') = 0 and
        coalesce(p_document->'receipt'->>'sourceUrl', '') !~ '^https?://') then raise exception 'Add a receipt photo.'; end if;
    for path in select value from jsonb_array_elements_text(p_document->'receipt'->'pages')
        union all select value from jsonb_array_elements_text(p_document->'receipt'->'originalPages') where value <> '' loop
        if coalesce(path, '') not like 'receipt/' || actor || '/' || document_id || '-%' or path ~ '\.\.' then
            raise exception 'A receipt photo does not belong to this bill.' using errcode = '42501';
        end if;
    end loop;
    select (value->>'baseCents')::bigint into own_cents from jsonb_array_elements(quote)
        where value->>'personId' = 'user:' || actor;
    if group_id is not null then
        if not public.split_covered_without_card(p_document,'user:'||actor,own_cents) then
            card:=public.split_group_card_snapshot(group_id,actor,0);
        end if;
        p_document:=jsonb_set(p_document-'groupCardPayments','{receipt}',(p_document->'receipt')||jsonb_build_object('walletId',null,'wallet',card->>'cardName'));
        if paid?('user:'||actor) and card is not null then
            p_document:=p_document||jsonb_build_object('groupCardPayments',jsonb_build_object(actor::text,public.split_group_card_snapshot(group_id,actor,own_cents)));
        end if;
    end if;
    perform pg_advisory_xact_lock(hashtextextended(actor || ':' || document_id, 0));
    if group_id is not null then
        select id, "splitBill" into expense_id, existing from public.group_expense
            where "paidBy" = actor and "splitBill"->>'id' = document_id;
    else
        select id, "splitBill" into tx_id, existing from public.transaction_record
            where "userId" = actor and "splitBill"->>'id' = document_id;
    end if;
    if existing is not null then
        if (group_id is null and existing is distinct from p_document) or (group_id is not null and public.split_session_card_basis(existing) is distinct from public.split_session_card_basis(p_document)) then raise exception 'This bill was already saved with different details. Reopen the saved bill.'; end if;
        if group_id is not null then select id into tx_id from public.transaction_record where "userId" = actor and "groupExpenseId" = expense_id; end if;
        return jsonb_build_object('groupExpenseId', expense_id, 'transactionId', tx_id);
    end if;
    if group_id is not null then
        insert into public.group_expense("groupId", "paidBy", amount, description, date, "splitType", "splitBill")
            values(group_id, actor, (select sum((value->>'baseCents')::bigint) / 100.0 from jsonb_array_elements(quote)),
                p_document->'receipt'->>'merchant', (p_document->'receipt'->>'purchaseDate')::bigint, 'EXACT', p_document)
            returning id into expense_id;
        for share in select value from jsonb_array_elements(quote) loop
            insert into public.expense_share("groupExpenseId", "userId", "amountOwed", "isSettled")
                values(expense_id, split_part(share->>'personId', ':', 2)::bigint,
                    (share->>'baseCents')::bigint / 100.0, paid ? (share->>'personId'));
        end loop;
    end if;
    if not public.split_covered_without_card(p_document,'user:'||actor,own_cents) then
        tx_id := public.split_bill_record_personal(actor, p_document, expense_id, p_wallet_id, own_cents);
    end if;
    return jsonb_build_object('groupExpenseId', expense_id, 'transactionId', tx_id);
end;
$fn$;

create or replace function public.split_session_access(n user_notification, actor bigint, allow_pending boolean)
returns boolean
language sql STABLE security definer set search_path = '' as $fn$
 select actor is not null and n.type='bill_session' and (
 (n."groupId" is null and n."actorId"=actor) or
 (n."groupId" is not null and exists(select 1 from public.group_member where "groupId"=n."groupId" and "userId"=actor)) or
 (n."groupId" is null and exists(select 1 from public.user_friend where "userId"=n."actorId" and "friendId"=actor)
 and exists(select 1 from public.user_notification i where i.type='bill_invite' and i."actorId"=n."actorId"
 and i."userId"=actor and i."billId"=n."billId" and
 (i.status='accepted' or (allow_pending and i.status='pending' and i."createdAt">=(extract(epoch from now())*1000)::bigint-86400000)))));
$fn$;

create or replace function public.split_session_active_people(n user_notification)
returns jsonb
language sql STABLE security definer set search_path = '' as $fn$
 with actors as (
  select key::bigint actor from jsonb_each(coalesce(n."splitSession"->'activeClients','{}'::jsonb)) a
   where exists(select 1 from jsonb_each(a.value) client where client.value::text::bigint>(extract(epoch from now())*1000)::bigint-20000)
  union
  select key::bigint from jsonb_each(coalesce(n."splitSession"->'entryLease','{}'::jsonb))
   where value::text::bigint>(extract(epoch from now())*1000)::bigint-20000
 )
 select coalesce(jsonb_agg(actor order by actor),'[]'::jsonb) from actors where
 public.split_session_access(n,actor,false) and exists(
  select 1 from jsonb_array_elements(n."splitSession"->'document'->'people') p where p->>'userId'=actor::text);
$fn$;

create or replace function public.split_session_assign(p_owner_id bigint, p_bill_id text, p_item integer, p_person text, p_undo boolean, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;actor bigint:=public.current_app_user_id();doc jsonb;parts jsonb;part jsonb;
 qty numeric;remaining numeric;position_value integer; requests jsonb;
begin
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 n:=public.split_session_sync(n);
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
 if not (n."splitSession"->'joined'?actor::text) then raise exception 'Join this split before assigning items.';end if;
 if actor<>p_owner_id and p_person<>'user:'||actor then raise exception 'Choose your own avatar to change your items.' using errcode='42501';end if;
 if p_request is null then raise exception 'A request id is required.';end if;
 if n."splitSession"->'requests'?p_request::text then return public.split_session_event(n);end if;
 doc:=n."splitSession"->'document';parts:=doc->'portions';
 if p_item is null or p_item<0 or p_item>=jsonb_array_length(doc->'receipt'->'items') or not exists(
  select 1 from jsonb_array_elements(doc->'people') where value->>'id'=p_person) then raise exception 'Choose a person and receipt item.';end if;
 select value,(ordinality-1)::integer into part,position_value from jsonb_array_elements(parts) with ordinality
  where (value->>'itemIndex')::integer=p_item and value->'people'=jsonb_build_array(p_person) order by ordinality desc limit 1;
 if coalesce(p_undo,false) then
  if part is null then raise exception 'This person has no assignment to undo.';end if;
  qty:=(part->>'quantity')::numeric-least(1,(part->>'quantity')::numeric);
  if qty=0 then parts:=parts-position_value;else parts:=jsonb_set(parts,array[position_value::text,'quantity'],to_jsonb(qty::text));end if;
 else
  select (doc->'receipt'->'items'->p_item->>'quantity')::numeric-coalesce(sum((value->>'quantity')::numeric),0)
   into remaining from jsonb_array_elements(parts) where (value->>'itemIndex')::integer=p_item;
  if remaining<=0 then raise exception 'This item is fully assigned.';end if;
  qty:=least(1,remaining);
  if part is null then parts:=parts||jsonb_build_array(jsonb_build_object('id',p_request::text,'itemIndex',p_item,'quantity',qty::text,'people',jsonb_build_array(p_person)));
  else parts:=jsonb_set(parts,array[position_value::text,'quantity'],to_jsonb(((part->>'quantity')::numeric+qty)::text));end if;
 end if;
 if jsonb_array_length(parts)>500 then raise exception 'This split has too many assignments.';end if;
 doc:=doc||jsonb_build_object('portions',parts,'paidPeople','[]'::jsonb);
 requests:=(n."splitSession"->'requests')||jsonb_build_array(p_request::text);
 if jsonb_array_length(requests)>20000 then raise exception 'This split has too many changes. Save it or start another split.';end if;
 update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',doc,'requests',requests,
  'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_can_read_photo(object_name text)
returns boolean
language sql STABLE security definer set search_path = '' as $fn$
 select exists(select 1 from public.user_notification n where n.type='bill_session'
 and n."splitSession"->>'status' in ('open','saved') and public.split_session_access(n,public.current_app_user_id(),false)
 and ((n."splitSession"->'document'->'receipt'->'pages')?object_name or (n."splitSession"->'document'->'receipt'->'originalPages')?object_name));
$fn$;

create or replace function public.split_session_card_basis(doc jsonb)
returns jsonb
language sql IMMUTABLE set search_path = '' as $fn$
 select public.split_session_card_basis_default(doc)||case
 when coalesce(doc->>'allocationMode','DEFAULT')='DEFAULT' then '{}'::jsonb
 else jsonb_build_object('allocationMode',doc->>'allocationMode','percentages',coalesce(doc->'percentages','{}'::jsonb)) end
 ||case when coalesce(doc->'coveredBy','{}'::jsonb)='{}'::jsonb then '{}'::jsonb
 else jsonb_build_object('coveredBy',doc->'coveredBy') end;
$fn$;

create or replace function public.split_session_card_basis_default(doc jsonb)
returns jsonb
language sql IMMUTABLE set search_path = '' as $fn$
 select jsonb_build_object('id',doc->>'id','groupId',doc->'groupId','exchangeRate',doc->>'exchangeRate',
 'receipt',jsonb_build_object('merchant',doc->'receipt'->>'merchant','currency',doc->'receipt'->>'currency',
 'total',doc->'receipt'->>'total','pages',coalesce(doc->'receipt'->'pages','[]'::jsonb),
 'sourceUrl',doc->'receipt'->'sourceUrl','items',(select coalesce(jsonb_agg(jsonb_build_object(
 'name',value->>'name','quantity',value->>'quantity','amount',value->>'amount') order by ordinality),'[]'::jsonb)
 from jsonb_array_elements(doc->'receipt'->'items') with ordinality)),
 'people',(select coalesce(jsonb_agg(value->>'id' order by ordinality),'[]'::jsonb) from jsonb_array_elements(doc->'people') with ordinality),
 'portions',(select coalesce(jsonb_agg(jsonb_build_object('itemIndex',(value->>'itemIndex')::integer,
 'quantity',value->>'quantity','people',value->'people') order by ordinality),'[]'::jsonb)
 from jsonb_array_elements(doc->'portions') with ordinality));
$fn$;

create or replace function public.split_session_card_document(n user_notification)
returns jsonb
language sql STABLE security definer set search_path = '' as $fn$
 select jsonb_set(n."splitSession"->'document','{paidPeople}',(
 select coalesce(jsonb_agg(person->>'id' order by position),'[]'::jsonb)
 from jsonb_array_elements(n."splitSession"->'document'->'people') with ordinality people(person,position)
 left join public.user_notification approval on approval.type='bill_card_approval' and approval."actorId"=n."actorId"
  and approval."billId"=n."billId" and approval."userId"=(person->>'userId')::bigint
 where (approval.id is null and (person->>'userId' is null or (person->>'userId')::bigint=n."actorId" or n."splitSession"->>'status'='saved')
 and (n."splitSession"->'document'->'paidPeople')?(person->>'id')) or
 (approval.status='accepted' and (n."groupId" is null and approval."splitSession"->>'groupId' is null or approval."splitSession"->>'groupId'=n."groupId"::text) and approval."splitSession"->>'basis'=md5(public.split_session_card_basis(n."splitSession"->'document')::text))));
$fn$;

create or replace function public.split_session_close(p_bill_id text)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;actor bigint:=public.current_app_user_id();
begin
 if actor is null then raise exception 'Sign in to end a split.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(actor||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=actor and "billId"=p_bill_id for update;
 if not found then raise exception 'Only the host can end this split.' using errcode='42501';end if;
 if n."splitSession"->>'status'='open' then
  perform public.split_cancel_invitation(p_bill_id,null);
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('status','closed','revision',("splitSession"->>'revision')::bigint+1) where id=n.id;
 end if;
end;$fn$;

create or replace function public.split_session_confirm_card(p_owner_id bigint, p_bill_id text, p_wallet_id bigint, p_confirmed boolean, p_basis jsonb)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;
 doc jsonb;paid jsonb;cents bigint;digest text;old public.user_notification%rowtype;payment jsonb;
begin
 if actor is null then raise exception 'Sign in to confirm your payment.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 n:=public.split_session_sync(n);
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
 if not(n."splitSession"->'joined'?actor::text) then raise exception 'Join this split before confirming payment.';end if;
 doc:=public.split_session_card_document(n);
 if not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||actor) then
  raise exception 'Only App participants can use their own cards.' using errcode='42501';
 end if;
 select * into old from public.user_notification where type='bill_card_approval' and "actorId"=p_owner_id and "userId"=actor and "billId"=p_bill_id for update;
 if coalesce(p_confirmed,false) then
  if p_basis is distinct from public.split_session_card_basis(doc) then
   raise exception 'The split changed. Review your latest amount before confirming.' using errcode='40001';end if;
  select (value->>'baseCents')::bigint into cents from jsonb_array_elements(public.split_payment_quote(doc))
   where value->>'personId'='user:'||actor;
  digest:=md5(public.split_session_card_basis(doc)::text);
  if public.split_covered_without_card(doc,'user:'||actor,cents) then
   payment:=jsonb_build_object('groupId',n."groupId",'baseCents',0,'basis',digest);
  elsif n."groupId" is not null then
   if p_wallet_id is not null then raise exception 'Group splits use your group card.';end if;
   payment:=public.split_group_card_snapshot(n."groupId",actor,cents)||jsonb_build_object('basis',digest);
  else
   perform 1 from public.wallet where id=p_wallet_id and "userId"=actor for update;
   if not found then raise exception 'Choose one of your own payment cards.' using errcode='42501';end if;
   payment:=jsonb_build_object('walletId',p_wallet_id,'baseCents',cents,'basis',digest);
  end if;
  if old.id is not null and old.status='accepted' and old."splitSession"->>'basis'=digest
    and old."splitSession"-'confirmedAt'=payment-'confirmedAt' then return public.split_session_event(n);end if;
  if old.id is null then
   insert into public.user_notification("userId","actorId",type,title,message,status,"billId","groupId","isRead","isDismissed","splitSession")
   values(actor,p_owner_id,'bill_card_approval','','','accepted',p_bill_id,n."groupId",true,true,
    payment);
  else update public.user_notification set status='accepted',"isRead"=true,"isDismissed"=true,
   "splitSession"=payment where id=old.id;
  end if;
 else
  update public.user_notification set status='cancelled' where id=old.id;
 end if;
 select coalesce(jsonb_agg(value),'[]'::jsonb) into paid from jsonb_array_elements_text(doc->'paidPeople') where value<>'user:'||actor;
 if coalesce(p_confirmed,false) then paid:=paid||jsonb_build_array('user:'||actor);end if;
 doc:=doc||jsonb_build_object('paidPeople',paid);
 update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',doc,
  'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_cover_share(p_owner_id bigint, p_bill_id text, p_person text, p_basis jsonb)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;
 doc jsonb;plan jsonb;own text:='user:'||actor;existing text;
begin
 if actor is null or p_person is null or p_person=own then
  raise exception 'Choose another participant.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false)
  or not(coalesce(n."splitSession"->'joined','[]')?actor::text) then
  raise exception 'Join this split before covering a share.' using errcode='42501';end if;
 n:=public.split_session_sync(n);
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;

 if exists(select 1 from public.transaction_record
  where "splitBill"->>'id'=p_bill_id and "splitBill"->'receipt'->>'userId'=p_owner_id::text)
  or exists(select 1 from public.group_expense where "paidBy"=p_owner_id and "splitBill"->>'id'=p_bill_id) then
  raise exception 'This split has already been recorded.' using errcode='40001';end if;
 doc:=public.split_session_card_document(n);
 plan:=coalesce(doc->'coveredBy','{}'::jsonb);
 existing:=plan->>p_person;
 if existing=own then return public.split_session_event(n);end if;
 if existing is not null then raise exception 'This share already has a payer.' using errcode='40001';end if;
 if p_basis is distinct from public.split_session_card_basis(doc) then
  raise exception 'The split changed. Review the latest share.' using errcode='40001';end if;
 if not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'=own)
  or not exists(select 1 from jsonb_array_elements(public.split_bill_quote(doc))
   where value->>'personId'=p_person and (value->>'baseCents')::bigint>0) then
  raise exception 'Choose a participant with an assigned share.' using errcode='22023';end if;

 doc:=doc||jsonb_build_object('coveredBy',plan||jsonb_build_object(p_person,own),'paidPeople','[]'::jsonb);
 update public.user_notification set "splitSession"="splitSession"||jsonb_build_object(
  'document',doc,'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_event(n user_notification)
returns jsonb
language sql STABLE security definer set search_path = '' as $fn$
 select jsonb_build_object('ownerId',n."actorId",'billId',n."billId",
 'revision',(n."splitSession"->>'revision')::bigint,'document',public.split_recent_document(n),
 'status',n."splitSession"->>'status','joined',coalesce(n."splitSession"->'joined','[]'::jsonb)?public.current_app_user_id()::text,
 'groupExpenseId',n."splitSession"->'result'->'groupExpenseId','transactionId',n."splitSession"->'result'->'transactionId',
 'rejoinUntil',public.split_recent_deadline(n,public.current_app_user_id()),'serverNow',(extract(epoch from now())*1000)::bigint,
 'activePeople',public.split_session_active_people(n),
 'callWindows',case when n."actorId"=public.current_app_user_id() then
 (select coalesce(jsonb_object_agg(a."userId"::text,a.deadline),'{}'::jsonb) from
  (select distinct "userId",public.split_recent_deadline(n,"userId") deadline from public.user_notification
   where type='bill_reminder' and "actorId"=n."actorId" and "billId"=n."billId") a
  where a.deadline is not null and not(public.split_session_active_people(n) @> jsonb_build_array(a."userId")))
 else '{}'::jsonb end,
 'ownPayment',(select jsonb_build_object('walletId',(a."splitSession"->>'walletId')::bigint,'groupId',(a."splitSession"->>'groupId')::bigint,'cardName',a."splitSession"->>'cardName','baseCents',(a."splitSession"->>'baseCents')::bigint,'confirmed',true)
 from public.user_notification a where a.type='bill_card_approval' and a."actorId"=n."actorId" and a."billId"=n."billId"
 and a."userId"=public.current_app_user_id() and a.status='accepted'
 and (n."groupId" is null and a."splitSession"->>'groupId' is null or a."splitSession"->>'groupId'=n."groupId"::text) and a."splitSession"->>'basis'=md5(public.split_session_card_basis(n."splitSession"->'document')::text)));
$fn$;

create or replace function public.split_session_hide(p_owner_id bigint, p_bill_id text)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;doc jsonb;
begin
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 doc:=public.split_recent_document(n);
 if n."splitSession"->>'status'<>'saved' or exists(select 1 from jsonb_array_elements(doc->'people') p where not(doc->'paidPeople'?(p->>'id'))) then
  raise exception 'Complete all payments before removing this recent split.';end if;
 if not(coalesce(n."splitSession"->'hiddenFrom','[]'::jsonb)?actor::text) then
  update public.user_notification set "splitSession"=jsonb_set("splitSession",'{hiddenFrom}',coalesce("splitSession"->'hiddenFrom','[]'::jsonb)||jsonb_build_array(actor::text)) where id=n.id;
 end if;
end;$fn$;

create or replace function public.split_session_interaction_policy()
returns text
language sql STABLE set search_path = '' as $fn$ select 'presence_and_complete_payments'; $fn$;

create or replace function public.split_session_join(p_owner_id bigint, p_bill_id text)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;actor bigint:=public.current_app_user_id();inv bigint;
begin
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,true) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 if not public.split_recent_can_enter(n,actor) then raise exception 'Ask the host to Call you in. Rejoin is available for 60 seconds after each Call.' using errcode='42501';end if;
 if n."groupId" is null and actor<>p_owner_id then
  select id into inv from public.user_notification where type='bill_invite' and "actorId"=p_owner_id and "userId"=actor and "billId"=p_bill_id and status='pending';
  if inv is not null then perform public.split_respond_invitation(inv,true);end if;
 end if;
 n:=public.split_session_sync(n);
 if not(coalesce(n."splitSession"->'joined','[]'::jsonb)?actor::text) then
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('joined',("splitSession"->'joined')||jsonb_build_array(actor::text),
   'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 end if;
 update public.user_notification set "splitSession"="splitSession"||jsonb_build_object(
  'enteredAt',coalesce("splitSession"->'enteredAt','{}'::jsonb)||jsonb_build_object(actor::text,(extract(epoch from now())*1000)::bigint),
  'entryLease',coalesce("splitSession"->'entryLease','{}'::jsonb)||jsonb_build_object(actor::text,(extract(epoch from now())*1000)::bigint))
  where id=n.id returning * into n;
 update public.user_notification set "isRead"=true where "actorId"=p_owner_id and "userId"=actor and "billId"=p_bill_id
  and type in('bill_invite','bill_reminder','bill_ready');
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_leave(p_owner_id bigint, p_bill_id text)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;
begin
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 update public.user_notification set "splitSession"=jsonb_set("splitSession",'{entryLease}',
  coalesce("splitSession"->'entryLease','{}'::jsonb)-actor::text) where id=n.id returning * into n;
 if actor=p_owner_id or public.split_session_active_people(n) @> jsonb_build_array(actor) then return;end if;
 update public.user_notification set "splitSession"=jsonb_set("splitSession",'{enteredAt}',
  coalesce("splitSession"->'enteredAt','{}'::jsonb)-actor::text) where id=n.id;
end;$fn$;

create or replace function public.split_session_list()
returns TABLE("ownerId" bigint, "billId" text, title text, "ownerName" text, joined boolean, "groupId" bigint, "updatedAt" bigint, status text, "ownConfirmed" boolean, "allConfirmed" boolean, "canJoin" boolean, "rejoinUntil" bigint, "serverNow" bigint, unread boolean, inside boolean)
language sql STABLE security definer set search_path = '' as $fn$
 select n."actorId",n."billId",d.doc->'receipt'->>'merchant',coalesce(nullif(btrim(u.name),''),'Host'),
 coalesce(n."splitSession"->'joined','[]'::jsonb)?public.current_app_user_id()::text,n."groupId",n."createdAt",n."splitSession"->>'status',
 d.doc->'paidPeople'?('user:'||public.current_app_user_id()),
 n."splitSession"->>'status'='saved' and not exists(select 1 from jsonb_array_elements(d.doc->'people') p where not(d.doc->'paidPeople'?(p->>'id'))),
 public.split_recent_can_enter(n,public.current_app_user_id()),public.split_recent_deadline(n,public.current_app_user_id()),(extract(epoch from now())*1000)::bigint,
 exists(select 1 from public.user_notification i where i."actorId"=n."actorId" and i."userId"=public.current_app_user_id()
  and i."billId"=n."billId" and i.type in('bill_invite','bill_reminder','bill_ready')
  and not coalesce(i."isRead",false) and not coalesce(i."isDismissed",false)
  and coalesce(i.status,'info') not in('declined','cancelled','expired')),
 public.split_session_active_people(n) @> jsonb_build_array(public.current_app_user_id())
 from public.user_notification n join public.app_user u on u.id=n."actorId"
 cross join lateral(select public.split_recent_document(n) doc) d
 where n.type='bill_session' and n."splitSession"->>'status' in('open','saved')
 and not(coalesce(n."splitSession"->'hiddenFrom','[]'::jsonb)?public.current_app_user_id()::text)
 and public.split_session_access(n,public.current_app_user_id(),true)
 and (n."actorId"=public.current_app_user_id() or coalesce(n."splitSession"->'joined','[]'::jsonb)?public.current_app_user_id()::text
 or exists(select 1 from public.user_notification i where i."actorId"=n."actorId" and i."userId"=public.current_app_user_id() and i."billId"=n."billId" and i.type in('bill_invite','bill_reminder') and i.status not in('declined','cancelled','expired')))
 order by n."createdAt" desc,n.id desc;
$fn$;

create or replace function public.split_session_presence(p_owner_id bigint, p_bill_id text, p_client_id uuid, p_active boolean)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;clients jsonb;session jsonb;
 stamp bigint:=(extract(epoch from now())*1000)::bigint;
begin
 if actor is null or p_client_id is null then raise exception 'Sign in to enter this split.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) or n."splitSession"->>'status' not in('open','saved') then
  raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 if coalesce(p_active,false) and (not(coalesce(n."splitSession"->'joined','[]'::jsonb)?actor::text)
  or actor<>p_owner_id and not(coalesce(n."splitSession"->'enteredAt','{}'::jsonb)?actor::text)) then
  raise exception 'Join this split before entering its page.' using errcode='42501';end if;
 select coalesce(jsonb_object_agg(key,value),'{}'::jsonb) into clients
 from jsonb_each(coalesce(n."splitSession"->'activeClients'->actor::text,'{}'::jsonb))
 where value::text::bigint>stamp-20000 and key<>p_client_id::text;
 if coalesce(p_active,false) then clients:=clients||jsonb_build_object(p_client_id::text,stamp);end if;
 session:=n."splitSession"||jsonb_build_object('activeClients',
  coalesce(n."splitSession"->'activeClients','{}'::jsonb)||jsonb_build_object(actor::text,clients),
  'entryLease',coalesce(n."splitSession"->'entryLease','{}'::jsonb)-actor::text);
 if coalesce(p_active,false) then session:=session||jsonb_build_object('enteredAt',
  coalesce(session->'enteredAt','{}'::jsonb)||jsonb_build_object(actor::text,stamp));end if;
 update public.user_notification set "splitSession"=session where id=n.id;
end;$fn$;

create or replace function public.split_session_publish(p_document jsonb, p_revision bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype; gid bigint:=(p_document->>'groupId')::bigint;
begin
 if actor is null then raise exception 'Sign in to share a split.' using errcode='42501';end if;
 p_document:=p_document-'coveredBy';
 perform public.split_session_validate(p_document,actor);
 if gid is not null and not public.is_group_member(gid) then raise exception 'This is not your group.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(actor||':'||(p_document->>'id'),0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=actor and "billId"=p_document->>'id' for update;
 if found then
  if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
  n:=public.split_session_sync(n);
  if p_revision is distinct from (n."splitSession"->>'revision')::bigint then raise exception 'The split changed. Refresh and try again.' using errcode='40001';end if;
  if gid is distinct from n."groupId" then raise exception 'Start another split to change its group.';end if;
  if n."splitSession"->'document'?'coveredBy' then
   p_document:=p_document||jsonb_build_object('coveredBy',
    public.split_cover_plan(n."splitSession"->'document'->'coveredBy',p_document->'people'));
  end if;
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',p_document,
   'revision',("splitSession"->>'revision')::bigint+1),"createdAt"=(extract(epoch from now())*1000)::bigint
   where id=n.id returning * into n;
 else
  if p_revision is not null then raise exception 'This split is no longer available.';end if;
  insert into public.user_notification("userId","actorId",type,title,message,status,"billId","groupId","isRead","isDismissed","createdAt","splitSession")
   values(actor,actor,'bill_session','Shared split','', 'info',p_document->>'id',gid,true,true,(extract(epoch from now())*1000)::bigint,
    jsonb_build_object('revision',1,'status','open','document',p_document,'joined',jsonb_build_array(actor::text),'requests','[]'::jsonb))
   returning * into n;
 end if;
 n:=public.split_session_sync(n);
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_read(p_owner_id bigint, p_bill_id text)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;
begin
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,public.current_app_user_id(),false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 n:=public.split_session_sync(n);
 update public.user_notification set "isRead"=true where "actorId"=p_owner_id
  and "userId"=public.current_app_user_id() and "billId"=p_bill_id and type in('bill_invite','bill_reminder','bill_ready');
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_save(p_bill_id text, p_revision bigint, p_wallet_id bigint)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;actor bigint:=public.current_app_user_id();doc jsonb;save_doc jsonb;result jsonb;
 wallet_name text;digest text;quote jsonb;approval record;cents bigint;expense_id bigint;own_approval bigint;payments jsonb;own_cents bigint;
begin
 if actor is null then raise exception 'Sign in to save.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(actor||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=actor and "billId"=p_bill_id for update;
 if not found then raise exception 'Only the host can save this split.' using errcode='42501';end if;
 if n."splitSession"->>'status'='saved' then return public.split_session_event(n);end if;
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
 n:=public.split_session_sync(n);
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
 if p_revision is distinct from (n."splitSession"->>'revision')::bigint then
  raise exception 'The split changed. Review the latest amounts before saving.' using errcode='40001';end if;
 doc:=public.split_session_card_document(n);quote:=public.split_payment_quote(doc);
 perform public.split_require_all_payments(doc);
 if coalesce(doc->'coveredBy','{}'::jsonb)<>'{}'::jsonb then
  perform public.split_cover_lock_pairs(doc);
 end if;
 select (value->>'baseCents')::bigint into own_cents from jsonb_array_elements(quote) where value->>'personId'='user:'||actor;
 digest:=md5(public.split_session_card_basis(doc)::text);
 if n."groupId" is not null then
  if p_wallet_id is not null then raise exception 'Group splits use your group card.';end if;
  if not public.split_covered_without_card(doc,'user:'||actor,own_cents) then
   perform public.split_group_card_snapshot(n."groupId",actor,0);
  end if;
  save_doc:=jsonb_set(doc,'{paidPeople}',case when doc->'paidPeople'?('user:'||actor)
   then jsonb_build_array('user:'||actor) else '[]'::jsonb end);
  result:=public.split_save_receipt_confirmed_core(save_doc,null);
  expense_id:=(result->>'groupExpenseId')::bigint;
  select "splitBill" into save_doc from public.group_expense where id=expense_id;
  payments:=coalesce(save_doc->'groupCardPayments','{}'::jsonb);
  for approval in select a.* from public.user_notification a where a.type='bill_card_approval' and a."actorId"=actor
   and a."billId"=p_bill_id and a."userId"<>actor and a.status='accepted' and a."splitSession"->>'basis'=digest
   and a."splitSession"->>'groupId'=n."groupId"::text
   and exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||a."userId") order by a."userId" loop
    select (value->>'baseCents')::bigint into cents from jsonb_array_elements(quote) where value->>'personId'='user:'||approval."userId";
    if cents is distinct from (approval."splitSession"->>'baseCents')::bigint then raise exception 'A participant must review the latest amount.';end if;
    if not public.split_covered_without_card(doc,'user:'||approval."userId",cents) then
     perform public.split_group_card_snapshot(n."groupId",approval."userId",cents);
     payments:=payments||jsonb_build_object(approval."userId"::text,approval."splitSession"-'basis');
    end if;
    update public.expense_share set "isSettled"=true where "groupExpenseId"=expense_id and "userId"=approval."userId";
  end loop;
  doc:=save_doc||jsonb_build_object('paidPeople',doc->'paidPeople','groupCardPayments',payments);
  update public.group_expense set "splitBill"=doc where id=expense_id;
  if coalesce(doc->'coveredBy','{}'::jsonb)<>'{}'::jsonb then
   perform public.split_cover_record_debts(doc);
  end if;
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',doc,'status','saved','result',result,
   'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
  return public.split_session_event(n);
 end if;
 select (a."splitSession"->>'walletId')::bigint into own_approval from public.user_notification a where
  a.type='bill_card_approval' and a."actorId"=actor and a."userId"=actor and a."billId"=p_bill_id
  and a.status='accepted' and a."splitSession"->>'basis'=digest;
 if own_approval is not null and own_approval<>p_wallet_id then
  raise exception 'Use your confirmed card, or undo and choose another card first.';end if;
 -- Lock cards in a stable order across sessions.
 perform 1 from public.wallet w where w.id=p_wallet_id or w.id in(
  select (a."splitSession"->>'walletId')::bigint from public.user_notification a where a.type='bill_card_approval'
  and a."actorId"=actor and a."billId"=p_bill_id and a.status='accepted' and a."splitSession"->>'basis'=digest
 ) order by w.id for update;
 select coalesce(to_jsonb(w)->>'name','Wallet') into wallet_name from public.wallet w where id=p_wallet_id and "userId"=actor;
 if wallet_name is null and not public.split_covered_without_card(doc,'user:'||actor,own_cents) then
  raise exception 'Choose your own payment card.' using errcode='42501';end if;
 doc:=jsonb_set(doc,'{receipt}',(doc->'receipt')||jsonb_build_object('walletId',p_wallet_id,'wallet',wallet_name));
 save_doc:=doc;
 if n."groupId" is not null then
  save_doc:=jsonb_set(doc,'{paidPeople}',case when doc->'paidPeople'?('user:'||actor)
   then jsonb_build_array('user:'||actor) else '[]'::jsonb end);
 end if;
 if coalesce(doc->'coveredBy','{}'::jsonb)<>'{}'::jsonb then
  perform set_config('myexpense.covered_split_commit',digest,true);
 end if;
 result:=public.split_save_receipt_confirmed_core(save_doc,p_wallet_id);
 expense_id:=(result->>'groupExpenseId')::bigint;
 for approval in select a.* from public.user_notification a where a.type='bill_card_approval' and a."actorId"=actor
  and a."billId"=p_bill_id and a."userId"<>actor and a.status='accepted' and a."splitSession"->>'basis'=digest
  and exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'='user:'||a."userId") order by a."userId" loop
  select (value->>'baseCents')::bigint into cents from jsonb_array_elements(quote) where value->>'personId'='user:'||approval."userId";
  if cents is distinct from (approval."splitSession"->>'baseCents')::bigint then raise exception 'A participant must review the latest amount.';end if;
  if not public.split_covered_without_card(doc,'user:'||approval."userId",cents) then
   perform public.split_bill_record_personal(approval."userId",doc,expense_id,(approval."splitSession"->>'walletId')::bigint,cents);
  end if;
  if expense_id is not null then update public.expense_share set "isSettled"=true where "groupExpenseId"=expense_id and "userId"=approval."userId";end if;
 end loop;
 if expense_id is not null then update public.group_expense set "splitBill"=doc where id=expense_id;end if;
 if coalesce(doc->'coveredBy','{}'::jsonb)<>'{}'::jsonb then
  perform public.split_cover_record_debts(doc);
  perform set_config('myexpense.covered_split_commit','',true);
 end if;
 update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',doc,'status','saved','result',result,
  'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_set_percentage(p_owner_id bigint, p_bill_id text, p_person text, p_basis_points integer, p_request uuid)
returns jsonb
language plpgsql security definer set search_path = '' as $fn$
declare actor bigint:=public.current_app_user_id();n public.user_notification%rowtype;doc jsonb;requests jsonb;fingerprint text;
begin
 if actor is null then raise exception 'Sign in to update this split.' using errcode='42501';end if;
 perform pg_advisory_xact_lock(hashtextextended(p_owner_id||':'||p_bill_id,0));
 select * into n from public.user_notification where type='bill_session' and "actorId"=p_owner_id and "billId"=p_bill_id for update;
 if not found or not public.split_session_access(n,actor,false) then raise exception 'This split is unavailable to your account.' using errcode='42501';end if;
 if p_request is null or p_person is null or p_basis_points is null or p_basis_points not between 0 and 10000 then
  raise exception 'split_percent_invalid' using errcode='22023';end if;
 fingerprint:=md5(p_person||':'||p_basis_points);
 requests:=coalesce(n."splitSession"->'percentRequests','{}'::jsonb);
 if requests?p_request::text then
  if requests->>p_request::text is distinct from fingerprint then raise exception 'This request has different percentage details.' using errcode='40001';end if;
  return public.split_session_event(n);
 end if;
 n:=public.split_session_sync(n);
 if n."splitSession"->>'status'<>'open' then raise exception 'This split is no longer open.';end if;
 if not(coalesce(n."splitSession"->'joined','[]')?actor::text) then raise exception 'Join this split first.' using errcode='42501';end if;
 doc:=n."splitSession"->'document';
 if coalesce(doc->>'allocationMode','DEFAULT')<>'PERCENTAGE' then raise exception 'split_mode_changed' using errcode='40001';end if;
 if (actor<>p_owner_id and p_person<>'user:'||actor) or not exists(select 1 from jsonb_array_elements(doc->'people') where value->>'id'=p_person) then
  raise exception 'Only edit your own percentage.' using errcode='42501';end if;
 doc:=jsonb_set(doc,'{percentages}',coalesce(doc->'percentages','{}')||jsonb_build_object(p_person,p_basis_points));
 perform public.split_allocation_validate(doc,false);
 requests:=requests||jsonb_build_object(p_request::text,fingerprint);
 if (select count(*) from jsonb_object_keys(requests))>20000 then raise exception 'This split has too many changes.';end if;
 if doc is not distinct from n."splitSession"->'document' then
  update public.user_notification set "splitSession"=jsonb_set("splitSession",'{percentRequests}',requests) where id=n.id returning * into n;
 else
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('document',doc,'percentRequests',requests,
   'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
 end if;
 return public.split_session_event(n);
end;$fn$;

create or replace function public.split_session_sync(n user_notification)
returns user_notification
language plpgsql security definer set search_path = '' as $fn$
declare doc jsonb:=n."splitSession"->'document'; people jsonb; portions jsonb; paid jsonb; account record; allowed bigint[]; updated jsonb;
begin
 if n."splitSession"->>'status'<>'open' then return n; end if;
 if n."groupId" is not null and not exists(select 1 from public.group_member where "groupId"=n."groupId" and "userId"=n."actorId") then
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object('status','closed',
   'revision',("splitSession"->>'revision')::bigint+1) where id=n.id returning * into n;
  return n;
 end if;
 if n."groupId" is null then
  select array_agg(id) into allowed from (
   select n."actorId" id union select i."userId" from public.user_notification i
    join public.user_friend f on f."userId"=n."actorId" and f."friendId"=i."userId"
    where i.type='bill_invite' and i."actorId"=n."actorId" and i."billId"=n."billId" and i.status='accepted'
  ) a;
 else select array_agg("userId") into allowed from public.group_member where "groupId"=n."groupId";
 end if;
 select coalesce(jsonb_agg(value order by ordinality),'[]'::jsonb) into people
 from jsonb_array_elements(doc->'people') with ordinality where
 (value->>'userId' is null and n."groupId" is null) or (value->>'userId')::bigint=any(allowed);
 for account in select id,name from public.app_user where id=any(allowed) order by case when id=n."actorId" then 0 else 1 end,id loop
  if not exists(select 1 from jsonb_array_elements(people) where value->>'id'='user:'||account.id) then
   people:=people||jsonb_build_array(jsonb_build_object('id','user:'||account.id,'userId',account.id,'name',coalesce(nullif(btrim(account.name),''),'Member')));
  end if;
 end loop;
 select coalesce(jsonb_agg(value order by ordinality),'[]'::jsonb) into portions
 from jsonb_array_elements(doc->'portions') with ordinality where not exists(
  select 1 from jsonb_array_elements_text(value->'people') k where not exists(select 1 from jsonb_array_elements(people) p where p->>'id'=k));
 select coalesce(jsonb_agg(entry order by ordinality),'[]'::jsonb) into paid
  from jsonb_array_elements(doc->'paidPeople') with ordinality as entries(entry,ordinality)
  where exists(select 1 from jsonb_array_elements(people) p where p->>'id'=(entries.entry#>>'{}'));
 updated:=doc||jsonb_build_object('people',people,'portions',portions,'paidPeople',paid);
 if doc?'coveredBy' then
  updated:=updated||jsonb_build_object('coveredBy',public.split_cover_plan(doc->'coveredBy',people));
 end if;
 if updated is distinct from doc then
  update public.user_notification set "splitSession"="splitSession"||jsonb_build_object(
   'document',updated,'revision',("splitSession"->>'revision')::bigint+1)
   where id=n.id returning * into n;
 end if;
 return n;
end;$fn$;

create or replace function public.split_session_validate(doc jsonb, owner_id bigint)
returns void
language plpgsql set search_path = '' as $fn$
begin
 if coalesce(doc->>'allocationMode','DEFAULT')<>'DEFAULT' then
  perform public.split_allocation_validate(doc,false);
  perform public.split_session_validate_default(doc||jsonb_build_object('allocationMode','DEFAULT','percentages','{}'::jsonb),owner_id);
 else perform public.split_session_validate_default(doc,owner_id);end if;
end;$fn$;

create or replace function public.split_session_validate_default(doc jsonb, owner_id bigint)
returns void
language plpgsql security definer set search_path = '' as $fn$
declare check_doc jsonb; p jsonb; item jsonb; idx integer; qty numeric; used numeric; path text; people jsonb:=doc->'people';
begin
 if (doc->'receipt'->>'userId')::bigint is distinct from owner_id or
    jsonb_typeof(people) is distinct from 'array' or jsonb_array_length(people) not between 1 and 50 or
    not exists(select 1 from jsonb_array_elements(people) where value->>'id'='user:'||owner_id) then
  raise exception 'Check the owner and people on this split.' using errcode='42501';
 end if;
 if jsonb_typeof(doc->'portions') is distinct from 'array' or jsonb_array_length(doc->'portions')>500 then raise exception 'Check the assignments.'; end if;
 check_doc:=doc;
 if jsonb_array_length(people)=1 then
  check_doc:=jsonb_set(check_doc,'{people}',people||'[{"id":"guest:00000000-0000-4000-8000-000000000000","name":"Validation guest","animal":"🐱"}]'::jsonb);
 end if;
 -- Validate receipt money/identity with the existing quote validator, using synthetic complete portions only for validation.
 select jsonb_agg(jsonb_build_object('id','validation-'||ordinality,'itemIndex',ordinality-1,'quantity',value->>'quantity',
   'people',jsonb_build_array('user:'||owner_id)) order by ordinality)
 into p from jsonb_array_elements(doc->'receipt'->'items') with ordinality;
 perform public.split_bill_quote(jsonb_set(check_doc,'{portions}',coalesce(p,'[]'::jsonb)));
 if (select count(*) from jsonb_array_elements(people) where value->>'userId' is null) <>
    (select count(distinct coalesce(value->>'animal','🐱')) from jsonb_array_elements(people) where value->>'userId' is null) then
  raise exception 'Choose a different animal avatar for each guest.';
 end if;
 for p in select value from jsonb_array_elements(doc->'portions') loop
  if coalesce(p->>'itemIndex','')!~'^[0-9]+$' or coalesce(p->>'quantity','')!~'^[0-9]+(\.[0-9]{1,12})?$' or
     (p->>'quantity')::numeric<=0 or jsonb_typeof(p->'people') is distinct from 'array' or jsonb_array_length(p->'people')<>1 or
     not exists(select 1 from jsonb_array_elements(people) where value->>'id'=p->'people'->>0) then raise exception 'Check the assignments.';end if;
  idx:=(p->>'itemIndex')::integer;
  if idx<0 or idx>=jsonb_array_length(doc->'receipt'->'items') then raise exception 'Choose a receipt item.';end if;
 end loop;
 for item,idx in select value,(ordinality-1)::integer from jsonb_array_elements(doc->'receipt'->'items') with ordinality loop
  select coalesce(sum((value->>'quantity')::numeric),0) into used from jsonb_array_elements(doc->'portions') where (value->>'itemIndex')::integer=idx;
  if used>(item->>'quantity')::numeric then raise exception 'This quantity is greater than the amount left.';end if;
 end loop;
 if jsonb_typeof(doc->'receipt'->'pages') is distinct from 'array' or jsonb_array_length(doc->'receipt'->'pages')>20 then raise exception 'Check the receipt photos.';end if;
 if jsonb_array_length(doc->'receipt'->'pages')=0 and coalesce(doc->'receipt'->>'sourceUrl','')!~'^https?://' then raise exception 'Add a receipt photo before sharing.';end if;
 for path in select value from jsonb_array_elements_text(doc->'receipt'->'pages') union all
   select value from jsonb_array_elements_text(coalesce(doc->'receipt'->'originalPages','[]'::jsonb)) where value<>'' loop
  if coalesce(path,'') not like 'receipt/'||owner_id||'/'||(doc->>'id')||'-%' or position('..' in path)>0 then
   raise exception 'The receipt photo belongs to another account.' using errcode='42501';end if;
 end loop;
end;$fn$;

create or replace function public.split_validate_custom_record()
returns trigger
language plpgsql security definer set search_path = '' as $fn$
declare
    document jsonb := new."splitBill";
    covered boolean := coalesce(document->'coveredBy','{}'::jsonb)<>'{}'::jsonb;
    owner_id bigint;
    person jsonb;
    original jsonb;
    own_cents bigint;
    path text;
begin
    if document is null or new."groupExpenseId" is not null then return new; end if;
    owner_id := (document->'receipt'->>'userId')::bigint;
    if covered then
        if nullif(current_setting('myexpense.covered_split_commit',true),'') is distinct from
           md5(public.split_session_card_basis(document)::text) then
            raise exception 'Save covered payments through the shared split.' using errcode='42501';
        end if;
    end if;
    if new."userId" = owner_id then
        for path in select value from jsonb_array_elements_text(document->'receipt'->'pages')
            union all select value from jsonb_array_elements_text(document->'receipt'->'originalPages') where value <> '' loop
            if coalesce(path, '') not like 'receipt/' || owner_id || '/' || (document->>'id') || '-%' or position('..' in path) > 0 then
                raise exception 'The receipt photo belongs to another account.' using errcode = '42501';
            end if;
        end loop;
        perform pg_advisory_xact_lock(hashtextextended(owner_id || ':' || (document->>'id'), 0));
        if exists(select 1 from public.user_notification where "actorId" = owner_id and "billId" = document->>'id'
            and type = 'bill_invite' and status = 'pending') then
            raise exception 'Wait for the invitation replies, or cancel the pending invitations.';
        end if;
        for person in select value from jsonb_array_elements(document->'people') loop
            if person->>'userId' is not null and (person->>'userId')::bigint <> owner_id and not exists(
                select 1 from public.user_notification where "actorId" = owner_id and "userId" = (person->>'userId')::bigint
                and "billId" = document->>'id' and type = 'bill_invite' and status = 'accepted'
            ) then raise exception 'A friend has not accepted this bill invitation.'; end if;
        end loop;
    else
        select "splitBill" into original from public.transaction_record where "userId" = owner_id
            and "groupExpenseId" is null and "splitBill"->>'id' = document->>'id';
        if (not covered and (original is null or (original - 'paidPeople') is distinct from (document - 'paidPeople'))) or not exists(
            select 1 from public.user_notification where "actorId" = owner_id and "userId" = new."userId"
            and "billId" = document->>'id' and type = 'bill_invite' and status = 'accepted'
        ) then raise exception 'This is not an accepted bill invitation.' using errcode = '42501'; end if;
    end if;
    if covered then
        select (value->>'baseCents')::bigint into own_cents from jsonb_array_elements(public.split_payment_quote(document))
            where value->>'personId' = 'user:' || new."userId";
    else
        select (value->>'baseCents')::bigint into own_cents from jsonb_array_elements(public.split_bill_quote(document))
            where value->>'personId' = 'user:' || new."userId";
    end if;
    if own_cents is null or new.amount is null or abs(new.amount * 100 - own_cents) > .001 then raise exception 'The personal bill amount is inconsistent.'; end if;
    return new;
end;
$fn$;

create or replace function public.split_zero_allocation_record(doc jsonb, person bigint)
returns boolean
language plpgsql STABLE security definer set search_path = '' as $fn$
declare n public.user_notification%rowtype;cents bigint;
begin
 if coalesce(doc->>'allocationMode','DEFAULT') not in('EQUAL','PERCENTAGE')
  or not(coalesce(doc->'paidPeople','[]')?('user:'||person)) then return false;end if;
 select * into n from public.user_notification where type='bill_session'
  and "actorId"=(doc->'receipt'->>'userId')::bigint and "billId"=doc->>'id';
 if not found or n."splitSession"->>'status' not in('open','saved')
  or not(coalesce(n."splitSession"->'joined','[]')?person::text)
  or public.split_session_card_basis(doc) is distinct from
     public.split_session_card_basis(n."splitSession"->'document') then return false;end if;
 select (value->>'baseCents')::bigint into cents from jsonb_array_elements(public.split_bill_quote(doc))
  where value->>'personId'='user:'||person;
 return coalesce(cents=0,false);
exception when others then return false;
end;$fn$;

-- Triggers
-- --------------------------------------------------------------------------

drop trigger if exists on_auth_user_created_app_profile on auth.users;
CREATE TRIGGER on_auth_user_created_app_profile AFTER INSERT ON auth.users FOR EACH ROW EXECUTE FUNCTION create_app_user_for_auth_user();

drop trigger if exists protect_app_user_auth_identity_trigger on public.app_user;
CREATE TRIGGER protect_app_user_auth_identity_trigger BEFORE UPDATE ON public.app_user FOR EACH ROW EXECUTE FUNCTION protect_app_user_auth_identity();

drop trigger if exists finance_budget_settings_guard on public.budget;
CREATE TRIGGER finance_budget_settings_guard BEFORE INSERT OR UPDATE ON public.budget FOR EACH ROW EXECUTE FUNCTION finance_budget_settings_guard();

drop trigger if exists category_name_unique on public.category;
CREATE TRIGGER category_name_unique BEFORE INSERT OR UPDATE OF name, type, "userId" ON public.category FOR EACH ROW EXECUTE FUNCTION category_name_guard();

drop trigger if exists split_recent_final_payment on public.expense_share;
CREATE TRIGGER split_recent_final_payment BEFORE UPDATE ON public.expense_share FOR EACH ROW EXECUTE FUNCTION split_recent_final_payment();

drop trigger if exists split_allocation_expense_metadata on public.group_expense;
CREATE TRIGGER split_allocation_expense_metadata BEFORE INSERT OR UPDATE OF "splitBill" ON public.group_expense FOR EACH ROW EXECUTE FUNCTION split_allocation_expense_metadata();

drop trigger if exists split_group_card_records_protect on public.group_expense;
CREATE TRIGGER split_group_card_records_protect BEFORE INSERT OR UPDATE ON public.group_expense FOR EACH ROW EXECUTE FUNCTION split_group_card_records_protect();

drop trigger if exists group_member_balance_guard on public.group_member;
CREATE TRIGGER group_member_balance_guard BEFORE DELETE ON public.group_member FOR EACH ROW EXECUTE FUNCTION group_member_balance_guard();

drop trigger if exists group_split_departure_guard on public.group_member;
CREATE TRIGGER group_split_departure_guard BEFORE DELETE ON public.group_member FOR EACH ROW EXECUTE FUNCTION group_split_departure_guard();

drop trigger if exists social_protect_group_owner_membership on public.group_member;
CREATE TRIGGER social_protect_group_owner_membership BEFORE DELETE ON public.group_member FOR EACH ROW EXECUTE FUNCTION social_protect_group_owner_membership();

drop trigger if exists group_cards_protect on public.group_table;
CREATE TRIGGER group_cards_protect BEFORE INSERT OR UPDATE ON public.group_table FOR EACH ROW EXECUTE FUNCTION group_cards_protect();

drop trigger if exists group_split_lifecycle_guard on public.group_table;
CREATE TRIGGER group_split_lifecycle_guard BEFORE DELETE OR UPDATE OF "createdBy" ON public.group_table FOR EACH ROW EXECUTE FUNCTION group_split_lifecycle_guard();

drop trigger if exists finance_goal_notice_cycle on public.savings_goal;
CREATE TRIGGER finance_goal_notice_cycle BEFORE INSERT OR UPDATE ON public.savings_goal FOR EACH ROW EXECUTE FUNCTION finance_goal_notice_cycle();

drop trigger if exists finance_savings_limit_guard on public.savings_goal;
CREATE TRIGGER finance_savings_limit_guard BEFORE INSERT OR UPDATE ON public.savings_goal FOR EACH ROW EXECUTE FUNCTION finance_savings_limit_guard();

drop trigger if exists finance_expense_limit_guard on public.transaction_record;
CREATE TRIGGER finance_expense_limit_guard BEFORE INSERT OR UPDATE OF amount, type, date, "categoryId", "userId" ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION finance_expense_limit_guard();

drop trigger if exists split_guard_receipt_updates on public.transaction_record;
CREATE TRIGGER split_guard_receipt_updates BEFORE UPDATE ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION split_guard_receipt_updates();

drop trigger if exists split_notify_ready on public.transaction_record;
CREATE TRIGGER split_notify_ready AFTER INSERT ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION split_notify_ready();

drop trigger if exists split_recent_final_payment on public.transaction_record;
CREATE TRIGGER split_recent_final_payment BEFORE UPDATE ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION split_recent_final_payment();

drop trigger if exists split_validate_custom_record on public.transaction_record;
CREATE TRIGGER split_validate_custom_record BEFORE INSERT ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION split_validate_custom_record();

drop trigger if exists validate_transaction_sources_trigger on public.transaction_record;
CREATE TRIGGER validate_transaction_sources_trigger BEFORE INSERT OR UPDATE OF "userId", "groupExpenseId", "recurringBillId" ON public.transaction_record FOR EACH ROW EXECUTE FUNCTION validate_transaction_sources();

drop trigger if exists group_split_publish_guard on public.user_notification;
CREATE TRIGGER group_split_publish_guard BEFORE INSERT OR UPDATE OF type, "groupId", "splitSession" ON public.user_notification FOR EACH ROW EXECUTE FUNCTION group_split_publish_guard();

drop trigger if exists person_debt_journal_guard on public.user_notification;
CREATE TRIGGER person_debt_journal_guard BEFORE INSERT OR DELETE OR UPDATE ON public.user_notification FOR EACH ROW EXECUTE FUNCTION person_debt_journal_guard();

drop trigger if exists split_allocation_session_guard on public.user_notification;
CREATE TRIGGER split_allocation_session_guard BEFORE INSERT OR UPDATE OF type, "splitSession" ON public.user_notification FOR EACH ROW EXECUTE FUNCTION split_allocation_session_guard();

drop trigger if exists split_guard_bill_notifications on public.user_notification;
CREATE TRIGGER split_guard_bill_notifications BEFORE INSERT OR DELETE OR UPDATE ON public.user_notification FOR EACH ROW EXECUTE FUNCTION split_guard_bill_notifications();

drop trigger if exists person_debt_wallet_guard on public.wallet;
CREATE TRIGGER person_debt_wallet_guard BEFORE DELETE ON public.wallet FOR EACH ROW EXECUTE FUNCTION person_debt_wallet_guard();

drop trigger if exists wallet_card_name_unique on public.wallet;
CREATE TRIGGER wallet_card_name_unique BEFORE INSERT OR UPDATE OF name, "userId" ON public.wallet FOR EACH ROW EXECUTE FUNCTION wallet_card_name_guard();

drop trigger if exists account_media_live_owner on storage.objects;
CREATE TRIGGER account_media_live_owner BEFORE INSERT OR UPDATE ON storage.objects FOR EACH ROW EXECUTE FUNCTION account_media_live_owner();

-- Row-level access
-- --------------------------------------------------------------------------

alter table public.app_user enable row level security;
alter table public.wallet enable row level security;
alter table public.category enable row level security;
alter table public.budget enable row level security;
alter table public.group_table enable row level security;
alter table public.group_member enable row level security;
alter table public.group_expense enable row level security;
alter table public.expense_share enable row level security;
alter table public.savings_goal enable row level security;
alter table public.recurring_bill enable row level security;
alter table public.transaction_record enable row level security;
alter table public.savings_contribution enable row level security;
alter table public.user_friend enable row level security;
alter table public.user_notification enable row level security;

drop policy if exists app_user_read_related on public.app_user;
create policy app_user_read_related on public.app_user for select to authenticated
    using ((("authUserId" = auth.uid()) OR can_view_related_app_user(id)));

drop policy if exists app_user_update_self on public.app_user;
create policy app_user_update_self on public.app_user for update to authenticated
    using (("authUserId" = auth.uid()))
    with check (("authUserId" = auth.uid()));

drop policy if exists budget_owner on public.budget;
create policy budget_owner on public.budget for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists category_read_owner_global on public.category;
create policy category_read_owner_global on public.category for select to authenticated
    using ((("userId" IS NULL) OR ("userId" = current_app_user_id())));

drop policy if exists category_write_owner on public.category;
create policy category_write_owner on public.category for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists expense_share_member on public.expense_share;
create policy expense_share_member on public.expense_share for all to authenticated
    using ((("userId" = current_app_user_id()) OR (EXISTS ( SELECT 1
   FROM group_expense ge
  WHERE ((ge.id = expense_share."groupExpenseId") AND is_group_member(ge."groupId"))))))
    with check ((("userId" = current_app_user_id()) OR (EXISTS ( SELECT 1
   FROM group_expense ge
  WHERE ((ge.id = expense_share."groupExpenseId") AND is_group_member(ge."groupId"))))));

drop policy if exists receipt_split_initial_payment_self on public.expense_share;
create policy receipt_split_initial_payment_self on public.expense_share as restrictive for insert to authenticated
    with check (((NOT "isSettled") OR ("userId" = current_app_user_id())));

drop policy if exists receipt_split_payment_self on public.expense_share;
create policy receipt_split_payment_self on public.expense_share as restrictive for update to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists group_expense_member on public.group_expense;
create policy group_expense_member on public.group_expense for all to authenticated
    using (is_group_member("groupId"))
    with check (is_group_member("groupId"));

drop policy if exists receipt_split_group_insert on public.group_expense;
create policy receipt_split_group_insert on public.group_expense as restrictive for insert to authenticated
    with check (("splitBill" IS NULL));

drop policy if exists receipt_split_group_update on public.group_expense;
create policy receipt_split_group_update on public.group_expense as restrictive for update to authenticated
    using (("splitBill" IS NULL))
    with check (("splitBill" IS NULL));

drop policy if exists group_member_read_member on public.group_member;
create policy group_member_read_member on public.group_member for select to authenticated
    using ((("userId" = current_app_user_id()) OR is_group_member("groupId")));

drop policy if exists social_member_delete_owner on public.group_member;
create policy social_member_delete_owner on public.group_member for delete to authenticated
    using ((("userId" <> current_app_user_id()) AND (EXISTS ( SELECT 1
   FROM group_table g
  WHERE ((g.id = group_member."groupId") AND (g."createdBy" = current_app_user_id()))))));

drop policy if exists social_member_insert_owner on public.group_member;
create policy social_member_insert_owner on public.group_member for insert to authenticated
    with check (((EXISTS ( SELECT 1
   FROM group_table g
  WHERE ((g.id = group_member."groupId") AND (g."createdBy" = current_app_user_id())))) AND (("userId" = current_app_user_id()) OR (EXISTS ( SELECT 1
   FROM user_friend f
  WHERE ((f."userId" = current_app_user_id()) AND (f."friendId" = group_member."userId")))))));

drop policy if exists group_create_owner on public.group_table;
create policy group_create_owner on public.group_table for insert to authenticated
    with check (("createdBy" = current_app_user_id()));

drop policy if exists group_delete_creator on public.group_table;
create policy group_delete_creator on public.group_table for delete to authenticated
    using (("createdBy" = current_app_user_id()));

drop policy if exists group_read_member on public.group_table;
create policy group_read_member on public.group_table for select to authenticated
    using ((("createdBy" = current_app_user_id()) OR is_group_member(id)));

drop policy if exists social_group_update_owner on public.group_table;
create policy social_group_update_owner on public.group_table for update to authenticated
    using (("createdBy" = current_app_user_id()))
    with check (("createdBy" = current_app_user_id()));

drop policy if exists bill_owner on public.recurring_bill;
create policy bill_owner on public.recurring_bill for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists savings_contribution_insert_owner on public.savings_contribution;
create policy savings_contribution_insert_owner on public.savings_contribution for insert to authenticated
    with check ((("userId" = current_app_user_id()) AND (EXISTS ( SELECT 1
   FROM savings_goal g
  WHERE ((g.id = savings_contribution."goalId") AND (g."userId" = savings_contribution."userId")))) AND (EXISTS ( SELECT 1
   FROM wallet w
  WHERE ((w.id = savings_contribution."walletId") AND (w."userId" = savings_contribution."userId")))) AND (((source = 'MANUAL'::text) AND ("sourceTransactionId" IS NULL)) OR ((source = 'AUTO_INCOME'::text) AND (EXISTS ( SELECT 1
   FROM transaction_record t
  WHERE ((t.id = savings_contribution."sourceTransactionId") AND (t."userId" = savings_contribution."userId") AND (t."walletId" = savings_contribution."walletId") AND (t.type = 'INCOME'::text))))))));

drop policy if exists savings_contribution_read_owner on public.savings_contribution;
create policy savings_contribution_read_owner on public.savings_contribution for select to authenticated
    using (("userId" = current_app_user_id()));

drop policy if exists savings_goal_owner on public.savings_goal;
create policy savings_goal_owner on public.savings_goal for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists transaction_owner on public.transaction_record;
create policy transaction_owner on public.transaction_record for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists social_friend_delete on public.user_friend;
create policy social_friend_delete on public.user_friend for delete to authenticated
    using (("userId" = current_app_user_id()));

drop policy if exists social_friend_read on public.user_friend;
create policy social_friend_read on public.user_friend for select to authenticated
    using (("userId" = current_app_user_id()));

drop policy if exists social_notification_delete on public.user_notification;
create policy social_notification_delete on public.user_notification for delete to authenticated
    using ((("userId" = current_app_user_id()) AND (status IS DISTINCT FROM 'pending'::text)));

drop policy if exists social_notification_insert on public.user_notification;
create policy social_notification_insert on public.user_notification for insert to authenticated
    with check ((("userId" = current_app_user_id()) AND ("actorId" IS NULL) AND ("groupId" IS NULL) AND (status IS NULL) AND (type <> ALL (ARRAY['friend_request'::text, 'group_invite'::text, 'friend_accepted'::text, 'group_accepted'::text]))));

drop policy if exists social_notification_read on public.user_notification;
create policy social_notification_read on public.user_notification for select to authenticated
    using ((("userId" = current_app_user_id()) OR (("actorId" = current_app_user_id()) AND (type = ANY (ARRAY['friend_request'::text, 'group_invite'::text])))));

drop policy if exists wallet_owner on public.wallet;
create policy wallet_owner on public.wallet for all to authenticated
    using (("userId" = current_app_user_id()))
    with check (("userId" = current_app_user_id()));

drop policy if exists social_chat_receive on realtime.messages;
create policy social_chat_receive on realtime.messages for select to authenticated
    using (((extension = ANY (ARRAY['broadcast'::text, 'presence'::text])) AND social_can_chat(( SELECT realtime.topic() AS topic))));

drop policy if exists social_chat_send on realtime.messages;
create policy social_chat_send on realtime.messages for insert to authenticated
    with check (((extension = ANY (ARRAY['broadcast'::text, 'presence'::text])) AND social_can_chat(( SELECT realtime.topic() AS topic))));

drop policy if exists account_erasure_media_delete on storage.objects;
create policy account_erasure_media_delete on storage.objects for delete to authenticated
    using (((bucket_id = 'app-media'::text) AND (EXISTS ( SELECT 1
   FROM jsonb_array_elements(account_deletion_media()) e(value)
  WHERE (((e.value ->> 'name'::text) = objects.name) AND ((e.value ->> 'bucketId'::text) = objects.bucket_id))))));

drop policy if exists account_erasure_media_read on storage.objects;
create policy account_erasure_media_read on storage.objects for select to authenticated
    using (((bucket_id = 'app-media'::text) AND (EXISTS ( SELECT 1
   FROM jsonb_array_elements(account_deletion_media()) e(value)
  WHERE (((e.value ->> 'name'::text) = objects.name) AND ((e.value ->> 'bucketId'::text) = objects.bucket_id))))));

drop policy if exists app_media_delete on storage.objects;
create policy app_media_delete on storage.objects for delete to authenticated
    using (((bucket_id = 'app-media'::text) AND can_write_app_media(name)));

drop policy if exists app_media_insert on storage.objects;
create policy app_media_insert on storage.objects for insert to authenticated
    with check (((bucket_id = 'app-media'::text) AND can_write_app_media(name)));

drop policy if exists app_media_read on storage.objects;
create policy app_media_read on storage.objects for select to authenticated
    using (((bucket_id = 'app-media'::text) AND can_read_app_media(name)));

drop policy if exists app_media_update on storage.objects;
create policy app_media_update on storage.objects for update to authenticated
    using (((bucket_id = 'app-media'::text) AND can_write_app_media(name)))
    with check (((bucket_id = 'app-media'::text) AND can_write_app_media(name)));

drop policy if exists group_card_media_delete on storage.objects;
create policy group_card_media_delete on storage.objects for delete to authenticated
    using (((bucket_id = 'app-media'::text) AND can_write_group_card_media(name)));

drop policy if exists group_card_media_insert on storage.objects;
create policy group_card_media_insert on storage.objects for insert to authenticated
    with check (((bucket_id = 'app-media'::text) AND can_write_group_card_media(name)));

drop policy if exists group_card_media_read on storage.objects;
create policy group_card_media_read on storage.objects for select to authenticated
    using (((bucket_id = 'app-media'::text) AND can_read_group_card_media(name)));

drop policy if exists group_card_media_update on storage.objects;
create policy group_card_media_update on storage.objects for update to authenticated
    using (((bucket_id = 'app-media'::text) AND can_write_group_card_media(name)))
    with check (((bucket_id = 'app-media'::text) AND can_write_group_card_media(name)));

drop policy if exists split_bill_photo_read on storage.objects;
create policy split_bill_photo_read on storage.objects for select to authenticated
    using (((bucket_id = 'app-media'::text) AND can_read_split_bill_photo(name)));

drop policy if exists split_session_receipt_read on storage.objects;
create policy split_session_receipt_read on storage.objects for select to authenticated
    using (((bucket_id = 'app-media'::text) AND split_session_can_read_photo(name)));

-- Permissions
-- --------------------------------------------------------------------------

grant usage on schema public to authenticated;
revoke all on table public.app_user from anon, authenticated;
grant delete, insert, select, update on table public.app_user to authenticated;
revoke all on table public.wallet from anon, authenticated;
grant delete, insert, select, update on table public.wallet to authenticated;
revoke all on table public.category from anon, authenticated;
grant delete, insert, select, update on table public.category to authenticated;
revoke all on table public.budget from anon, authenticated;
grant delete, insert, select, update on table public.budget to authenticated;
revoke all on table public.group_table from anon, authenticated;
grant delete on table public.group_table to authenticated;
grant insert ("avatarMimeType", "avatarPath", "avatarPreset", "createdAt", "createdBy", name) on public.group_table to authenticated;
grant update ("avatarMimeType", "avatarPath", "avatarPreset", name) on public.group_table to authenticated;
grant select ("avatarMimeType", "avatarPath", "avatarPreset", chat, "createdAt", "createdBy", id, name) on public.group_table to authenticated;
revoke all on table public.group_member from anon, authenticated;
grant delete, insert, select, update on table public.group_member to authenticated;
revoke all on table public.group_expense from anon, authenticated;
grant delete, insert, select, update on table public.group_expense to authenticated;
revoke all on table public.expense_share from anon, authenticated;
grant delete, insert, select on table public.expense_share to authenticated;
grant update ("isSettled") on public.expense_share to authenticated;
revoke all on table public.savings_goal from anon, authenticated;
grant delete, insert, select, update on table public.savings_goal to authenticated;
revoke all on table public.recurring_bill from anon, authenticated;
grant delete, insert, select, update on table public.recurring_bill to authenticated;
revoke all on table public.transaction_record from anon, authenticated;
grant delete, insert, select, update on table public.transaction_record to authenticated;
revoke all on table public.savings_contribution from anon, authenticated;
grant insert, select on table public.savings_contribution to authenticated;
revoke all on table public.user_friend from anon, authenticated;
grant delete, insert, select, update on table public.user_friend to authenticated;
revoke all on table public.user_notification from anon, authenticated;
grant delete, insert, select, update on table public.user_notification to authenticated;
grant usage, select on all sequences in schema public to authenticated;

revoke all on function public.account_delete_own(p_confirm boolean, p_email text) from public, anon, authenticated;
grant execute on function public.account_delete_own(p_confirm boolean, p_email text) to authenticated;
revoke all on function public.account_deletion_media() from public, anon, authenticated;
grant execute on function public.account_deletion_media() to authenticated;
revoke all on function public.account_deletion_policy() from public, anon, authenticated;
grant execute on function public.account_deletion_policy() to authenticated;
revoke all on function public.account_forget_bill(document jsonb, actor bigint) from public, anon, authenticated;
revoke all on function public.account_forget_bill_default(document jsonb, actor bigint) from public, anon, authenticated;
revoke all on function public.account_media_live_owner() from public, anon, authenticated;
revoke all on function public.can_read_app_media(object_name text) from public, anon, authenticated;
grant execute on function public.can_read_app_media(object_name text) to authenticated;
revoke all on function public.can_read_group_card_media(object_name text) from public, anon, authenticated;
grant execute on function public.can_read_group_card_media(object_name text) to authenticated;
revoke all on function public.can_read_split_bill_photo(object_name text) from public, anon, authenticated;
grant execute on function public.can_read_split_bill_photo(object_name text) to authenticated;
revoke all on function public.can_view_related_app_user(target_user_id bigint) from public, anon, authenticated;
grant execute on function public.can_view_related_app_user(target_user_id bigint) to public;
revoke all on function public.can_write_app_media(object_name text) from public, anon, authenticated;
grant execute on function public.can_write_app_media(object_name text) to authenticated;
revoke all on function public.can_write_group_card_media(object_name text) from public, anon, authenticated;
grant execute on function public.can_write_group_card_media(object_name text) to authenticated;
revoke all on function public.category_display_name_key(p_name text) from public, anon, authenticated;
grant execute on function public.category_display_name_key(p_name text) to authenticated;
revoke all on function public.category_name_guard() from public, anon, authenticated;
revoke all on function public.contribute_to_savings_goal(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision) from public, anon, authenticated;
grant execute on function public.contribute_to_savings_goal(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision) to authenticated;
revoke all on function public.contribute_to_savings_goal_confirmed(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision, p_continue boolean) from public, anon, authenticated;
grant execute on function public.contribute_to_savings_goal_confirmed(p_user_id bigint, p_goal_id bigint, p_wallet_id bigint, p_amount double precision, p_continue boolean) to authenticated;
revoke all on function public.create_app_user_for_auth_user() from public, anon, authenticated;
grant execute on function public.create_app_user_for_auth_user() to public;
revoke all on function public.current_app_user_id() from public, anon, authenticated;
grant execute on function public.current_app_user_id() to public;
revoke all on function public.edit_transaction(p_transaction jsonb) from public, anon, authenticated;
grant execute on function public.edit_transaction(p_transaction jsonb) to authenticated;
revoke all on function public.edit_transaction_confirmed(p_transaction jsonb, p_continue boolean) from public, anon, authenticated;
grant execute on function public.edit_transaction_confirmed(p_transaction jsonb, p_continue boolean) to authenticated;
revoke all on function public.finance_advance_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer) from public, anon, authenticated;
grant execute on function public.finance_advance_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer) to authenticated;
revoke all on function public.finance_budget_settings_guard() from public, anon, authenticated;
revoke all on function public.finance_check_achievements(p_transaction_id bigint) from public, anon, authenticated;
grant execute on function public.finance_check_achievements(p_transaction_id bigint) to authenticated;
revoke all on function public.finance_complete_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer) from public, anon, authenticated;
grant execute on function public.finance_complete_bill_reminder(p_bill_id bigint, p_due_date bigint, p_next_due_date bigint, p_cycle_type text, p_day_of_month integer) to authenticated;
revoke all on function public.finance_expense_limit_guard() from public, anon, authenticated;
revoke all on function public.finance_goal_notice_cycle() from public, anon, authenticated;
revoke all on function public.finance_savings_limit_guard() from public, anon, authenticated;
revoke all on function public.find_app_user_by_email(lookup_email text) from public, anon, authenticated;
grant execute on function public.find_app_user_by_email(lookup_email text) to authenticated;
revoke all on function public.group_card_privacy_policy() from public, anon, authenticated;
grant execute on function public.group_card_privacy_policy() to authenticated;
revoke all on function public.group_card_record_view_policy() from public, anon, authenticated;
grant execute on function public.group_card_record_view_policy() to authenticated;
revoke all on function public.group_cards_configure(p_group_id bigint, p_member_id bigint, p_name text, p_color text, p_budget_cents bigint, p_media_path text, p_media_mime text, p_revision bigint, p_request uuid) from public, anon, authenticated;
grant execute on function public.group_cards_configure(p_group_id bigint, p_member_id bigint, p_name text, p_color text, p_budget_cents bigint, p_media_path text, p_media_mime text, p_revision bigint, p_request uuid) to authenticated;
revoke all on function public.group_cards_get(p_group_id bigint) from public, anon, authenticated;
grant execute on function public.group_cards_get(p_group_id bigint) to authenticated;
revoke all on function public.group_cards_hide_record(p_group_id bigint, p_member_id bigint, p_kind text, p_record_id text) from public, anon, authenticated;
grant execute on function public.group_cards_hide_record(p_group_id bigint, p_member_id bigint, p_kind text, p_record_id text) to authenticated;
revoke all on function public.group_cards_protect() from public, anon, authenticated;
revoke all on function public.group_cards_save(p_group_id bigint, p_name text, p_color text, p_budget_cents bigint, p_revision bigint, p_request uuid) from public, anon, authenticated;
grant execute on function public.group_cards_save(p_group_id bigint, p_name text, p_color text, p_budget_cents bigint, p_revision bigint, p_request uuid) to authenticated;
revoke all on function public.group_cards_set_privacy(p_group_id bigint, p_member_id bigint, p_hide_money boolean, p_hide_information boolean, p_revision bigint, p_request uuid) from public, anon, authenticated;
grant execute on function public.group_cards_set_privacy(p_group_id bigint, p_member_id bigint, p_hide_money boolean, p_hide_information boolean, p_revision bigint, p_request uuid) to authenticated;
revoke all on function public.group_has_open_split(p_group_id bigint) from public, anon, authenticated;
revoke all on function public.group_member_balance_guard() from public, anon, authenticated;
revoke all on function public.group_member_has_balance(p_group_id bigint, p_user_id bigint) from public, anon, authenticated;
revoke all on function public.group_member_removal_blocked(p_group_id bigint, p_user_id bigint) from public, anon, authenticated;
grant execute on function public.group_member_removal_blocked(p_group_id bigint, p_user_id bigint) to authenticated;
revoke all on function public.group_removal_blocked(p_group_id bigint) from public, anon, authenticated;
grant execute on function public.group_removal_blocked(p_group_id bigint) to authenticated;
revoke all on function public.group_split_departure_guard() from public, anon, authenticated;
revoke all on function public.group_split_lifecycle_guard() from public, anon, authenticated;
revoke all on function public.group_split_publish_guard() from public, anon, authenticated;
revoke all on function public.is_group_member(target_group_id bigint) from public, anon, authenticated;
grant execute on function public.is_group_member(target_group_id bigint) to public;
revoke all on function public.person_debt_archive_account(actor bigint) from public, anon, authenticated;
revoke all on function public.person_debt_journal_guard() from public, anon, authenticated;
revoke all on function public.person_debt_lend(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_given_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_cost_cents bigint) from public, anon, authenticated;
grant execute on function public.person_debt_lend(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_given_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_cost_cents bigint) to authenticated;
revoke all on function public.person_debt_list() from public, anon, authenticated;
grant execute on function public.person_debt_list() to authenticated;
revoke all on function public.person_debt_move_cash(actor bigint, wallet_id bigint, peer_id bigint, cents bigint, receive_cash boolean) from public, anon, authenticated;
revoke all on function public.person_debt_policy() from public, anon, authenticated;
grant execute on function public.person_debt_policy() to authenticated;
revoke all on function public.person_debt_private_list(actor bigint) from public, anon, authenticated;
revoke all on function public.person_debt_quote(p_owner_id bigint, p_bill_id text, p_person text) from public, anon, authenticated;
grant execute on function public.person_debt_quote(p_owner_id bigint, p_bill_id text, p_person text) to authenticated;
revoke all on function public.person_debt_quote_core(p_owner_id bigint, p_bill_id text, p_person text, actor bigint) from public, anon, authenticated;
revoke all on function public.person_debt_require_settled(actor bigint) from public, anon, authenticated;
revoke all on function public.person_debt_result(actor bigint, principal bigint, change_cents bigint) from public, anon, authenticated;
revoke all on function public.person_debt_settle(p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid) from public, anon, authenticated;
grant execute on function public.person_debt_settle(p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid) to authenticated;
revoke all on function public.person_debt_snapshot() from public, anon, authenticated;
grant execute on function public.person_debt_snapshot() to authenticated;
revoke all on function public.person_debt_wallet_guard() from public, anon, authenticated;
revoke all on function public.person_debt_zero_record(doc jsonb, person bigint) from public, anon, authenticated;
revoke all on function public.protect_app_user_auth_identity() from public, anon, authenticated;
grant execute on function public.protect_app_user_auth_identity() to public;
revoke all on function public.receipt_amount_policy() from public, anon, authenticated;
grant execute on function public.receipt_amount_policy() to authenticated;
revoke all on function public.receipt_require_matched(receipt jsonb) from public, anon, authenticated;
grant execute on function public.receipt_require_matched(receipt jsonb) to authenticated;
revoke all on function public.record_transaction(p_transaction jsonb) from public, anon, authenticated;
grant execute on function public.record_transaction(p_transaction jsonb) to authenticated;
revoke all on function public.record_transaction_confirmed(p_transaction jsonb, p_continue boolean) from public, anon, authenticated;
grant execute on function public.record_transaction_confirmed(p_transaction jsonb, p_continue boolean) to authenticated;
revoke all on function public.record_transaction_using_savings(p_transaction jsonb) from public, anon, authenticated;
grant execute on function public.record_transaction_using_savings(p_transaction jsonb) to authenticated;
revoke all on function public.record_transaction_using_savings_confirmed(p_transaction jsonb, p_continue boolean) from public, anon, authenticated;
grant execute on function public.record_transaction_using_savings_confirmed(p_transaction jsonb, p_continue boolean) to authenticated;
revoke all on function public.save_receipt_split(p_document jsonb, p_wallet_id bigint) from public, anon, authenticated;
grant execute on function public.save_receipt_split(p_document jsonb, p_wallet_id bigint) to authenticated;
revoke all on function public.social_can_chat(topic_name text) from public, anon, authenticated;
grant execute on function public.social_can_chat(topic_name text) to authenticated;
revoke all on function public.social_chat_commit(thread_type text, target_id bigint, document jsonb) from public, anon, authenticated;
revoke all on function public.social_chat_delete(thread_type text, target_id bigint, message_id uuid) from public, anon, authenticated;
grant execute on function public.social_chat_delete(thread_type text, target_id bigint, message_id uuid) to authenticated;
revoke all on function public.social_chat_delete_policy() from public, anon, authenticated;
grant execute on function public.social_chat_delete_policy() to authenticated;
revoke all on function public.social_chat_document(thread_type text, target_id bigint, lock_row boolean) from public, anon, authenticated;
revoke all on function public.social_chat_event(message jsonb, viewer bigint) from public, anon, authenticated;
revoke all on function public.social_chat_read(thread_type text, target_id bigint, after_revision bigint) from public, anon, authenticated;
grant execute on function public.social_chat_read(thread_type text, target_id bigint, after_revision bigint) to authenticated;
revoke all on function public.social_chat_send(thread_type text, target_id bigint, message_id uuid, message_text text) from public, anon, authenticated;
grant execute on function public.social_chat_send(thread_type text, target_id bigint, message_id uuid, message_text text) to authenticated;
revoke all on function public.social_create_group(group_name text, friend_ids bigint[]) from public, anon, authenticated;
grant execute on function public.social_create_group(group_name text, friend_ids bigint[]) to authenticated;
revoke all on function public.social_invite_group(target_group_id bigint, friend_ids bigint[]) from public, anon, authenticated;
grant execute on function public.social_invite_group(target_group_id bigint, friend_ids bigint[]) to authenticated;
revoke all on function public.social_leave_group(target_group_id bigint, successor_user_id bigint, delete_empty_group boolean) from public, anon, authenticated;
grant execute on function public.social_leave_group(target_group_id bigint, successor_user_id bigint, delete_empty_group boolean) to authenticated;
revoke all on function public.social_mark_notifications_read() from public, anon, authenticated;
grant execute on function public.social_mark_notifications_read() to authenticated;
revoke all on function public.social_mark_notifications_read_scope(notice_scope text) from public, anon, authenticated;
grant execute on function public.social_mark_notifications_read_scope(notice_scope text) to authenticated;
revoke all on function public.social_protect_group_owner_membership() from public, anon, authenticated;
revoke all on function public.social_remove_friend(target_user_id bigint) from public, anon, authenticated;
grant execute on function public.social_remove_friend(target_user_id bigint) to authenticated;
revoke all on function public.social_request_friend(target_user_id bigint) from public, anon, authenticated;
grant execute on function public.social_request_friend(target_user_id bigint) to authenticated;
revoke all on function public.social_respond_request(request_id bigint, accept_request boolean) from public, anon, authenticated;
grant execute on function public.social_respond_request(request_id bigint, accept_request boolean) to authenticated;
revoke all on function public.social_search_people(search_name text) from public, anon, authenticated;
grant execute on function public.social_search_people(search_name text) to authenticated;
revoke all on function public.split_allocation_expense_metadata() from public, anon, authenticated;
revoke all on function public.split_allocation_policy() from public, anon, authenticated;
grant execute on function public.split_allocation_policy() to authenticated;
revoke all on function public.split_allocation_session_guard() from public, anon, authenticated;
revoke all on function public.split_allocation_validate(doc jsonb, complete boolean) from public, anon, authenticated;
revoke all on function public.split_automatic_quote(p_document jsonb) from public, anon, authenticated;
revoke all on function public.split_bill_apportion(p_total bigint, p_weights jsonb) from public, anon, authenticated;
revoke all on function public.split_bill_invitations(p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_bill_invitations(p_bill_id text) to authenticated;
revoke all on function public.split_bill_quote(p_document jsonb) from public, anon, authenticated;
revoke all on function public.split_bill_quote_default(p_document jsonb) from public, anon, authenticated;
revoke all on function public.split_bill_record_personal(p_actor bigint, p_document jsonb, p_expense_id bigint, p_wallet_id bigint, p_cents bigint) from public, anon, authenticated;
revoke all on function public.split_cancel_invitation(p_bill_id text, p_friend_id bigint) from public, anon, authenticated;
grant execute on function public.split_cancel_invitation(p_bill_id text, p_friend_id bigint) to authenticated;
revoke all on function public.split_confirm_custom_payment(p_document_id text, p_person_id text, p_confirmed boolean) from public, anon, authenticated;
grant execute on function public.split_confirm_custom_payment(p_document_id text, p_person_id text, p_confirmed boolean) to authenticated;
revoke all on function public.split_confirm_custom_payment_v2(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean) from public, anon, authenticated;
grant execute on function public.split_confirm_custom_payment_v2(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean) to authenticated;
revoke all on function public.split_confirm_custom_payment_v3(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean, p_wallet_id bigint) from public, anon, authenticated;
grant execute on function public.split_confirm_custom_payment_v3(p_document_id text, p_owner_id bigint, p_person_id text, p_confirmed boolean, p_wallet_id bigint) to authenticated;
revoke all on function public.split_confirm_group_payment(p_expense_id bigint, p_confirmed boolean) from public, anon, authenticated;
grant execute on function public.split_confirm_group_payment(p_expense_id bigint, p_confirmed boolean) to authenticated;
revoke all on function public.split_confirm_group_payment_v2(p_expense_id bigint, p_confirmed boolean, p_wallet_id bigint) from public, anon, authenticated;
grant execute on function public.split_confirm_group_payment_v2(p_expense_id bigint, p_confirmed boolean, p_wallet_id bigint) to authenticated;
revoke all on function public.split_cover_lock_pairs(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_cover_plan(plan jsonb, people jsonb) from public, anon, authenticated;
revoke all on function public.split_cover_record_debts(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_covered_without_card(doc jsonb, person text, cents bigint) from public, anon, authenticated;
revoke all on function public.split_custom_bill(p_bill_id text, p_owner_id bigint) from public, anon, authenticated;
grant execute on function public.split_custom_bill(p_bill_id text, p_owner_id bigint) to authenticated;
revoke all on function public.split_debt_fund(p_owner_id bigint, p_bill_id text, p_person text, p_kind text, p_wallet_id bigint, p_given_cents bigint, p_cost_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_items jsonb) from public, anon, authenticated;
grant execute on function public.split_debt_fund(p_owner_id bigint, p_bill_id text, p_person text, p_kind text, p_wallet_id bigint, p_given_cents bigint, p_cost_cents bigint, p_remaining_cents bigint, p_basis jsonb, p_request uuid, p_items jsonb) to authenticated;
revoke all on function public.split_debt_items(doc jsonb, borrower text) from public, anon, authenticated;
revoke all on function public.split_debt_policy() from public, anon, authenticated;
grant execute on function public.split_debt_policy() to authenticated;
revoke all on function public.split_debt_quote(p_owner_id bigint, p_bill_id text, p_person text, p_kind text) from public, anon, authenticated;
grant execute on function public.split_debt_quote(p_owner_id bigint, p_bill_id text, p_person text, p_kind text) to authenticated;
revoke all on function public.split_debt_quote_core(p_owner_id bigint, p_bill_id text, p_person text, p_kind text, actor bigint) from public, anon, authenticated;
revoke all on function public.split_debt_record(p_owner_id bigint, p_bill_id text, p_person text, p_borrow boolean, p_cents bigint, p_request uuid) from public, anon, authenticated;
grant execute on function public.split_debt_record(p_owner_id bigint, p_bill_id text, p_person text, p_borrow boolean, p_cents bigint, p_request uuid) to authenticated;
revoke all on function public.split_debt_remove(p_loan_id uuid) from public, anon, authenticated;
grant execute on function public.split_debt_remove(p_loan_id uuid) to authenticated;
revoke all on function public.split_debt_settle(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid) from public, anon, authenticated;
grant execute on function public.split_debt_settle(p_owner_id bigint, p_bill_id text, p_person text, p_wallet_id bigint, p_amount_cents bigint, p_expected_cents bigint, p_full boolean, p_kind text, p_request uuid) to authenticated;
revoke all on function public.split_debt_settlement_policy() from public, anon, authenticated;
grant execute on function public.split_debt_settlement_policy() to authenticated;
revoke all on function public.split_debt_status(p_bills jsonb) from public, anon, authenticated;
grant execute on function public.split_debt_status(p_bills jsonb) to authenticated;
revoke all on function public.split_debt_summary(p_owner_id bigint, p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_debt_summary(p_owner_id bigint, p_bill_id text) to authenticated;
revoke all on function public.split_dismiss_notification(p_notification_id bigint) from public, anon, authenticated;
grant execute on function public.split_dismiss_notification(p_notification_id bigint) to authenticated;
revoke all on function public.split_group_card_records_protect() from public, anon, authenticated;
revoke all on function public.split_group_card_snapshot(p_group_id bigint, p_actor bigint, p_cents bigint) from public, anon, authenticated;
revoke all on function public.split_guard_bill_notifications() from public, anon, authenticated;
revoke all on function public.split_guard_receipt_updates() from public, anon, authenticated;
revoke all on function public.split_invite_friend(p_bill_id text, p_friend_id bigint, p_title text) from public, anon, authenticated;
grant execute on function public.split_invite_friend(p_bill_id text, p_friend_id bigint, p_title text) to authenticated;
revoke all on function public.split_notify_ready() from public, anon, authenticated;
revoke all on function public.split_payment_quote(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_recent_can_enter(n user_notification, actor bigint) from public, anon, authenticated;
revoke all on function public.split_recent_deadline(n user_notification, actor bigint) from public, anon, authenticated;
revoke all on function public.split_recent_document(n user_notification) from public, anon, authenticated;
revoke all on function public.split_recent_final_payment() from public, anon, authenticated;
revoke all on function public.split_recent_payment_gate(doc jsonb, person text) from public, anon, authenticated;
revoke all on function public.split_remind_person(p_bill_id text, p_user_id bigint, p_title text, p_group_id bigint) from public, anon, authenticated;
grant execute on function public.split_remind_person(p_bill_id text, p_user_id bigint, p_title text, p_group_id bigint) to authenticated;
revoke all on function public.split_require_all_payments(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_respond_invitation(p_notification_id bigint, p_accept boolean) from public, anon, authenticated;
grant execute on function public.split_respond_invitation(p_notification_id bigint, p_accept boolean) to authenticated;
revoke all on function public.split_save_receipt_confirmed_core(p_document jsonb, p_wallet_id bigint) from public, anon, authenticated;
revoke all on function public.split_session_access(n user_notification, actor bigint, allow_pending boolean) from public, anon, authenticated;
revoke all on function public.split_session_active_people(n user_notification) from public, anon, authenticated;
revoke all on function public.split_session_assign(p_owner_id bigint, p_bill_id text, p_item integer, p_person text, p_undo boolean, p_request uuid) from public, anon, authenticated;
grant execute on function public.split_session_assign(p_owner_id bigint, p_bill_id text, p_item integer, p_person text, p_undo boolean, p_request uuid) to authenticated;
revoke all on function public.split_session_can_read_photo(object_name text) from public, anon, authenticated;
grant execute on function public.split_session_can_read_photo(object_name text) to authenticated;
revoke all on function public.split_session_card_basis(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_session_card_basis_default(doc jsonb) from public, anon, authenticated;
revoke all on function public.split_session_card_document(n user_notification) from public, anon, authenticated;
revoke all on function public.split_session_close(p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_session_close(p_bill_id text) to authenticated;
revoke all on function public.split_session_confirm_card(p_owner_id bigint, p_bill_id text, p_wallet_id bigint, p_confirmed boolean, p_basis jsonb) from public, anon, authenticated;
grant execute on function public.split_session_confirm_card(p_owner_id bigint, p_bill_id text, p_wallet_id bigint, p_confirmed boolean, p_basis jsonb) to authenticated;
revoke all on function public.split_session_cover_share(p_owner_id bigint, p_bill_id text, p_person text, p_basis jsonb) from public, anon, authenticated;
grant execute on function public.split_session_cover_share(p_owner_id bigint, p_bill_id text, p_person text, p_basis jsonb) to authenticated;
revoke all on function public.split_session_event(n user_notification) from public, anon, authenticated;
revoke all on function public.split_session_hide(p_owner_id bigint, p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_session_hide(p_owner_id bigint, p_bill_id text) to authenticated;
revoke all on function public.split_session_interaction_policy() from public, anon, authenticated;
grant execute on function public.split_session_interaction_policy() to authenticated;
revoke all on function public.split_session_join(p_owner_id bigint, p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_session_join(p_owner_id bigint, p_bill_id text) to authenticated;
revoke all on function public.split_session_leave(p_owner_id bigint, p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_session_leave(p_owner_id bigint, p_bill_id text) to authenticated;
revoke all on function public.split_session_list() from public, anon, authenticated;
grant execute on function public.split_session_list() to authenticated;
revoke all on function public.split_session_presence(p_owner_id bigint, p_bill_id text, p_client_id uuid, p_active boolean) from public, anon, authenticated;
grant execute on function public.split_session_presence(p_owner_id bigint, p_bill_id text, p_client_id uuid, p_active boolean) to authenticated;
revoke all on function public.split_session_publish(p_document jsonb, p_revision bigint) from public, anon, authenticated;
grant execute on function public.split_session_publish(p_document jsonb, p_revision bigint) to authenticated;
revoke all on function public.split_session_read(p_owner_id bigint, p_bill_id text) from public, anon, authenticated;
grant execute on function public.split_session_read(p_owner_id bigint, p_bill_id text) to authenticated;
revoke all on function public.split_session_save(p_bill_id text, p_revision bigint, p_wallet_id bigint) from public, anon, authenticated;
grant execute on function public.split_session_save(p_bill_id text, p_revision bigint, p_wallet_id bigint) to authenticated;
revoke all on function public.split_session_set_percentage(p_owner_id bigint, p_bill_id text, p_person text, p_basis_points integer, p_request uuid) from public, anon, authenticated;
grant execute on function public.split_session_set_percentage(p_owner_id bigint, p_bill_id text, p_person text, p_basis_points integer, p_request uuid) to authenticated;
revoke all on function public.split_session_sync(n user_notification) from public, anon, authenticated;
revoke all on function public.split_session_validate(doc jsonb, owner_id bigint) from public, anon, authenticated;
revoke all on function public.split_session_validate_default(doc jsonb, owner_id bigint) from public, anon, authenticated;
revoke all on function public.split_validate_custom_record() from public, anon, authenticated;
revoke all on function public.split_zero_allocation_record(doc jsonb, person bigint) from public, anon, authenticated;
revoke all on function public.transaction_is_visible(target_transaction_id bigint) from public, anon, authenticated;
grant execute on function public.transaction_is_visible(target_transaction_id bigint) to public;
revoke all on function public.validate_transaction_sources() from public, anon, authenticated;
grant execute on function public.validate_transaction_sources() to public;
revoke all on function public.wallet_card_name_guard() from public, anon, authenticated;
revoke all on function public.wallet_transfer(p_from_wallet_id bigint, p_to_wallet_id bigint, p_amount_cents bigint, p_request uuid) from public, anon, authenticated;
grant execute on function public.wallet_transfer(p_from_wallet_id bigint, p_to_wallet_id bigint, p_amount_cents bigint, p_request uuid) to authenticated;

-- Initial categories and private storage
-- --------------------------------------------------------------------------

insert into public.category ("userId", name, type, icon, color)
select null, seed.name, seed.type, seed.icon, seed.color
from (values
    ('Food & Dining', 'EXPENSE', 'restaurant', '#FF6200EE'),
    ('Transport', 'EXPENSE', 'directions_car', '#2196F3'),
    ('Shopping', 'EXPENSE', 'shopping_bag', '#4CAF50'),
    ('Bills', 'EXPENSE', 'receipt', '#FF9800'),
    ('Lifestyle', 'EXPENSE', 'spa', '#E91E63'),
    ('Salary', 'INCOME', 'attach_money', '#4CAF50'),
    ('Allowance', 'INCOME', 'card_giftcard', '#2196F3'),
    ('Other Income', 'INCOME', 'add', '#9C27B0')
) as seed(name, type, icon, color)
where not exists (
    select 1 from public.category existing
    where existing."userId" is null
      and lower(btrim(existing.name)) = lower(btrim(seed.name))
      and existing.type = seed.type
);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('app-media', 'app-media', false, 52428800, array['image/*', 'video/*'])
on conflict (id) do update set
    public = false,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

notify pgrst, 'reload schema';
commit;
