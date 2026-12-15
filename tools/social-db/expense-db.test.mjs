import assert from 'node:assert/strict';
import {PGlite} from '@electric-sql/pglite';
import {expenseDb} from './expense-db.mjs';

const db=new PGlite();let checks=0;
const ok=(condition,label)=>{assert.ok(condition,label);checks++;console.log('PASS '+label);};
const scalar=async(sql,args=[])=>(await db.query(sql,args)).rows[0]?.value;
const uid=id=>'00000000-0000-0000-0000-'+String(id).padStart(12,'0');
const actor=async(id)=>{await db.exec('reset role');await db.query("select set_config('request.jwt.claim.sub',$1,false)",[id?uid(id):'']);if(id)await db.exec('set role authenticated');};
const denied=async(work,label)=>{let failed=false;try{await work();}catch{failed=true;}ok(failed,label);};
const expected={
 app_user:'id authUserId email name created_at avatarPath avatarMimeType avatarPreset',
 wallet:'id userId name balance currency color isDefault includeSavingsInBalance cardMediaPath cardMediaMimeType',
 category:'id userId name type icon color',
 transaction_record:'id walletId categoryId userId amount type note date receiptImageUri groupExpenseId recurringBillId splitBill',
 budget:'id userId categoryId amount periodMonth periodType startDate endDate alertThreshold timeZoneId',
 group_table:'id name createdBy createdAt avatarPath avatarMimeType avatarPreset chat groupCards',
 group_member:'groupId userId joinedAt',
 group_expense:'id groupId paidBy amount description date splitType splitBill',
 expense_share:'groupExpenseId userId amountOwed isSettled',
 savings_goal:'id userId name targetAmount currentAmount targetDate icon color autoSaveIncome autoSaveAmount notificationCycle',
 recurring_bill:'id userId name amount categoryId cycleType dayOfMonth nextDueDate isActive avatar completionLockedUntil',
 user_friend:'userId friendId createdAt chat',
 user_notification:'id userId type reportCount createdAt isRead title message actorId groupId status billId isDismissed splitSession eventKey financeDetail',
 savings_contribution:'id userId goalId walletId sourceTransactionId amount source createdAt'
};
try {
 // Supabase-owned schemas are fixture infrastructure, not part of expense_db.sql.
 await db.exec(`
 create role authenticated;create role anon;create role service_role bypassrls;
 create schema auth;create schema storage;create schema realtime;
 create table auth.users(id uuid primary key,email text,raw_user_meta_data jsonb default '{}');
 create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
 create table storage.buckets(id text primary key,name text,public boolean,file_size_limit bigint,allowed_mime_types text[]);
 create table storage.objects(id uuid primary key default gen_random_uuid(),bucket_id text references storage.buckets,name text,owner_id text,unique(bucket_id,name));
 create table realtime.messages(id bigint generated always as identity primary key,extension text,payload jsonb);
 create function realtime.topic() returns text language sql stable as $$select current_setting('realtime.topic',true)$$;
 grant usage on schema public,auth,storage,realtime to authenticated,anon;
 grant select,insert,update,delete on storage.objects,realtime.messages to authenticated;
 grant usage,select on all sequences in schema realtime to authenticated;
 alter table storage.objects enable row level security;
 alter table realtime.messages enable row level security;
 `);
 await db.exec(expenseDb);
 ok(true,'complete script installs on an empty Supabase-compatible PostgreSQL database');
 const tables=(await db.query("select tablename from pg_tables where schemaname='public' order by tablename")).rows.map(r=>r.tablename);
 assert.deepEqual(tables,Object.keys(expected).sort());checks++;console.log('PASS exactly the supplied fourteen application tables');
 for(const [table,columns]of Object.entries(expected)){
  const actual=(await db.query("select column_name from information_schema.columns where table_schema='public' and table_name=$1",[table])).rows.map(r=>r.column_name).sort();
  assert.deepEqual(actual,columns.split(' ').sort(),table+' column names must match the supplied schema');
  ok(true,table+' retains every exported column with exact camelCase');
 }
 ok(await scalar("select count(*)::int as value from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind='r' and c.relrowsecurity")===14,'all fourteen tables retain row-level security');
 ok(await scalar("select count(*)::int as value from information_schema.columns where table_schema='public' and column_name='id' and identity_generation='ALWAYS'")===11,'surrogate IDs use the exported GENERATED ALWAYS identity mode');
 ok(await scalar("select public as value from storage.buckets where id='app-media'")===false,'media bucket is private');
 for(const [name,expectedPolicy]of [['social_chat_delete_policy','sender_only'],['group_card_privacy_policy','member_card_only_shared_overview_v2'],['receipt_amount_policy','strict_cent_match'],['split_session_interaction_policy','presence_and_complete_payments']]){
  ok(await scalar('select public.'+name+'() as value')===expectedPolicy,name+' installs the current app policy');
 }
 const required=['wallet_transfer','find_app_user_by_email','record_transaction','record_transaction_confirmed','edit_transaction','edit_transaction_confirmed',
  'record_transaction_using_savings','record_transaction_using_savings_confirmed','contribute_to_savings_goal','contribute_to_savings_goal_confirmed',
  'finance_check_achievements','finance_advance_bill_reminder','finance_complete_bill_reminder','split_debt_record','split_debt_remove','social_search_people','social_request_friend','social_create_group','social_invite_group',
  'social_respond_request','social_leave_group','social_chat_read','social_chat_send','social_chat_delete','social_mark_notifications_read_scope',
  'group_cards_get','group_cards_save','group_cards_configure','group_cards_set_privacy','group_cards_hide_record',
  'save_receipt_split','split_session_publish','split_session_read','split_session_list','split_session_join','split_session_assign',
  'split_session_confirm_card','split_session_presence','split_session_leave','split_session_hide','split_session_close','split_session_save',
  'split_bill_invitations','split_invite_friend','split_cancel_invitation','split_remind_person','split_respond_invitation','split_dismiss_notification',
  'split_custom_bill','split_confirm_group_payment','split_confirm_group_payment_v2','split_confirm_custom_payment_v2','split_confirm_custom_payment_v3',
  'account_deletion_media','account_delete_own','account_deletion_policy'];
 const available=(await db.query("select p.proname,has_function_privilege('authenticated',p.oid,'EXECUTE') as allowed from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public'")).rows;
 ok(required.every(name=>available.some(f=>f.proname===name&&f.allowed)),'all app RPC entry points exist and permit signed-in callers');
 for(const id of [1,2])await db.query("insert into auth.users(id,email,raw_user_meta_data) values($1,$2,$3)",[uid(id),id+'@test.invalid',JSON.stringify({name:'Fixture '+id})]);
 ok(await scalar('select count(*)::int as value from app_user')===2,'Auth signup trigger creates matching application profiles');
 await db.exec("insert into wallet(\"userId\",name,balance) values(1,'Alice',100),(2,'Bob',50)");
 const cat=await scalar("select min(id) as value from category where type='EXPENSE'");
 await actor(1);
 ok(await scalar('select count(*)::int as value from wallet')===1,'signed-in user cannot read another private wallet');
 ok((await db.query('update wallet set balance=999 where "userId"=2 returning id')).rows.length===0,'signed-in user cannot update another wallet');
 const stamp=Date.now();
 for (const [cycle, days] of [['DAILY',1],['WEEKLY',7],['MONTHLY',31]]) {
  const due=stamp+3600000, next=due+days*86400000;
  const bill=(await db.query('insert into recurring_bill("userId",name,amount,"nextDueDate","cycleType") values(1,$1,12,$2,$1) returning id',[cycle,due])).rows[0].id;
  const complete=(expected,nextDue)=>db.query('select * from finance_complete_bill_reminder($1,$2,$3,$4,1)',[bill,expected,nextDue,cycle]);
  await actor(2);
  ok((await complete(due,next)).rows.length===0,cycle+' completion is owner-only');
  await actor(1);
  const completed=(await complete(due,next)).rows[0];
  ok(Number(completed?.completionLockedUntil)===next&&Number(completed?.nextDueDate)===next,cycle+' completion starts its countdown');
  ok((await complete(next,next+days*86400000)).rows.length===0,cycle+' cannot complete the next occurrence during the countdown');
  await actor(0);
  await db.query('update recurring_bill set "completionLockedUntil"=$1,"nextDueDate"=$1 where id=$2',[stamp-1000,bill]);
  await actor(1);
  ok((await complete(stamp-1000,next)).rows.length===1,cycle+' can complete again once the countdown expires');
 }
 const tx=(amount,type='EXPENSE')=>JSON.stringify({userId:1,walletId:1,categoryId:cat,amount,type,date:stamp});
 await db.query('select * from record_transaction($1)',[tx(10,'INCOME')]);
 const expense=(await db.query('select * from record_transaction($1)',[tx(5)])).rows[0];
 ok(await scalar('select balance as value from wallet where id=1')===105,'record RPC updates the real wallet through the complete schema');
 await denied(()=>db.query('select * from record_transaction($1)',[tx(.001)]),'sub-cent records are still rejected');
 const goal=(await db.query('insert into savings_goal("userId",name,"targetAmount","targetDate") values(1,\'Goal\',20,$1) returning id',[stamp+86400000])).rows[0].id;
 await db.query('select * from contribute_to_savings_goal(1,$1,1,5)',[goal]);
 ok(await scalar('select balance as value from wallet where id=1')===100,'savings RPC debits the wallet once');
 ok(await scalar('select "currentAmount" as value from savings_goal where id=$1',[goal])===5,'savings RPC records the contribution');
 await db.query('select * from edit_transaction($1)',[JSON.stringify({...expense,amount:7})]);
 ok(await scalar('select balance as value from wallet where id=1')===98,'edit RPC applies the changed amount atomically');
 await denied(()=>db.query('select * from account_delete_own(false,$1)',['1@test.invalid']),'account deletion still requires explicit confirmation');
 await denied(()=>db.query('insert into wallet("userId",name) values(1,$1)',['  aLiCe  ']),'card creation rejects an existing name regardless of case and outer spaces');
 const travel=(await db.query('insert into wallet("userId",name) values(1,$1) returning id,name',['  Travel  '])).rows[0];
 ok(travel.name==='Travel','a unique card name is stored without outer spaces');
 await denied(()=>db.query('update wallet set name=$1 where id=$2',[' ALICE ',travel.id]),'renaming cannot reuse another card name');
 await db.query('update wallet set name=$1 where id=1',[' ALICE ']);
 ok(await scalar('select name as value from wallet where id=1')==='ALICE','editing the same card can keep its own name');
 await db.query('insert into wallet("userId",name) values(1,$1)',['Bob']);
 ok(await scalar('select count(*)::int as value from wallet where name=$1',['Bob'])===1,'a name used by another account is still available');
 await denied(()=>db.query(`insert into wallet("userId",name) values(1,'Holiday'),(1,'HOLIDAY')`),'two duplicate names in one batch are rejected atomically');
 ok(await scalar(`select count(*)::int as value from wallet where lower(name)='holiday'`)===0,'a rejected duplicate batch creates no partial card');
 await denied(()=>db.query('insert into wallet("userId",name) values(1,$1)',['   ']),'blank card names are rejected by the database');
 await actor(null);
 await db.exec(`alter table wallet disable trigger wallet_card_name_unique;
  insert into wallet("userId",name) values(1,'alice');
  alter table wallet enable trigger wallet_card_name_unique;`);
 await actor(1);
 await denied(()=>db.query('insert into wallet("userId",name) values(1,$1)',['Alice']),'legacy duplicate names do not permit another duplicate');
 const billsCategory=await scalar(`select id as value from category where "userId" is null and name='Bills' and type='EXPENSE'`);
 for(const name of ['Bills',' bills ','账单','帳單'])
  await denied(()=>db.query('insert into category("userId",name,type) values(1,$1,\'EXPENSE\')',[name]),'default category name and localized alias cannot be created again: '+name);
 const hobbies=(await db.query('insert into category("userId",name,type) values(1,$1,\'EXPENSE\') returning id,name',[' Hobbies '])).rows[0];
 ok(hobbies.name==='Hobbies','unique category names are trimmed');
 await denied(()=>db.query('update category set name=$1 where id=$2',['BILLS',hobbies.id]),'category rename cannot take a default category name');
 await db.query('update category set name=$1 where id=$2',[' HOBBIES ',hobbies.id]);
 ok(await scalar('select name as value from category where id=$1',[hobbies.id])==='HOBBIES','category editing may keep its own name');
 await db.query('insert into category("userId",name,type) values(1,$1,\'INCOME\')',['Hobbies']);
 ok(await scalar('select count(*)::int as value from category where "userId"=1 and lower(name)=\'hobbies\'')===2,'income and expense category names are independent');
 await actor(2);
 await db.query('insert into category("userId",name,type) values(2,$1,\'EXPENSE\')',['Hobbies']);
 ok(await scalar('select count(*)::int as value from category where "userId"=2 and name=\'Hobbies\'')===1,'another account can use the same custom category name');
 await actor(1);
 await denied(()=>db.query(`insert into category("userId",name,type) values(1,'Fun','EXPENSE'),(1,'FUN','EXPENSE')`),'duplicate categories in one batch are rejected');
 ok(await scalar(`select count(*)::int as value from category where "userId"=1 and lower(name)='fun'`)===0,'rejected duplicate categories leave no partial creation');
 await actor(null);
 await db.query('update category set name=$1 where id=$2',['BILLS',billsCategory]);
 await db.exec(`alter table category disable trigger category_name_unique;
  insert into category("userId",name,type) values(1,'Bills','EXPENSE');
  alter table category enable trigger category_name_unique;`);
 const legacyCategory=await scalar(`select max(id) as value from category where "userId"=1 and name='Bills'`);
 await db.query('update transaction_record set "categoryId"=$1 where id=$2',[legacyCategory,expense.id]);
 await actor(1);
 await denied(()=>db.query('insert into category("userId",name,type) values(1,$1,\'EXPENSE\')',['Bills']),'existing duplicate categories do not allow another duplicate');
 const moved=await scalar('select wallet_transfer(1,$1,100,$2) as value',[travel.id,uid(901)]);
 ok(moved.wallets.find(w=>w.id===1).balance===97&&moved.wallets.find(w=>w.id===travel.id).balance===1
  &&moved.notice.type==='WALLET_TRANSFER'&&moved.notice.financeDetail.amountCents===100,
  'wallet transfer works through the complete fourteen-table schema and installed guards');
 // Returning public columns must work with the final group-card privacy grants.
 await actor(null);
 const renamedGroup=await scalar(`insert into group_table(name,"createdBy") values('Weekend',1) returning id as value`);
 await db.query('insert into group_member("groupId","userId") values($1,1),($1,2)',[renamedGroup]);
 await actor(1);
 const renamedRows=(await db.query('update group_table set name=$1 where id=$2 and "createdBy"=$3 returning id,name,"createdBy","createdAt"',
  ['Apartment Friends',renamedGroup,1])).rows;
 ok(renamedRows.length===1&&renamedRows[0].name==='Apartment Friends'&&renamedRows[0].createdBy===1,
  'owner rename returns the exact public columns used by the Android repository');
 await actor(2);
 const forbiddenRename=(await db.query('update group_table set name=$1 where id=$2 and "createdBy"=$3 returning id,name,"createdBy","createdAt"',
  ['Forged',renamedGroup,1])).rows;
 ok(forbiddenRename.length===0,'member rename returns no affected group even when the owner id is supplied');
 ok(await scalar('select name as value from group_table where id=$1',[renamedGroup])==='Apartment Friends',
  'members can read the saved group name but cannot replace it');
 await actor(1);
 const snapshot=()=>scalar(`select jsonb_build_object('wallets',(select jsonb_agg(to_jsonb(w) order by id) from wallet w),
 'records',(select jsonb_agg(to_jsonb(t) order by id) from transaction_record t),'goals',(select jsonb_agg(to_jsonb(g) order by id) from savings_goal g),
 'users',(select count(*) from app_user),'categories',(select count(*) from category)) as value`);
 await actor(null);const before=await snapshot();
 await db.exec(expenseDb);await db.exec(expenseDb);
 assert.deepEqual(await snapshot(),before);checks++;console.log('PASS repeat installation preserves users, records, balances, savings and seed categories');
 ok(await scalar("select count(*)::int as value from pg_trigger where tgname='on_auth_user_created_app_profile'")===1,'repeat installation does not duplicate the signup trigger');
 await db.exec('set role anon');
 await denied(()=>db.query('select * from wallet'),'anonymous users cannot read private financial tables');
 console.log('PASS '+checks+' complete expense database checks');
} catch(e) {console.error(e.message,e.detail??'',e.where??'');process.exitCode=1;} finally {await db.close();}
