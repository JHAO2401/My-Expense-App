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

function document(n,mode='EQUAL',percentages={},groupId=null){
 const id=bill(n);
 return {id,groupId,exchangeRate:'1',paidPeople:[],allocationMode:mode,percentages,portions:[],
 receipt:{id,userId:1,merchant:'Cafe',purchaseDate:1795248000000,dateKnown:true,timeKnown:true,savedAt:1795248000000,
 total:'10.00',subtotal:'10.00',tax:'0.00',currency:'MYR',category:null,wallet:null,walletId:null,codes:[],
 items:[{name:'Lunch',quantity:'1',amount:'10.00'}],pages:['receipt/1/'+id+'-page-1-test.jpg'],originalPages:[],reviewed:true},
 people:[1,2].map(userId=>({id:'user:'+userId,userId,name:'Person '+userId}))};
}
async function publish(doc){
 await admin();await db.query("insert into storage.objects(bucket_id,name,owner_id) values('app-media',$1,$2)",[doc.receipt.pages[0],uid(1)]);
 await actor(1);return rpc('split_session_publish',[doc,null]);
}
async function basis(doc){await admin();return rpc('split_session_card_basis',[doc]);}
async function confirm(state,user,wallet){
 const b=await basis(state.document);await actor(user);
 return rpc('split_session_confirm_card',[1,state.billId,wallet,true,b]);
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
 await db.exec(`insert into user_friend("userId","friendId") values(1,2),(2,1);
 insert into wallet("userId",name,balance,"isDefault") values(1,'Cash',100,true),(2,'Cash',100,true);`);

 await db.exec(expenseDb);await db.exec(expenseDb);
 await actor(1);ok(await rpc('split_allocation_policy')==='default_equal_percentage_v1','app can verify the installed allocation policy');
 await actor(null);await denied(()=>rpc('split_allocation_policy'),'anonymous policy access is denied');
 await admin();
 const thirds=document(1);thirds.people.push({id:'user:3',name:'Person 3',userId:3});thirds.receipt.total='10.01';thirds.receipt.tax='0.01';
 let q=await rpc('split_bill_quote',[thirds]);
 ok(q.map(x=>x.totalCents).join(',')==='334,334,333','Equal conserves the tax remainder fairly');
 const pct=document(2,'PERCENTAGE',{'user:1':3333,'user:2':3333,'user:3':3334});
 pct.people=thirds.people;pct.exchangeRate='4.123';
 q=await rpc('split_bill_quote',[pct]);
 ok(q.map(x=>x.totalCents).join(',')==='333,333,334','Percentage receipt rounding matches the app');
 ok(q.map(x=>x.baseCents).join(',')==='1374,1374,1375','Percentage currency rounding matches the app');
 for(const percentages of [{'user:1':10001},{'user:1':6000,'user:2':5000},{stranger:10000},{'user:1':-1},{'user:1':50.5}])
  await denied(()=>rpc('split_bill_quote',[{...document(3,'PERCENTAGE'),percentages}]),'invalid percentages are rejected');
 await denied(()=>rpc('split_bill_quote',[document(4,'UNKNOWN')]),'unknown allocation mode is rejected');
 let s=await publish(document(5,'PERCENTAGE'));
 ok(s.status==='open','a zero-percent draft can be published');
 await actor(1);await rpc('split_invite_friend',[s.billId,2,'Percent test']);
 await actor(3);await denied(()=>rpc('split_session_set_percentage',[1,s.billId,'user:3',1,bill(90)]),'outsiders cannot edit percentages');
 await actor(2);s=await rpc('split_session_join',[1,s.billId]);
 await denied(()=>rpc('split_session_set_percentage',[1,s.billId,'user:1',1000,bill(91)]),'participants cannot edit someone else percentage');
 s=await rpc('split_session_set_percentage',[1,s.billId,'user:2',6000,bill(92)]);
 ok(s.document.percentages['user:2']===6000,'joined participant can edit their own percentage');
 const revision=s.revision;
 s=await rpc('split_session_set_percentage',[1,s.billId,'user:2',6000,bill(92)]);
 ok(s.revision===revision,'retrying the same percentage request is idempotent');
 await denied(()=>rpc('split_session_set_percentage',[1,s.billId,'user:2',5000,bill(92)]),'request reuse with different values is rejected');
 await actor(1);
 await denied(()=>rpc('split_session_set_percentage',[1,s.billId,'user:1',4001,bill(93)]),'combined percentages cannot exceed 100');
 const incompleteBasis=await basis(s.document);await actor(2);
 await denied(()=>rpc('split_session_confirm_card',[1,s.billId,2,true,incompleteBasis]),'partial percentages cannot be confirmed');
 await actor(1);s=await rpc('split_session_set_percentage',[1,s.billId,'user:1',4000,bill(94)]);
 s=await confirm(s,2,2);ok(s.ownPayment.baseCents===600,'participant card confirmation uses their percentage');
 const oldBasis=await basis(s.document);
 await actor(1);s=await rpc('split_session_set_percentage',[1,s.billId,'user:1',3000,bill(95)]);
 ok(s.document.paidPeople.length===0,'changing a percentage clears payment confirmations');
 await actor(2);s=await rpc('split_session_read',[1,s.billId]);
 ok(s.ownPayment===null,'another device sees its old approval invalidated');
 await denied(()=>rpc('split_session_confirm_card',[1,s.billId,2,true,oldBasis]),'a stale card basis is rejected');
 await actor(1);s=await rpc('split_session_set_percentage',[1,s.billId,'user:1',4000,bill(96)]);
 await denied(()=>rpc('split_session_assign',[1,s.billId,0,'user:1',false,bill(97)]),'Percentage items cannot be assigned');
 s=await confirm(s,1,1);s=await confirm(s,2,2);
 await actor(1);s=await rpc('split_session_save',[s.billId,s.revision,1]);
 ok(s.status==='saved'&&s.transactionId>0,'Percentage saves real Custom records after confirmations');
 await admin();
 ok(await value('select amount as value from transaction_record where "userId"=2 and "splitBill"->>\'id\'=$1',[s.billId])===6,'saved participant record contains its 60 percent share');
 await actor(1);
 s=await publish(document(6,'PERCENTAGE',{'user:1':0,'user:2':10000}));
 await rpc('split_invite_friend',[s.billId,2,'Zero share']);await actor(2);s=await rpc('split_session_join',[1,s.billId]);
 s=await rpc('split_session_set_percentage',[1,s.billId,'user:2',10000,bill(98)]);
 s=await confirm(s,1,1);s=await confirm(s,2,2);await actor(1);
 s=await rpc('split_session_save',[s.billId,s.revision,1]);
 ok(s.status==='saved','a zero-percent host can save a fully allocated bill');
 const retry=await rpc('split_session_save',[s.billId,s.revision,1]);
 ok(retry.transactionId===s.transactionId,'zero-share save retries reuse the original receipt anchor');
 await denied(()=>rpc('split_zero_allocation_record',[s.document,1]),'clients cannot call the private zero-share validator');
 await denied(()=>db.exec(`insert into transaction_record("walletId","userId",amount,type,date) values(1,1,0,'EXPENSE',1795248000000)`),
  'ordinary zero expenses remain invalid','Invalid expense amount');
 await denied(()=>db.query('update transaction_record set amount=0 where "userId"=1 and amount>0'),'positive expenses cannot be changed into zero-share anchors');
 const groupId=await group(1,'Equal cards',[2]);
 await actor(1);await rpc('group_cards_save',[groupId,'Host card','#7968F2',10000,0,bill(100)]);
 await actor(2);await rpc('group_cards_save',[groupId,'Friend card','#7968F2',10000,0,bill(101)]);
 s=await publish(document(7,'EQUAL',{},groupId));await actor(1);await rpc('split_remind_person',[s.billId,2,'Equal',groupId]);
 await actor(2);s=await rpc('split_session_join',[1,s.billId]);
 s=await confirm(s,1,null);s=await confirm(s,2,null);
 await actor(1);s=await rpc('split_session_save',[s.billId,s.revision,null]);
 ok(s.status==='saved'&&s.groupExpenseId>0,'Equal saves real group-card shares');
 await admin();
 ok(await value('select "splitType" as value from group_expense where id=$1',[s.groupExpenseId])==='EQUAL','saved group metadata identifies Equal mode');
 ok(await value('select sum("amountOwed") as value from expense_share where "groupExpenseId"=$1',[s.groupExpenseId])===10,'group shares conserve the complete bill');
 const forgotten=await rpc('account_forget_bill',[pct,2]);
 ok(forgotten.percentages['deleted:2']===3333&&!('user:2' in forgotten.percentages),'account cleanup preserves historical percentage weights');
 s=await publish(document(8,'PERCENTAGE',{'user:1':2500,'user:2':7500},groupId));
 await actor(1);await rpc('split_remind_person',[s.billId,2,'Percentage',groupId]);
 await actor(2);s=await rpc('split_session_join',[1,s.billId]);
 s=await confirm(s,1,null);s=await confirm(s,2,null);await actor(1);
 s=await rpc('split_session_save',[s.billId,s.revision,null]);await admin();
 ok(await value('select "splitType" as value from group_expense where id=$1',[s.groupExpenseId])==='PERCENT','Percentage group saves identify their method');
 ok(await value('select "amountOwed" as value from expense_share where "groupExpenseId"=$1 and "userId"=2',[s.groupExpenseId])===7.5,
  'Percentage group shares store the correct person amount');
 s=await publish(document(9,'EQUAL',{},groupId));await actor(1);await rpc('split_remind_person',[s.billId,2,'Switch modes',groupId]);
 await actor(2);s=await rpc('split_session_join',[1,s.billId]);s=await confirm(s,2,null);
 await actor(1);s=await rpc('split_session_publish',[{...s.document,allocationMode:'PERCENTAGE',percentages:{'user:1':0,'user:2':0}},s.revision]);
 ok(s.document.paidPeople.length===0,'switching mode invalidates previous confirmations');
 await actor(2);s=await rpc('split_session_read',[1,s.billId]);
 ok(s.ownPayment===null,'joined devices lose stale approval after a mode switch');
 await actor(1);await rpc('split_session_close',[s.billId]);await admin();
 await db.exec(expenseDb);
 ok((await rpc('split_bill_quote',[thirds])).map(x=>x.totalCents).join(',')==='334,334,333','standalone allocation upgrade remains repeatable after saving');
 console.log(checks+' split mode checks passed');
}catch(e){console.error(e.message,e.where??'');process.exitCode=1;}finally{await db.close();}
