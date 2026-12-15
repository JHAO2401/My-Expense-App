import assert from 'node:assert/strict';
import {PGlite} from '@electric-sql/pglite';
import {expenseDb} from './expense-db.mjs';
const db=new PGlite();let checks=0;
const ok=(condition,label)=>{assert.ok(condition,label);checks++;console.log('PASS '+label);};
const uid=n=>'00000000-0000-0000-0000-'+String(n).padStart(12,'0');
const bill=n=>'60000000-0000-4000-8000-'+String(n).padStart(12,'0');
const value=async(sql,args=[])=>(await db.query(sql,args)).rows[0]?.value;
const rpc=(name,args=[])=>value('select public.'+name+'('+args.map((_,i)=>'$'+(i+1)).join(',')+') as value',args);
async function actor(id){await db.exec('reset role');await db.query("select set_config('request.jwt.claim.sub',$1,false)",[id?uid(id):'']);await db.exec(id?'set role authenticated':'set role anon');}
async function admin(){await db.exec('reset role');}
async function denied(work,label,token){let failure;try{await work();}catch(e){failure=e;}ok(!!failure&&(!token||failure.message.includes(token)),label);}
async function group(owner,name,others=[]){
 await actor(owner);const id=await rpc('social_create_group',[name,[]]);
 await admin();for(const member of others)await db.query('insert into group_member("groupId","userId") values($1,$2)',[id,member]);
 return id;
}
async function publish(n,host,groupId,people){
 const id=bill(n),path='receipt/'+host+'/'+id+'-page-1-test.jpg';
 await admin();await db.query("insert into storage.objects(bucket_id,name,owner_id) values('app-media',$1,$2)",[path,uid(host)]);
 const doc={id,groupId,exchangeRate:'1',paidPeople:[],
  receipt:{id,userId:host,merchant:'Cafe',purchaseDate:1795248000000,dateKnown:true,timeKnown:true,savedAt:1795248000000,
   total:'10.00',subtotal:'10.00',tax:'0.00',currency:'MYR',category:null,wallet:null,walletId:null,codes:[],
   items:[{name:'Lunch',quantity:'1',amount:'10.00'}],pages:[path],originalPages:[],reviewed:true},
  people:people.map(userId=>({id:'user:'+userId,userId,name:'Person '+userId})),
  portions:[{id:bill(100+n),itemIndex:0,quantity:'1',people:['user:'+host]}]};
 await actor(host);return rpc('split_session_publish',[doc,null]);
}
try{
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
 alter table storage.objects enable row level security;alter table realtime.messages enable row level security;
 `);
 await db.exec(expenseDb);await db.exec(expenseDb);
 for(const id of [1,2,3])await db.query('insert into auth.users(id,email) values($1,$2)',[uid(id),id+'@test.invalid']);
 const main=await group(1,'Apartment Friends',[2]);
 const quiet=await group(3,'Other group');
 await actor(1);
 ok(await rpc('group_removal_blocked',[main])===false,'a group without an open split is removable');
 await denied(()=>rpc('group_has_open_split',[main]),'internal existence helper is not callable by app clients');
 await actor(3);await denied(()=>rpc('group_removal_blocked',[main]),'an outsider cannot inspect another group');
 await actor(null);await denied(()=>rpc('group_removal_blocked',[main]),'anonymous preflight is rejected');
 await publish(1,1,null,[1]);
 await actor(1);ok(await rpc('group_removal_blocked',[main])===false,'an unrelated Custom split does not block a group');
 const open=await publish(2,2,main,[2,1]);
 ok(open.status==='open','a real member-hosted group split publishes successfully');
 await actor(1);
 ok(await rpc('group_removal_blocked',[main])===true,'owner sees a member-hosted split despite private notification RLS');
 await denied(()=>db.query('delete from group_table where id=$1',[main]),'direct owner deletion is blocked','group_split_in_progress');
 await denied(()=>rpc('social_leave_group',[main,2,false]),'owner cannot transfer and leave during the split','group_split_in_progress');
 ok(await value('select "createdBy" as value from group_table where id=$1',[main])===1,'rejected departure retains the original owner');
 ok(await value('select count(*)::int as value from group_member where "groupId"=$1',[main])===2,'rejected departure retains every membership');
 await db.query('update group_table set name=$1 where id=$2',['Renamed apartment',main]);
 ok(await value('select name as value from group_table where id=$1',[main])==='Renamed apartment','ordinary name editing remains available');
 await denied(()=>rpc('account_deletion_media'),'account cleanup stops before deleting active bill photos','group_split_in_progress');
 await denied(()=>rpc('account_delete_own',[true,'1@test.invalid']),'account deletion cannot bypass an active owned group','group_split_in_progress');
 await admin();
 ok(await value("select count(*)::int as value from storage.objects where name like 'receipt/2/%'")===1,'blocked cleanup preserves the other host receipt');
 await db.query('update user_notification set "isDismissed"=true,"isRead"=true where type=\'bill_session\' and "billId"=$1',[bill(2)]);
 await actor(1);ok(await rpc('group_removal_blocked',[main])===true,'dismissed and read session notices still block removal');
 await actor(2);
 await denied(()=>rpc('social_leave_group',[main,null,false]),'a member cannot leave while its group split is open','group_split_in_progress');
 try{await db.query('delete from group_member where "groupId"=$1 and "userId"=2',[main]);}catch(e){assert.ok(e.message.includes('group_split_in_progress'));}
 ok(await value('select count(*)::int as value from group_member where "groupId"=$1 and "userId"=2',[main])===1,
  'direct self-removal cannot bypass the leave RPC');
 await actor(3);
 await db.query('delete from group_table where id=$1',[quiet]);
 ok(await value('select count(*)::int as value from group_table where id=$1',[quiet])===0,'another group remains independently removable');
 await publish(3,1,main,[1,2]);
 await actor(2);await rpc('split_session_close',[bill(2)]);
 await actor(1);ok(await rpc('group_removal_blocked',[main])===true,'ending one bill does not unlock a second open bill');
 await rpc('split_session_close',[bill(3)]);
 ok(await rpc('group_removal_blocked',[main])===false,'End split releases the block after all open bills end');
 ok(Array.isArray(await rpc('account_deletion_media')),'account media readiness recovers after the splits end');
 await publish(4,1,main,[1,2]);
 await admin();
 await db.query('update user_notification set "splitSession"=jsonb_set("splitSession",\'{document,paidPeople}\',$1) where type=\'bill_session\' and "billId"=$2',
  [JSON.stringify(['user:1','user:2']),bill(4)]);
 await actor(1);ok(await rpc('group_removal_blocked',[main])===true,'assigned or confirmed people do not replace the final saved state');
 await admin();
 await db.query('update user_notification set "splitSession"=jsonb_set("splitSession",\'{status}\',\'"saved"\') where type=\'bill_session\' and "billId"=$1',[bill(4)]);
 await actor(1);
 ok(await rpc('group_removal_blocked',[main])===false,'a completed saved split releases removal');
 ok(await rpc('social_leave_group',[main,2,false])==='transferred','owner can transfer and leave after completion');
 await actor(2);
 ok(await value('select "createdBy" as value from group_table where id=$1',[main])===2,'the successor becomes owner only after completion');
 await db.query('delete from group_table where id=$1',[main]);
 ok(await value('select count(*)::int as value from group_table where id=$1',[main])===0,'owner deletion works after completion and membership cascades finish');
 await admin();
 await denied(()=>db.query('update user_notification set "groupId"=$1 where type=\'bill_session\' and "billId"=$2',[main,bill(1)]),
  'an open publisher cannot attach to an already deleted group','no longer available');
 const solo=await group(3,'Solo');
 await publish(5,3,solo,[3]);
 await actor(3);
 await denied(()=>rpc('social_leave_group',[solo,null,true]),'the last owner cannot Delete & leave during an open split','group_split_in_progress');
 await rpc('split_session_close',[bill(5)]);
 ok(await rpc('social_leave_group',[solo,null,true])==='deleted','Delete & leave succeeds after End split');
 const funded=await group(1,'Member balances',[2,3]);
 await actor(2);
 await rpc('group_cards_save',[funded,'Member card','#7968F2',10000,0,bill(900)]);
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,2])===true,'owner cannot remove a member with a positive group balance');
 await denied(()=>db.query('delete from group_member where "groupId"=$1 and "userId"=2',[funded]),
  'direct owner deletion cannot bypass the balance check','group_member_has_balance');
 ok(await value('select count(*)::int as value from group_member where "groupId"=$1 and "userId"=2',[funded])===1,
  'rejected removal preserves the membership');
 await denied(()=>rpc('group_member_has_balance',[funded,2]),'raw private balance helper remains unavailable to app callers');
 await actor(2);
 await denied(()=>rpc('group_member_removal_blocked',[funded,3]),'ordinary members cannot query removal eligibility');
 await rpc('group_cards_set_privacy',[funded,2,true,true,1,bill(901)]);
 await actor(1);
 const hidden=await rpc('group_cards_get',[funded]);
 ok(hidden.cards.find(c=>c.userId===2).moneyHidden,'fixture card balance is hidden from the owner');
 ok(await rpc('group_member_removal_blocked',[funded,2])===true,'hidden money and information cannot bypass balance protection');
 await admin();
 const expense=await value('insert into group_expense("groupId","paidBy",amount,description,date) values($1,1,100,\'Fixture\',1) returning id as value',[funded]);
 await db.query('insert into expense_share("groupExpenseId","userId","amountOwed") values($1,2,40)',[expense]);
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,2])===true,'partially spent budgets remain blocked');
 await admin();await db.query('update expense_share set "amountOwed"=120 where "groupExpenseId"=$1 and "userId"=2',[expense]);
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,2])===true,'negative group balances also prevent removal');
 await denied(()=>db.query('delete from group_member where "groupId"=$1 and "userId"=2',[funded]),
  'negative-balance removal is rejected on the server','group_member_has_balance');
 await admin();await db.query('update expense_share set "amountOwed"=100 where "groupExpenseId"=$1 and "userId"=2',[expense]);
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,2])===false,'a fully spent nonzero budget has zero balance and may be removed');
 // The value must be rechecked at the mutation, after a previously successful preflight.
 await actor(2);await rpc('group_cards_save',[funded,'Member card','#7968F2',11000,2,bill(902)]);
 await actor(1);
 await denied(()=>db.query('delete from group_member where "groupId"=$1 and "userId"=2',[funded]),
  'a new balance after preflight still blocks actual removal','group_member_has_balance');
 await actor(2);await rpc('group_cards_save',[funded,'Member card','#7968F2',10000,3,bill(903)]);
 await actor(1);
 const removed=(await db.query('delete from group_member where "groupId"=$1 and "userId"=2 returning "groupId","userId"',[funded])).rows;
 ok(removed.length===1,'clearing the remaining balance permits the owner removal');
 ok(await value('select "amountOwed" as value from expense_share where "groupExpenseId"=$1 and "userId"=2',[expense])===100,
  'zero-balance removal preserves historical shares');
 await admin();
 await db.query('insert into expense_share("groupExpenseId","userId","amountOwed") values($1,3,5)',[expense]);
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,3])===true,'missing cards with outstanding assigned expenses are not treated as zero');
 await admin();await db.query('update expense_share set "amountOwed"=0 where "groupExpenseId"=$1 and "userId"=3',[expense]);
 await db.query('insert into wallet("userId",name,balance) values(3,\'Personal savings\',999)');
 await actor(1);
 ok(await rpc('group_member_removal_blocked',[funded,3])===false,'personal wallet money does not block a zero group balance');
 await db.query('delete from group_member where "groupId"=$1 and "userId"=3',[funded]);
 ok(await value('select count(*)::int as value from group_member where "groupId"=$1 and "userId"=3',[funded])===0,
  'a zero-balance member is removed successfully');
 await actor(3);ok(await value('select balance as value from wallet where "userId"=3')===999,'removal does not change personal wallet money');
 console.log('Passed '+checks+' group lifecycle PostgreSQL checks.');
}catch(e){console.error(e.message,e.where??'');process.exitCode=1;}finally{await db.close();}
