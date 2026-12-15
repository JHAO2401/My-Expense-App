import assert from 'node:assert/strict';
import {expenseDb,functionDefinitions,triggerDefinition} from './expense-db.mjs';
import {PGlite} from '@electric-sql/pglite';
const db=new PGlite();let checks=0;
const uid=id=>'00000000-0000-0000-0000-'+String(id).padStart(12,'0');
const ok=(condition,label)=>{assert.ok(condition,label);checks++;console.log('PASS '+label);};
const value=async(sql,args=[])=>(await db.query(sql,args)).rows[0]?.value;
const rpc=(name,args=[])=>value('select public.'+name+'('+args.map((_,i)=>'$'+(i+1)).join(',')+') as value',args);
async function actor(id,work){await db.exec('reset role');await db.query("select set_config('request.jwt.claim.sub',$1,false)",[id?uid(id):'']);await db.exec(id?'set role authenticated':'set role anon');return work();}
async function admin(work){await db.exec('reset role');return work();}
async function denied(work,label){let rejected=false;try{await work();}catch{rejected=true;}ok(rejected,label);}
try {
 await db.exec(`
 create role authenticated;create role anon;create schema auth;create schema storage;
 create table auth.users(id uuid primary key);
 create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
 create table app_user(id bigint primary key,"authUserId" uuid references auth.users on delete cascade,email text,name text);
 create function current_app_user_id() returns bigint language sql stable security definer set search_path='' as $$select id from public.app_user where "authUserId"=auth.uid()$$;
 create table wallet(id bigint primary key,"userId" bigint references app_user on delete cascade,balance numeric);
 create table category(id bigint primary key,"userId" bigint references app_user on delete set null,name text);
 create table budget(id bigint primary key,"userId" bigint references app_user on delete cascade);
 create table savings_goal(id bigint primary key,"userId" bigint references app_user on delete cascade);
 create table savings_contribution(id bigint primary key,"userId" bigint references app_user on delete cascade);
 create table recurring_bill(id bigint primary key,"userId" bigint references app_user on delete cascade);
 create table group_table(id bigint primary key,"createdBy" bigint references app_user on delete cascade,
  chat jsonb default '{"revision":0,"messages":[]}',"groupCards" jsonb default '{"cards":{},"events":[]}');
 create table group_member("groupId" bigint references group_table on delete cascade,"userId" bigint references app_user on delete cascade);
 create table group_expense(id bigint primary key,"groupId" bigint references group_table on delete cascade,
  "paidBy" bigint references app_user on delete cascade,amount numeric,"splitBill" jsonb);
 create table expense_share("groupExpenseId" bigint references group_expense on delete cascade,"userId" bigint references app_user on delete cascade);
 create table transaction_record(id bigint primary key,"userId" bigint references app_user on delete cascade,"walletId" bigint references wallet on delete cascade,
  amount numeric,note text,"receiptImageUri" text,"groupExpenseId" bigint references group_expense on delete set null,"splitBill" jsonb);
 create table user_friend("userId" bigint references app_user on delete cascade,"friendId" bigint references app_user on delete cascade,chat jsonb);
 create table user_notification(id bigint primary key,"userId" bigint references app_user on delete cascade,"actorId" bigint references app_user on delete set null,type text,"splitSession" jsonb);
 create table storage.objects(bucket_id text,name text,owner_id text,primary key(bucket_id,name));
 grant usage on schema auth,public,storage to authenticated,anon;
 grant select,insert,delete on storage.objects to authenticated;
 alter table storage.objects enable row level security;
 create policy upload on storage.objects for insert to authenticated with check(owner_id=auth.uid()::text);
 `);
 for(const id of [1,2,3]){
  await db.query('insert into auth.users values($1)',[uid(id)]);
  await db.query('insert into app_user values($1,$2,$3,$4)',[id,uid(id),id+'@test.invalid','Person '+id]);
  await db.query('insert into wallet values($1,$1,100)',[id]);
  for(const table of ['budget','savings_goal','savings_contribution','recurring_bill'])await db.query('insert into '+table+' values($1,$1)',[id]);
  await db.query('insert into category values($1,$1,$2)',[id,'Category '+id]);
 }
 await db.exec(`insert into group_table(id,"createdBy") values(10,1),(20,2);
 insert into group_member values(10,1),(10,2),(20,1),(20,2),(20,3);
 insert into group_expense values(10,10,1,20,null),(20,20,2,30,null),(21,20,1,40,null);
 insert into expense_share values(10,1),(10,2),(20,1),(20,2),(21,1);
 insert into transaction_record values(1,1,1,10,'Own',null,null,null),(2,2,2,15,'Peer',null,10,null),(3,3,3,20,'Other',null,null,null);
 insert into user_friend values(1,2,'{}'),(2,1,'{}'),(2,3,'{}');
 insert into user_notification(id,"userId","actorId") values(1,1,2),(2,2,1),(3,2,3);
 update group_table set chat='{"revision":2,"messages":[{"id":"m1","senderId":1,"text":"private text","createdAt":1,"revision":1},{"id":"m2","senderId":2,"text":"peer text","createdAt":2,"revision":2}]}',
 "groupCards"='{"cards":{"1":{"userId":1,"name":"Secret card"},"2":{"userId":2,"name":"Peer card"}},"events":[{"id":"a","userId":1},{"id":"b","userId":2}],"hiddenViews":{"1":{"group":{}}}}' where id=20;
 `);
 const migration = functionDefinitions(['current_app_user_id']) +
  '\n' + triggerDefinition('social_protect_group_owner_membership') +
  '\n' + triggerDefinition('account_media_live_owner');
 await admin(()=>db.exec('alter table user_notification add column "financeDetail" jsonb, add column "billId" text, add column "groupId" bigint, add column status text'));
 await admin(()=>db.exec(migration));
 await db.exec("create policy account_erasure_media_delete on storage.objects for delete to authenticated using (((bucket_id = 'app-media'::text) AND (EXISTS ( SELECT 1\n   FROM jsonb_array_elements(account_deletion_media()) e(value)\n  WHERE (((e.value ->> 'name'::text) = objects.name) AND ((e.value ->> 'bucketId'::text) = objects.bucket_id))))));\ncreate policy account_erasure_media_read on storage.objects for select to authenticated using (((bucket_id = 'app-media'::text) AND (EXISTS ( SELECT 1\n   FROM jsonb_array_elements(account_deletion_media()) e(value)\n  WHERE (((e.value ->> 'name'::text) = objects.name) AND ((e.value ->> 'bucketId'::text) = objects.bucket_id))))));");
 ok(await actor(1,()=>rpc('account_deletion_policy'))==='self_only_files_before_account_v2','repeatable installation exposes the expected account deletion policy');
 const files=[['profile/1/a.png',1],['receipt/1/a.jpg',1],['wallet/1/a.gif',1],['group/10/a.png',2],['group-card/20/1/a.png',1],['profile/2/a.png',2],['group-card/20/2/a.png',2]];
 for(const [path,owner]of files)await admin(()=>db.query('insert into storage.objects values(\'app-media\',$1,$2)',[path,uid(owner)]));
 const ownFiles=await actor(1,()=>rpc('account_deletion_media'));
 ok(ownFiles.length===5,'cleanup includes own uploads, own member card and owned group files');
 ok(!ownFiles.some(f=>f.name==='profile/2/a.png'),'cleanup excludes another account private uploads');
 await denied(()=>actor(null,()=>rpc('account_deletion_media')),'anonymous caller cannot enumerate private files');
 await denied(()=>actor(null,()=>rpc('account_delete_own',[true,'1@test.invalid'])),'anonymous caller cannot delete an account');
 await denied(()=>actor(2,()=>rpc('account_delete_own',[true,'1@test.invalid'])),'a signed-in account cannot delete another email');
 await denied(()=>actor(1,()=>rpc('account_delete_own',[false,'1@test.invalid'])),'false confirmation deletes nothing');
 await denied(()=>actor(1,()=>rpc('account_delete_own',[null,'1@test.invalid'])),'missing confirmation deletes nothing');
 await denied(()=>actor(1,()=>rpc('account_delete_own',[true,'wrong@test.invalid'])),'wrong email confirmation deletes nothing');
 await denied(()=>actor(1,()=>rpc('account_delete_own',[true,'1@test.invalid'])),'incomplete Storage cleanup prevents final account deletion');
 ok(Number(await admin(()=>value('select count(*) as value from auth.users')))===3,'all rejected attempts preserve authentication accounts');
 const wrongDelete=await actor(1,()=>db.query('delete from storage.objects where name=$1 returning name',['profile/2/a.png']));
 ok(wrongDelete.rows.length===0,'Storage deletion cannot touch another account private image');
 for(const file of ownFiles)await actor(1,()=>db.query('delete from storage.objects where bucket_id=$1 and name=$2',[file.bucketId,file.name]));
 ok((await actor(1,()=>rpc('account_deletion_media'))).length===0,'Storage API-equivalent deletion empties only the caller cleanup list');
 // A failure late in deletion must roll back database records and chat changes.
 await admin(()=>db.exec(`create function auth.block_delete() returns trigger language plpgsql as $$begin raise exception 'injected failure';end;$$;
 create trigger block_delete before delete on auth.users for each row execute function auth.block_delete();`));
 await denied(()=>actor(1,()=>rpc('account_delete_own',[true,'1@test.invalid'])),'late database failure propagates rather than reporting success');
 ok(Number(await admin(()=>value('select count(*) as value from group_table')))===2,'late failure rolls back owned-group deletion');
 ok((await admin(()=>value('select chat as value from group_table where id=20'))).messages[0].text==='private text','late failure rolls back message erasure');
 await admin(()=>db.exec('drop trigger block_delete on auth.users'));
 const document={receipt:{userId:2},people:[{id:'user:1',userId:1,name:'Person 1'},{id:'user:2',userId:2,name:'Person 2'}],
  portions:[{people:['user:1','user:2']}],paidPeople:['user:1'],total:30};
 document.groupCardPayments={'1':{userId:1,cardName:'Secret card'},'2':{userId:2,cardName:'Peer card'}};
 await admin(()=>db.query('update group_expense set "splitBill"=$1 where id=20',[document]));
 await admin(()=>db.query(`insert into user_notification values(4,2,2,'bill_session',$1)`,[{document,status:'open',revision:1,joined:['1','2'],enteredAt:{'1':42,'2':43}}]));
 await admin(()=>db.query(`insert into user_notification values(5,2,2,'bill_session',$1)`,[{document,status:'saved',revision:1,joined:['1','2']}]));
 await admin(()=>db.query('update transaction_record set "splitBill"=$1 where id=2',[{...document,receipt:{userId:1}}]));
 ok(await actor(1,()=>rpc('account_delete_own',[true,' 1@TEST.INVALID ']))===true,'confirmed email deletes exactly the current authentication account');
 ok(Number(await admin(()=>value('select count(*) as value from auth.users where id=$1',[uid(1)])))===0,'authentication identity is permanently removed');
 ok(Number(await admin(()=>value('select count(*) as value from app_user where id=1')))===0,'application profile is permanently removed');
 for(const table of ['wallet','transaction_record','budget','category','savings_goal','savings_contribution','recurring_bill']){
  ok(Number(await admin(()=>value('select count(*) as value from '+table+' where "userId"=1')))===0,'all own '+table+' rows are removed');
 }
 ok(Number(await admin(()=>value('select count(*) as value from group_table where id=10')))===0,'owned group is deleted without owner-membership trigger conflict');
 ok(Number(await admin(()=>value('select count(*) as value from group_table where id=20')))===1,'another owner group remains');
 const peerGroup=await admin(()=>value('select jsonb_build_object(\'chat\',chat,\'cards\',"groupCards") as value from group_table where id=20'));
 ok(!peerGroup.cards.cards['1']&&!peerGroup.cards.events.some(e=>e.userId===1)&&!peerGroup.cards.hiddenViews['1'],'member card, activity and private view preferences are erased from another group');
 ok(peerGroup.chat.messages[0].deleted&&peerGroup.chat.messages[0].senderId===0&&!peerGroup.chat.messages[0].text,'authored group message content is removed with an anonymous tombstone');
 ok(peerGroup.chat.messages[0].revision>2&&peerGroup.chat.revision>2,'offline clients receive deletion revisions');
 ok(peerGroup.chat.messages[1].text==='peer text','other authors messages stay unchanged');
 const peerBill=await admin(()=>value('select "splitBill" as value from group_expense where id=20'));
 ok(peerBill.people[0].userId===null&&peerBill.people[0].name==='Deleted account'&&peerBill.portions[0].people[0]==='deleted:1','another owner shared bill retains amounts with deleted participant anonymized');
 ok(!peerBill.groupCardPayments['1']&&peerBill.groupCardPayments['2'].cardName==='Peer card','deleted member card snapshots are removed without breaking other payment records');
 const openSession=await admin(()=>value('select "splitSession" as value from user_notification where id=4'));
 ok(openSession.document.people.length===1&&openSession.document.portions.length===0,'active session removes deleted member and returns their assignments');
 ok(!openSession.joined.includes('1')&&!openSession.enteredAt['1']&&openSession.revision===2,'session entry and presence records are removed with a new revision');
 const savedSession=await admin(()=>value('select "splitSession" as value from user_notification where id=5'));
 ok(savedSession.document.people[0].name==='Deleted account'&&!savedSession.document.groupCardPayments['1'],'retained recent bill anonymizes identity and removes member card snapshot');
 ok(Number(await admin(()=>value('select amount as value from transaction_record where id=2')))===15,'another member personal amount is preserved after source deletion');
 ok((await admin(()=>value('select "splitBill" as value from transaction_record where id=2')))===null,'copied document belonging to deleted host no longer exposes their identity');
 ok(Number(await admin(()=>value('select balance as value from wallet where id=2')))===100,'other wallet balance is unchanged');
 ok(Number(await admin(()=>value('select count(*) as value from user_notification where "userId"=1 or "actorId"=1')))===0,'sent and received notifications are removed');
 ok(Number(await admin(()=>value('select count(*) as value from user_friend where "userId"=1 or "friendId"=1')))===0,'friendship and private chat rows are removed');
 ok(Number(await admin(()=>value('select count(*) as value from storage.objects')))===2,'other private files are preserved');
 await denied(()=>actor(1,()=>rpc('account_delete_own',[true,'1@test.invalid'])),'deleted account cannot reuse an old token');
 await denied(()=>actor(1,()=>db.query('insert into storage.objects values(\'app-media\',\'profile/1/stale.png\',$1)',[uid(1)])),'old token cannot recreate uploaded files');
 ok(Number(await admin(()=>value("select count(*) as value from information_schema.tables where table_schema='public' and table_type='BASE TABLE'")))===14,'account deletion retains fourteen application tables');
 console.log('Passed '+checks+' account PostgreSQL checks.');
} finally {await db.close();}
