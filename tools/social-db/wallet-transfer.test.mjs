import assert from 'node:assert/strict';
import {PGlite} from '@electric-sql/pglite';
import {functionDefinitions} from './expense-db.mjs';
const db=new PGlite();let checks=0;
const ok=(condition,label)=>{assert.ok(condition,label);checks++;console.log('PASS '+label);};
const uid=n=>'00000000-0000-0000-0000-'+String(n).padStart(12,'0');
const req=n=>'50000000-0000-4000-8000-'+String(n).padStart(12,'0');
const value=async(sql,args=[])=>(await db.query(sql,args)).rows[0]?.value;
const call=(from,to,cents,id)=>value('select wallet_transfer($1,$2,$3,$4) as value',[from,to,cents,id]);
async function actor(id) {await db.exec('reset role');await db.query("select set_config('request.jwt.claim.sub',$1,false)",[id?uid(id):'']);await db.exec(id?'set role authenticated':'set role anon');}
async function admin() {await db.exec('reset role');}
async function snapshot() {return value('select jsonb_agg(jsonb_build_array(id,balance) order by id) as value from wallet');}
async function denied(work,label) {let failed=false;try{await work();}catch{failed=true;}ok(failed,label);}
try {
 await db.exec(`
 create role authenticated;create role anon;create schema auth;
 create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
 create table app_user(id bigint primary key,"authUserId" uuid);
 create function current_app_user_id() returns bigint language sql stable security definer set search_path='' as $$select id from public.app_user where "authUserId"=auth.uid()$$;
 create table wallet(id bigint primary key,"userId" bigint,name text,balance double precision,"isDefault" boolean default false);
 create table user_notification(id bigint generated always as identity primary key,"userId" bigint,type text,title text,message text,
 "isRead" boolean default false,"isDismissed" boolean default false,"eventKey" text,"financeDetail" jsonb);
 create table transaction_record(id bigint,amount double precision,type text);
 create table savings_goal(id bigint,"currentAmount" double precision);
 create table budget(id bigint,amount double precision);
 grant usage on schema public,auth to authenticated,anon;
 grant select,update on wallet,user_notification to authenticated;
 alter table wallet enable row level security;alter table user_notification enable row level security;
 create policy wallet_owner on wallet for all to authenticated using("userId"=current_app_user_id()) with check("userId"=current_app_user_id());
 create policy notice_owner on user_notification for all to authenticated using("userId"=current_app_user_id()) with check("userId"=current_app_user_id());
 insert into wallet values(11,1,'Cash',100,true),(12,1,'Travel',20,false),(21,2,'Other',50,true);
 insert into transaction_record values(1,5,'EXPENSE');insert into savings_goal values(1,30);insert into budget values(1,100);
 `);
 for(const id of [1,2])await db.query('insert into app_user values($1,$2)',[id,uid(id)]);
 const sql=functionDefinitions([], ['wallet_transfer']);
 ok(!/\b(create|alter|drop)\s+(table|index|trigger)\b/i.test(sql),'transfer installation adds no tables, columns, indexes or triggers');
 await db.exec(sql);await db.exec(sql);
 const beforeFinancial=await value(`select jsonb_build_object('records',(select jsonb_agg(to_jsonb(t)) from transaction_record t),
 'goals',(select jsonb_agg(to_jsonb(g)) from savings_goal g),'budgets',(select jsonb_agg(to_jsonb(b)) from budget b)) as value`);
 await actor(1);
 const first=await call(11,12,1250,req(1));
 ok(first.wallets.length===2&&first.wallets.every(w=>w.userId===1),'transfer returns only the caller cards');
 ok(first.wallets.find(w=>w.id===11).balance===87.5&&first.wallets.find(w=>w.id===12).balance===32.5,'debit and credit move the same exact cents');
 ok(first.wallets.reduce((n,w)=>n+w.balance,0)===120,'combined wallet money is unchanged');
 ok(first.wallets.find(w=>w.id===11).isDefault,'default card selection is unchanged');
 ok(first.notice.type==='WALLET_TRANSFER'&&first.notice.financeDetail.amountCents===1250,'existing notification data records the transfer receipt');
 const afterFirst=await snapshot();
 const retry=await call(11,12,1250,req(1));
 assert.deepEqual(await snapshot(),afterFirst);checks++;
 ok(retry.notice.id===first.notice.id,'a lost-reply retry returns the same receipt without moving money twice');
 await denied(()=>call(11,12,1300,req(1)),'one request id cannot carry a changed amount');
 await denied(()=>call(12,11,1250,req(1)),'one request id cannot swap its cards');
 await denied(()=>call(11,11,100,req(2)),'same-card transfer rejected');
 for(const amount of [0,-1,null,100000000000001])await denied(()=>call(11,12,amount,req(3)),'invalid transfer amount rejected: '+amount);
 await denied(()=>call(11,12,9000,req(4)),'insufficient source balance rejected');
 await denied(()=>call(11,21,100,req(5)),'foreign destination rejected');
 await denied(()=>call(21,11,100,req(6)),'foreign source rejected');
 assert.deepEqual(await snapshot(),afterFirst);checks++;console.log('PASS rejected transfers leave every balance unchanged');
 await admin();
 await db.exec(`create function fail_transfer_destination() returns trigger language plpgsql as $$begin
 if new.id=12 and current_setting('test.fail_transfer',true)='yes' then raise exception 'injected destination failure';end if;return new;end;$$;
 create trigger fail_transfer_destination before update on wallet for each row execute function fail_transfer_destination();`);
 await db.exec("select set_config('test.fail_transfer','yes',false)");
 await actor(1);
 await denied(()=>call(11,12,100,req(7)),'a destination failure rejects the entire transfer');
 assert.deepEqual(await snapshot(),afterFirst);checks++;console.log('PASS failed credit rolls back the earlier debit');
 await admin();await db.exec("select set_config('test.fail_transfer','no',false)");
 await db.exec(`create function fail_transfer_receipt() returns trigger language plpgsql as $$begin
 if current_setting('test.fail_receipt',true)='yes' then raise exception 'injected receipt failure';end if;return new;end;$$;
 create trigger fail_transfer_receipt before insert on user_notification for each row execute function fail_transfer_receipt();
 select set_config('test.fail_receipt','yes',false);`);
 await actor(1);
 await denied(()=>call(11,12,100,req(8)),'receipt failure rejects the entire transfer');
 assert.deepEqual(await snapshot(),afterFirst);checks++;console.log('PASS missing receipt cannot leave committed balance changes');
 await admin();await db.exec("select set_config('test.fail_receipt','no',false)");await actor(1);
 await db.query('update user_notification set "isDismissed"=true where id=$1',[first.notice.id]);
 const dismissedRetry=await call(11,12,1250,req(1));
 ok(dismissedRetry.notice.isDismissed,'dismissed receipts still protect a retry');
 const exact=await call(11,12,8750,req(9));
 ok(exact.wallets.find(w=>w.id===11).balance===0&&exact.wallets.find(w=>w.id===12).balance===120,'the exact remaining balance can be transferred');
 await actor(2);await denied(()=>call(11,12,100,req(10)),'another signed-in account cannot move these balances');
 await actor(null);await denied(()=>call(11,12,100,req(11)),'anonymous transfers rejected');
 await admin();
 const afterFinancial=await value(`select jsonb_build_object('records',(select jsonb_agg(to_jsonb(t)) from transaction_record t),
 'goals',(select jsonb_agg(to_jsonb(g)) from savings_goal g),'budgets',(select jsonb_agg(to_jsonb(b)) from budget b)) as value`);
 assert.deepEqual(afterFinancial,beforeFinancial);checks++;console.log('PASS income, expenses, budgets and savings remain untouched');
 ok(await value('select balance as value from wallet where id=21')===50,'other accounts money is unchanged');
 ok(await value('select count(*)::int as value from user_notification')===2,'failed and replayed requests create no duplicate receipts');
 await db.exec('update wallet set balance=1.005 where id=11;update wallet set balance=2.004 where id=12');
 await actor(1);
 const fractional=await call(11,12,100,req(12));
 ok(Math.abs(fractional.wallets.find(w=>w.id===11).balance-.005)<1e-12
  &&Math.abs(fractional.wallets.find(w=>w.id===12).balance-3.004)<1e-12,
  'converted opening balances retain their existing sub-cent fractions');
 ok(Math.abs(fractional.wallets.reduce((n,w)=>n+w.balance,0)-3.009)<1e-12,
  'transfers do not change total money when old balances contain fractional cents');
 await denied(()=>call(11,12,1,req(13)),'a sub-cent remainder cannot be rounded up to fund another cent');
 console.log('Passed '+checks+' wallet transfer PostgreSQL checks.');
} finally {await db.close();}
