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

 await admin();await db.exec("update app_user set name=case id when 1 then 'Alex' when 2 then 'John' else 'Mei' end");
 await db.exec(expenseDb);await db.exec(expenseDb);
 await actor(1);ok(await rpc('person_debt_policy')==='personal_loans_bilateral_v1','the bilateral loan policy is installed');
 await denied(()=>rpc('person_debt_private_list',[2]),'private helper cannot expose another person journal');
 await actor(null);await denied(()=>rpc('person_debt_list'),'anonymous loan reads are denied');
 const d=document(100);d.receipt.total='19.00';d.receipt.subtotal='19.00';d.receipt.items[0].amount='19.00';
 let s=await publish(d);await rpc('split_invite_friend',[s.billId,2,'Loan test']);await actor(2);s=await rpc('split_session_join',[1,s.billId]);
 const q=async(who,session,person)=>{await actor(who);return rpc('person_debt_quote',[1,session.billId,'user:'+person]);};
 const lend=async(who,quote,given,request,wallet=who)=>{await actor(who);return rpc('person_debt_lend',
  [quote.ownerId,quote.billId,quote.person.id,wallet,given,quote.remainingBaseCents,quote.basis,request]);};
 const balance=async id=>{await admin();return value('select balance as value from wallet where id=$1',[id]);};
 const records=async()=>{await admin();return value('select count(*)::int as value from transaction_record');};
 await actor(3);await denied(()=>rpc('person_debt_quote',[1,s.billId,'user:2']),'an outsider cannot quote another bill');
 await actor(1);await denied(()=>rpc('person_debt_quote',[1,s.billId,'user:1']),'a person cannot lend to themselves');
 let quote=await q(1,s,2);
 ok(quote.shareReceiptCents===950&&quote.shareBaseCents===950,'the recipient share is quoted in receipt and base cents');
 await denied(()=>lend(1,quote,1000,bill(2001),2),'a lender cannot debit another account wallet','debt_wallet');
 const beforeRecords=await records();
 let result=await lend(1,quote,1000,bill(2002));
 ok(result.principalCents===950&&result.changeReceiptCents===50,'ten given for nine fifty lends nine fifty and returns fifty cents');
 ok(await balance(1)===90.5&&await balance(2)===109.5,'only the net principal moves between personal wallets');
 ok(await records()===beforeRecords,'loan funding creates neither income nor expense records');
 await actor(2);let loans=await rpc('person_debt_list');
 ok(loans.length===1&&loans[0].remainingCents===950&&loans[0].lender.name==='Alex','the borrower sees who they owe and the remaining principal');
 ok(!('sourceWalletId' in loans[0])&&!('sourceWalletName' in loans[0]),'borrowers cannot see the lender private wallet metadata');
 const snapshot=await rpc('person_debt_snapshot');
 ok(snapshot.loans.length===1&&snapshot.wallets.length===1&&snapshot.wallets[0].userId===2&&snapshot.wallets[0].balance===109.5,
  'one authenticated snapshot refreshes the incoming loan and only the borrower own wallets');
 await actor(1);ok((await rpc('person_debt_list'))[0].sourceWalletName==='Cash','the lender keeps their own source wallet in loan history');
 await actor(3);ok((await rpc('person_debt_list')).length===0,'outsiders see no private loan records');
 const originalResult=await lend(1,quote,1000,bill(2002));
 ok(originalResult.principalCents===950&&await balance(1)===90.5,'lost-reply retries do not lend twice');
 await denied(()=>lend(1,quote,999,bill(2002)),'a retry cannot change its amount','debt_request_changed');
 await denied(()=>lend(1,quote,1000,bill(2003)),'an old quote cannot fund the same share twice','debt_changed');
 quote=await q(1,s,2);ok(quote.remainingBaseCents===0,'fully funded shares have no additional borrowing capacity');
 await actor(1);await denied(()=>rpc('account_deletion_media'),'unsettled loans stop account media cleanup','debt_account_outstanding');
 try{await db.exec("update user_notification set \"financeDetail\"=jsonb_set(\"financeDetail\",'{remainingCents}','0') where type='DEBT_LOAN'");}catch{}
 ok((await rpc('person_debt_list'))[0].remainingCents===950,'clients cannot forge repayment by editing the journal');
 try{await db.exec("delete from user_notification where type='DEBT_LOAN'");}catch{}
 ok((await rpc('person_debt_list')).length===1,'deleting a notification cannot remove the loan journal');
 // Original receipt expenses still save normally, using the credited borrower wallet.
 s=await confirm(s,1,1);s=await confirm(s,2,2);await actor(1);s=await rpc('split_session_save',[s.billId,s.revision,1]);
 ok(s.status==='saved','the loan-funded receipt saves after the usual participant confirmations');
 ok(await balance(1)===81&&await balance(2)===100,'the receipt deducts each expense once after the separate loan transfer');
 await admin();ok(await value('select sum(amount) as value from transaction_record')===19,'spending contains only the receipt, not loan principal');
 const opposite=document(101);opposite.receipt.total='4.00';opposite.receipt.subtotal='4.00';opposite.receipt.items[0].amount='4.00';
 let reverse=await publish(opposite);await rpc('split_invite_friend',[reverse.billId,2,'Mutual loans']);await actor(2);reverse=await rpc('split_session_join',[1,reverse.billId]);
 const reverseQuote=await q(2,reverse,1);await lend(2,reverseQuote,200,bill(2004));
 await actor(1);loans=await rpc('person_debt_list');
 ok(loans.reduce((sum,l)=>sum+(l.lender.userId===1?l.remainingCents:-l.remainingCents),0)===750,
  'opposite debts of nine fifty and two simplify to seven fifty');
 ok(loans.every(l=>l.principalCents===l.remainingCents+l.offsetCents+l.repaidCents),'offsetting preserves every loan principal and history');
 const aBefore=await balance(1),bBefore=await balance(2);
 await actor(2);result=await rpc('person_debt_settle',['user:1',2,300,750,false,'REPAY',bill(2005)]);
 ok(await balance(1)===aBefore+3&&await balance(2)===bBefore-3,'partial in-app repayment moves both wallets atomically');
 await actor(1);loans=await rpc('person_debt_list');
 ok(loans.reduce((sum,l)=>sum+(l.lender.userId===1?l.remainingCents:-l.remainingCents),0)===450,'partial settlement leaves four fifty outstanding');
 await actor(2);await rpc('person_debt_settle',['user:1',2,300,750,false,'REPAY',bill(2005)]);
 ok(await balance(2)===bBefore-3,'partial repayment retry never deducts twice');
 await actor(2);await denied(()=>rpc('person_debt_settle',['user:1',2,100,750,false,'REPAY',bill(2006)]),'stale repayment totals are rejected','debt_changed');
 await denied(()=>rpc('person_debt_settle',['user:1',2,451,450,false,'REPAY',bill(2007)]),'repayment cannot exceed the remaining debt','debt_amount');
 const receiverBefore=await balance(1),senderBefore=await balance(2);
 await actor(1);await rpc('person_debt_settle',['user:2',1,100,450,false,'RECEIVE',bill(2008)]);
 ok(await balance(1)===receiverBefore+1&&await balance(2)===senderBefore,'cash received outside the app credits only the receiving wallet');
 await actor(2);await rpc('person_debt_settle',['user:1',2,350,350,true,'REPAY',bill(2009)]);
 await actor(1);loans=await rpc('person_debt_list');
 ok(loans.every(l=>l.remainingCents===0),'full settlement clears the remaining net debt');
 ok(await records()===2,'all loan and repayment operations leave income and expense counts unchanged');
 // An item cost may be smaller than the whole person's unfinanced share.
 const larger=document(102);larger.receipt.total='40.00';larger.receipt.subtotal='40.00';larger.receipt.items[0].amount='40.00';
 let more=await publish(larger);await rpc('split_invite_friend',[more.billId,2,'Specific item']);await actor(2);more=await rpc('split_session_join',[1,more.billId]);
 const itemQuote=await q(1,more,2);
 const lendCost=async(cost,id)=>{await actor(1);return rpc('person_debt_lend',
  [1,more.billId,'user:2',1,1000,itemQuote.remainingBaseCents,itemQuote.basis,id,cost]);};
 await denied(()=>lendCost(2001,bill(2010)),'a chosen item cost cannot exceed the remaining share','debt_amount');
 result=await lendCost(950,bill(2011));
 ok(result.principalCents===950&&result.changeReceiptCents===50,'ten given for one nine-fifty item within a larger share still returns fifty cents');
 await denied(()=>lendCost(900,bill(2011)),'a retry cannot substitute a different item cost','debt_request_changed');
 const retryBalance=await balance(1);
 await actor(1);try{await db.exec("delete from user_notification where type='DEBT_RECEIPT'");}catch{}
 await lendCost(950,bill(2011));
 ok(await balance(1)===retryBalance,'dismissing notifications cannot remove the duplicate-payment protection');
 await actor(3);await denied(()=>rpc('person_debt_settle',['user:1',1,950,950,true,'REPAY',bill(2012)]),
  'an unrelated account cannot settle another pair debt','debt_settled');
 await actor(1);await denied(()=>rpc('person_debt_settle',['user:2',1,950,950,true,'REPAY',bill(2013)]),
  'a creditor cannot use the debtor repayment action','debt_settled');
 await actor(2);await rpc('person_debt_settle',['user:1',2,950,950,true,'REPAY',bill(2014)]);
 // Full principal remains funded even after repayment; it is not new borrowing capacity.
 ok((await q(1,more,2)).remainingBaseCents===1050,'repayment does not reopen the already funded portion of a bill');

 // The lender can have zero own items on a Default receipt.
 const zero=document(103,'DEFAULT');zero.receipt.total='9.50';zero.receipt.subtotal='9.50';zero.receipt.items[0].amount='9.50';
 let zs=await publish(zero);await rpc('split_invite_friend',[zs.billId,2,'Zero lender share']);await actor(2);zs=await rpc('split_session_join',[1,zs.billId]);
 zs=await rpc('split_session_assign',[1,zs.billId,0,'user:2',false,bill(2015)]);
 await lend(1,await q(1,zs,2),1000,bill(2016));
 zs=await confirm(zs,1,1);zs=await confirm(zs,2,2);await actor(1);zs=await rpc('split_session_save',[zs.billId,zs.revision,1]);
 ok(zs.status==='saved','a lender with zero own Default items can save the loan-funded receipt');
 await admin();
 ok(await value('select sum(amount) as value from transaction_record where "splitBill"->>\'id\'=$1',[zs.billId])===9.5,
  'zero-share receipt anchors preserve the exact real expense total');
 await actor(1);await denied(()=>db.exec('insert into transaction_record("walletId","userId",amount,type,date) values(1,1,0,\'EXPENSE\',1)'),
  'ordinary zero expenses remain invalid','Invalid expense amount');
 await actor(2);await rpc('person_debt_settle',['user:1',2,950,950,true,'REPAY',bill(2017)]);

 // Guests use external cash; nobody else's personal wallet is touched.
 const gd=document(104);gd.people=[gd.people[0],{id:'guest:60000000-0000-4000-8000-000000002024',name:'Cat',animal:'🐱'}];
 const gs=await publish(gd);const gq=await rpc('person_debt_quote',[1,gs.billId,'guest:60000000-0000-4000-8000-000000002024']);
 const guestBefore=await balance(2),ownBefore=await balance(1);
 await lend(1,gq,500,bill(2018));
 ok(await balance(1)===ownBefore-5&&await balance(2)===guestBefore,'a guest loan deducts only the lender actual external cash');
 await actor(1);await rpc('person_debt_settle',['guest:60000000-0000-4000-8000-000000002024',1,500,500,true,'RECEIVE',bill(2019)]);
 ok(await balance(1)===ownBefore&&await balance(2)===guestBefore,'recording a guest cash repayment restores only the receiving wallet');

 // Foreign-currency installments conserve the final base-currency cent.
 const foreign=document(105);foreign.receipt.currency='USD';foreign.exchangeRate='3.333333333333';
 foreign.receipt.total='3.00';foreign.receipt.subtotal='3.00';foreign.receipt.items[0].amount='3.00';
 let fs=await publish(foreign);await rpc('split_invite_friend',[fs.billId,2,'Foreign cents']);await actor(2);fs=await rpc('split_session_join',[1,fs.billId]);
 const f1=await lend(1,await q(1,fs,2),100,bill(2020));
 const f2=await lend(1,await q(1,fs,2),100,bill(2021));
 ok(f1.principalCents+f2.principalCents===500&&f2.changeReceiptCents===50,'foreign partial funding conserves all five hundred base cents');
 await actor(2);await rpc('person_debt_settle',['user:1',2,500,500,true,'REPAY',bill(2022)]);

 // Available balance is checked by the server, not only by the form.
 await admin();const empty=await value('insert into wallet("userId",name,balance) values(1,\'Empty\',0) returning id as value');
 const left=await q(1,more,2);
 await denied(()=>lend(1,left,100,bill(2023),empty),'an insufficient source wallet never creates a loan','debt_insufficient');
 await admin();await db.query('update wallet set balance=0.01 where id=$1',[empty]);
 await actor(1);await denied(()=>db.query('delete from wallet where id=$1',[empty]),'a newly credited wallet cannot be deleted with money still inside','wallet_balance_nonzero');
 await admin();await db.query('update wallet set balance=0 where id=$1',[empty]);
 await actor(1);await db.query('delete from wallet where id=$1',[empty]);
 // Itemized funding is shared with joined bill participants, independent of owner role.
 await admin();await db.exec(expenseDb);await db.exec(expenseDb);
 await actor(1);ok(await rpc('split_debt_policy')==='itemized_guest_loans_v2','itemized guest lending policy is installed');
 const guest='guest:'+bill(3000);
 const detail=document(106,'DEFAULT');detail.people.push({id:guest,name:'Cat',animal:'🐱'});
 detail.receipt.items=[{name:'Lorem',quantity:'1',amount:'12.00'},{name:'Tea',quantity:'1',amount:'8.00'},{name:'Snack',quantity:'1',amount:'10.00'}];
 detail.receipt.total='31.80';detail.receipt.subtotal='30.00';detail.receipt.tax='1.80';
 let ds=await publish(detail);await rpc('split_invite_friend',[ds.billId,2,'Funding details']);await actor(2);ds=await rpc('split_session_join',[1,ds.billId]);
 ds=await rpc('split_session_assign',[1,ds.billId,1,'user:2',false,bill(3001)]);
 await actor(1);ds=await rpc('split_session_assign',[1,ds.billId,0,'user:1',false,bill(3002)]);
 ds=await rpc('split_session_assign',[1,ds.billId,2,guest,false,bill(3003)]);
 async function itemizedQuote(who,state,person,kind='LEND'){await actor(who);return rpc('split_debt_quote',[1,state.billId,person,kind]);}
 async function fund(who,q,kind,given,cost,items,request,wallet=who){
  await actor(who);return rpc('split_debt_fund',[1,q.billId,q.person.id,kind,wallet,given,cost,q.remainingBaseCents,q.basis,request,items]);
 }
 const ownerQuote=await itemizedQuote(2,ds,'user:1');
 ok(ownerQuote.items.length===1&&ownerQuote.items[0].name==='Lorem'&&ownerQuote.items[0].subtotalCents===1200&&ownerQuote.items[0].totalCents===1272,
  'member-to-owner quote names the owner own item and its exact seventy-two cents in fees');
 await denied(()=>fund(2,ownerQuote,'LEND',500,500,[1],bill(3004)),'a lender cannot label someone else item as the borrower item','debt_items');
 await denied(()=>fund(2,ownerQuote,'LEND',500,500,[0,0],bill(3005)),'duplicate item selections cannot enlarge funding capacity','debt_items');
 const ownerCash=await balance(1),memberCash=await balance(2);
 result=await fund(2,ownerQuote,'LEND',500,500,[0],bill(3006));
 ok(await balance(1)===ownerCash+5&&await balance(2)===memberCash-5,'a group member may lend to the owner using their own wallet');
 await actor(2);let row=(await rpc('person_debt_list')).find(l=>l.id===bill(3006));
 ok(row.lender.userId===2&&row.borrower.userId===1&&row.items[0].name==='Lorem'&&row.items[0].receiptCents===500,
  'the journal records who funded the owner and how much of the named item was covered');
 const guestQuote=await itemizedQuote(1,ds,guest,'GUEST_BORROW');
 ok(guestQuote.remainingReceiptCents===772&&guestQuote.items[0].remainingCents===772,'guest funding can cover only the owner remaining item cost');
 await denied(()=>fund(1,guestQuote,'GUEST_BORROW',1000,772,[0],bill(3007),2),'guest cash cannot be credited into someone else wallet','debt_wallet');
 await actor(1);await denied(()=>rpc('split_debt_quote',[1,ds.billId,'user:2','GUEST_BORROW']),
  'a recipient cannot invent incoming guest cash using another App account identity','debt_access');
 const guestCashBefore=await balance(1),otherCashBefore=await balance(2);
 result=await fund(1,guestQuote,'GUEST_BORROW',1000,772,[0],bill(3008));
 ok(result.principalCents===772&&result.changeReceiptCents===228&&await balance(1)===guestCashBefore+7.72&&await balance(2)===otherCashBefore,
  'guest lending credits only the owner actual seven seventy-two and returns two twenty-eight to the guest');
 const credited=await balance(1);await fund(1,guestQuote,'GUEST_BORROW',1000,772,[0],bill(3008));
 ok(await balance(1)===credited,'retrying guest cash cannot credit the wallet twice');
 await denied(()=>fund(1,guestQuote,'GUEST_BORROW',1000,771,[0],bill(3008)),'a guest-cash retry cannot change its cost','debt_request_changed');
 const memberGuest=await itemizedQuote(2,ds,guest,'GUEST_BORROW');
 ok(memberGuest.items.length===1&&memberGuest.items[0].name==='Tea'&&memberGuest.items[0].totalCents===848,
  'a member borrowing from a guest sees their own tea and allocated fees');
 await fund(2,memberGuest,'GUEST_BORROW',1000,848,[1],bill(3009));
 await actor(1);const shared=await rpc('split_debt_summary',[1,ds.billId]);
 ok(shared.length===3&&shared.some(l=>l.lender.id===guest&&l.borrower.userId===2&&l.items[0].receiptCents===848),
  'the owner shared summary includes guest-to-member loans as well as their own loans');
 ok(shared.every(l=>!('sourceWalletId' in l)&&!('sourceWalletName' in l)&&!('itemBasis' in l)&&!('events' in l)),
  'shared summaries disclose loan parties and item amounts without private wallet or retry metadata');
 await actor(2);ok((await rpc('split_debt_summary',[1,ds.billId])).length===3,'joined members see the same complete itemized funding summary');
 await actor(3);await denied(()=>rpc('split_debt_summary',[1,ds.billId]),'outsiders cannot read shared bill loan details','debt_access');
 await actor(null);await denied(()=>rpc('split_debt_summary',[1,ds.billId]),'anonymous callers cannot read bill borrowing details');
 await actor(1);await denied(()=>rpc('split_debt_items',[ds.document,'user:2']),'clients cannot call the private item allocator');
 ok((await rpc('split_session_read',[1,ds.billId])).document.paidPeople.length===0,'recording item funding does not confirm another participant payment');
 await rpc('person_debt_settle',['user:2',1,500,500,true,'REPAY',bill(3010)]);
 const beforeGuestRepay=await balance(1),beforeOther=await balance(2);
 await actor(1);await rpc('person_debt_settle',[guest,1,772,772,true,'REPAY',bill(3011)]);
 ok(await balance(1)===beforeGuestRepay-7.72&&await balance(2)===beforeOther,'repaying a guest deducts only the borrower external cash');
 await actor(2);await rpc('person_debt_settle',[guest,2,848,848,true,'REPAY',bill(3012)]);
 // The balanced automatic-mode item matrix matches the exact person totals.
 for(const [n,mode] of [[107,'EQUAL'],[108,'PERCENTAGE']]){
  const tiny=document(n,mode,mode==='PERCENTAGE'?{'user:1':5000,'user:2':5000}:{});
  tiny.receipt.items=[{name:'First cent',quantity:'1',amount:'0.01'},{name:'Second cent',quantity:'1',amount:'0.01'}];
  tiny.receipt.total='0.03';tiny.receipt.subtotal='0.02';tiny.receipt.tax='0.01';
  let ts=await publish(tiny);await rpc('split_invite_friend',[ts.billId,2,'Item cents']);await actor(2);ts=await rpc('split_session_join',[1,ts.billId]);
  if(mode==='PERCENTAGE'){
   await actor(1);ts=await rpc('split_session_set_percentage',[1,ts.billId,'user:1',5000,bill(5010+n)]);
   await actor(2);ts=await rpc('split_session_set_percentage',[1,ts.billId,'user:2',5000,bill(6010+n)]);
  }
  const tq=await itemizedQuote(1,ts,'user:2');
  ok(tq.items.reduce((sum,i)=>sum+i.totalCents,0)===tq.shareReceiptCents&&tq.items[1].subtotalCents===1&&tq.items[0].subtotalCents===0,
   mode+' item allocation conserves receipt cents and does not repeatedly allocate remainders to the first person');
  await fund(1,tq,'LEND',1,1,[1],bill(3013+n));
  await actor(2);await rpc('person_debt_settle',['user:1',2,1,1,true,'REPAY',bill(4013+n)]);
 }
 const lendingGroup=await group(1,'Member lending to owner',[2]);
 let gsplit=await publish(document(109,'EQUAL',{},lendingGroup));
 await rpc('split_remind_person',[gsplit.billId,2,'Member lending',lendingGroup]);
 await actor(2);gsplit=await rpc('split_session_join',[1,gsplit.billId]);
 const groupOwnerQuote=await itemizedQuote(2,gsplit,'user:1');
 await fund(2,groupOwnerQuote,'LEND',500,500,[0],bill(3200));
 await actor(1);const groupLoans=await rpc('split_debt_summary',[1,gsplit.billId]);
 ok(groupLoans.length===1&&groupLoans[0].lender.userId===2&&groupLoans[0].borrower.userId===1,
  'an actual group member can fund the owner and the group summary shows the correct creditor');
 await rpc('person_debt_settle',['user:2',1,500,500,true,'REPAY',bill(3201)]);
 await rpc('split_session_close',[gsplit.billId]);
 const idle=document(110,'DEFAULT');idle.people=[idle.people[0],{id:guest,name:'Cat',animal:'🐱'}];
 let idleState=await publish(idle);idleState=await rpc('split_session_assign',[1,idleState.billId,0,'user:1',false,bill(3202)]);
 const idleQuote=await itemizedQuote(1,idleState,guest);
 ok(idleQuote.shareReceiptCents===0&&idleQuote.items.length===0,'a guest with no own items can still open the lend or borrow choices');
 const cashQuote=await itemizedQuote(1,idleState,guest,'GUEST_BORROW');
 await fund(1,cashQuote,'GUEST_BORROW',1000,1000,[0],bill(3203));
 await actor(1);await rpc('person_debt_settle',[guest,1,1000,1000,true,'REPAY',bill(3204)]);
 ok((await rpc('person_debt_list')).find(l=>l.id===bill(3203)).lender.id===guest,
  'a guest without purchases can lend money for the owner items');
 await admin();await db.exec(expenseDb);

 // Bill-scoped settlement does not consume debts from another receipt.
 await admin();await db.exec(expenseDb);await db.exec(expenseDb);
 await actor(1);ok(await rpc('split_debt_settlement_policy')==='bill_scoped_settlement_v1','bill-scoped settlement policy is installed');
 async function joinedBill(number,third=false){
  const doc=document(number);
  if(third)doc.people.push({id:'user:3',userId:3,name:'Mei'});
  let state=await publish(doc);
  await rpc('split_invite_friend',[state.billId,2,'Settlement']);
  if(third)await rpc('split_invite_friend',[state.billId,3,'Settlement']);
  await actor(2);state=await rpc('split_session_join',[1,state.billId]);
  if(third){await actor(3);state=await rpc('split_session_join',[1,state.billId]);}
  return state;
 }
 let one=await joinedBill(111),two=await joinedBill(112);
 await fund(1,await itemizedQuote(1,one,'user:2'),'LEND',500,500,[0],bill(7001));
 await fund(1,await itemizedQuote(1,two,'user:2'),'LEND',500,500,[0],bill(7002));
 one=await confirm(one,1,1);one=await confirm(one,2,2);await actor(1);one=await rpc('split_session_save',[one.billId,one.revision,1]);
 ok(one.status==='saved','a split saves normally while its loan is still unsettled');
 const status=async(who,states)=>{await actor(who);return rpc('split_debt_status',[states.map(s=>({ownerId:1,billId:s.billId}))]);};
 let statuses=await status(1,[one,two]);
 ok(statuses.every(s=>s.hasLoans&&s.outstandingCents===500),'saved and open bills both retain their unsettled amounts');
 const beforeScopedA=await balance(1),beforeScopedB=await balance(2);
 await actor(2);await rpc('split_debt_settle',[1,one.billId,'user:1',2,500,500,true,'REPAY',bill(7003)]);
 await actor(2);loans=await rpc('person_debt_list');
 ok(loans.find(l=>l.id===bill(7001)).remainingCents===0&&loans.find(l=>l.id===bill(7002)).remainingCents===500,
  'Settle clears only the selected bill and keeps another bill to the same creditor outstanding');
 ok(await balance(1)===beforeScopedA+5&&await balance(2)===beforeScopedB-5,'scoped App repayment moves exactly the selected bill amount');
 await actor(2);await rpc('split_debt_settle',[1,one.billId,'user:1',2,500,500,true,'REPAY',bill(7003)]);
 ok(await balance(2)===beforeScopedB-5,'a bill settlement retry never debits twice');
 await actor(2);await denied(()=>rpc('split_debt_settle',[1,two.billId,'user:1',2,500,500,true,'REPAY',bill(7003)]),
  'a settlement retry cannot switch bills','debt_request_changed');
 statuses=await status(1,[one,two]);
 ok(statuses[0].outstandingCents===0&&statuses[1].outstandingCents===500,'only the fully settled bill loses its pending marker');
 await actor(3);await denied(()=>rpc('split_debt_status',[[{ownerId:1,billId:one.billId}]]),'outsiders cannot inspect settlement status','debt_access');
 await denied(()=>rpc('split_debt_settle',[1,two.billId,'user:1',2,500,500,true,'REPAY',bill(7004)]),'unrelated members cannot settle someone else debt');
 const cashReceiver=await balance(1),cashOther=await balance(2);
 await actor(1);await rpc('split_debt_settle',[1,two.billId,'user:2',1,500,500,true,'RECEIVE',bill(7005)]);
 ok(await balance(1)===cashReceiver+5&&await balance(2)===cashOther,'creditor cash settlement credits only their receiving wallet');

 // A bill with two debtors stays highlighted until both are settled.
 await admin();await db.exec('insert into user_friend("userId","friendId") values(1,3),(3,1)');
 const thirdWallet=await value('insert into wallet("userId",name,balance,"isDefault") values(3,\'Mei cash\',100,true) returning id as value');
 let three=await joinedBill(113,true);
 await fund(1,await itemizedQuote(1,three,'user:2'),'LEND',333,333,[0],bill(7010));
 await fund(1,await itemizedQuote(1,three,'user:3'),'LEND',333,333,[0],bill(7011));
 three=await confirm(three,1,1);three=await confirm(three,2,2);three=await confirm(three,3,thirdWallet);
 await actor(1);three=await rpc('split_session_save',[three.billId,three.revision,1]);
 ok(three.status==='saved'&&(await status(1,[three]))[0].outstandingCents===666,'a multi-party bill saves with all loans still pending');
 await actor(2);await rpc('split_debt_settle',[1,three.billId,'user:1',2,333,333,true,'REPAY',bill(7012)]);
 ok((await status(1,[three]))[0].outstandingCents===333,'settling one debtor leaves the bill highlighted for the other debtor');
 await actor(3);await rpc('split_debt_settle',[1,three.billId,'user:1',thirdWallet,333,333,true,'REPAY',bill(7013)]);
 statuses=await status(1,[three]);
 ok(statuses[0].hasLoans&&statuses[0].outstandingCents===0,'the marker clears only after every debtor in that bill is settled');
 await actor(null);await denied(()=>rpc('split_debt_status',[[{ownerId:1,billId:one.billId}]]),'anonymous callers cannot inspect settlement status');
 await admin();await db.exec(expenseDb);

 await actor(1);
 const manual=await joinedBill(114,true);
 const addLoan=(peer,borrow,cents,id)=>rpc('split_debt_record',[1,manual.billId,peer,borrow,cents,bill(id)]);
 const walletBefore=await Promise.all([1,2,thirdWallet].map(balance));
 const txBefore=await records();
 await actor(2);
 const recorded=await addLoan('user:3',false,2700,7100);
 const entry=recorded.loans.find(row=>row.id===bill(7100));
 ok(entry.recordOnly&&entry.borrower.userId===3&&entry.lender.userId===2&&entry.principalCents===2700&&
  !entry.items&&!entry.sourceWalletId,'loan records the selected direction and full entered amount independently of receipt items');
 await addLoan('user:3',false,2700,7100);
 await denied(()=>addLoan('user:3',false,3000,7100),'a retry cannot change the original loan amount','debt_request_changed');
 await actor(1);
 let visible=await rpc('split_debt_summary',[1,manual.billId]);
 ok(visible.length===1&&visible[0].remainingCents===2700,'another participant sees the debt between the other two people');
 await denied(()=>rpc('split_debt_settle',[1,manual.billId,'user:2',null,2700,2700,true,'REPAY',bill(7101)]),
  'a participant cannot settle someone else debt');
 await actor(3);
 await denied(()=>rpc('split_debt_remove',[bill(7100)]),'the borrower cannot delete a loan recorded by the lender','debt_access');
 await denied(()=>rpc('split_debt_settle',[1,manual.billId,'user:2',thirdWallet,2700,2700,true,'REPAY',bill(7102)]),
  'wallet settlement cannot move cash for a recorded loan');
 await rpc('split_debt_settle',[1,manual.billId,'user:2',null,2700,2700,true,'REPAY',bill(7103)]);
 await rpc('split_debt_settle',[1,manual.billId,'user:2',null,2700,2700,true,'REPAY',bill(7103)]);
 await actor(2);
 await addLoan('user:3',true,475,7104);
 visible=await rpc('split_debt_summary',[1,manual.billId]);
 ok(visible.find(row=>row.id===bill(7104)).lender.userId===3&&visible.find(row=>row.id===bill(7104)).borrower.userId===2,
  'recording money borrowed reverses the direction for the selected pair');
 await rpc('split_debt_remove',[bill(7104)]);await rpc('split_debt_remove',[bill(7104)]);
 ok((await status(2,[manual]))[0].outstandingCents===0,'creator can remove an untouched recorded loan and retry safely');
 const walletAfter=await Promise.all([1,2,thirdWallet].map(balance));
 ok(walletBefore.every((amount,i)=>amount===walletAfter[i])&&txBefore===await records(),
  'recording, settling and deleting loans does not write wallet balances or expenses');
 await actor(1);
 const covered=await joinedBill(115);
 const cover=async(who,state,person)=>{
  const reviewed=await basis(state.document);
  await actor(who);
  return rpc('split_session_cover_share',[state.ownerId,state.billId,person,reviewed]);
 };
 const walletOneBefore=await balance(1),walletTwoBefore=await balance(2);
 let funded=await cover(1,covered,'user:2');
 ok(funded.document.coveredBy['user:2']==='user:1'&&funded.document.paidPeople.length===0,
  'a payer covers the selected participant without implying either has confirmed');
 const retry=await cover(1,covered,'user:2');
 ok(retry.revision===funded.revision,'retrying a coverage request does not add a second payment or revision');
 funded=await confirm(funded,2,null);
 ok(funded.ownPayment?.baseCents===0&&funded.ownPayment.walletId==null,
  'the covered participant confirms their own share without a wallet');
 funded=await confirm(funded,1,1);
 ok(funded.ownPayment?.baseCents===1000,'payer confirms their own share and the entire covered share together');
 const savedCoverage=await rpc('split_session_save',[funded.billId,funded.revision,1]);
 await actor(1);await rpc('split_session_save',[funded.billId,funded.revision,1]);
 ok(savedCoverage.status==='saved'&&await balance(1)===walletOneBefore-10&&await balance(2)===walletTwoBefore,
  'save and retry charge the payer once and do not charge the borrower');
 await actor(2);
 let coverageLoans=await rpc('split_debt_summary',[1,funded.billId]);
 ok(coverageLoans.length===1&&coverageLoans[0].paidWithSplit&&coverageLoans[0].remainingCents===500&&
  coverageLoans[0].items[0].name==='Lunch'&&coverageLoans[0].items[0].receiptCents===500,
  'the debt records the original covered item and cents on the saved receipt');
 await rpc('split_debt_settle',[1,funded.billId,'user:1',null,500,500,true,'REPAY',bill(7200)]);

 let mutual=await publish(document(116,'PERCENTAGE',{'user:1':4000,'user:2':6000}));
 await rpc('split_invite_friend',[mutual.billId,2,'Cover each other']);
 await actor(2);mutual=await rpc('split_session_join',[1,mutual.billId]);
 mutual=await rpc('split_session_set_percentage',[1,mutual.billId,'user:2',6000,bill(7210)]);
 await actor(1);mutual=await rpc('split_session_set_percentage',[1,mutual.billId,'user:1',4000,bill(7211)]);
 mutual=await cover(1,mutual,'user:2');
 mutual=await cover(2,mutual,'user:1');
 const mutualBefore1=await balance(1),mutualBefore2=await balance(2);
 mutual=await confirm(mutual,1,1);
 ok(mutual.ownPayment.baseCents===600,'mutual coverage assigns the original second share directly to the first payer');
 mutual=await confirm(mutual,2,2);
 ok(mutual.ownPayment.baseCents===400,'mutual coverage assigns the original first share directly to the second payer');
 await actor(1);await rpc('split_session_save',[mutual.billId,mutual.revision,1]);
 ok(await balance(1)===mutualBefore1-6&&await balance(2)===mutualBefore2-4,
  'both wallets pay the exact shares they covered while the receipt total is conserved');
 await actor(1);coverageLoans=await rpc('split_debt_summary',[1,mutual.billId]);
 ok(coverageLoans.length===2&&coverageLoans.find(l=>l.lender.userId===1).remainingCents===200&&
  coverageLoans.find(l=>l.lender.userId===2).remainingCents===0,'mutual covered purchases retain both item records with a single net debt');
 await actor(2);await rpc('split_debt_settle',[1,mutual.billId,'user:1',null,200,200,true,'REPAY',bill(7201)]);

 const coverGroup=await group(1,'Group coverage',[2]);
 await actor(2);await rpc('group_cards_save',[coverGroup,'Member payer','#68778D',10000,0,bill(7202)]);
 let coveredHost=await publish(document(117,'EQUAL',{},coverGroup));
 await rpc('split_remind_person',[coveredHost.billId,2,'Group coverage',coverGroup]);
 await actor(2);coveredHost=await rpc('split_session_join',[1,coveredHost.billId]);
 coveredHost=await cover(2,coveredHost,'user:1');
 coveredHost=await confirm(coveredHost,2,null);
 coveredHost=await confirm(coveredHost,1,null);
 ok(coveredHost.ownPayment.baseCents===0,'a covered group host can confirm without configuring a group card');
 const groupSaved=await rpc('split_session_save',[coveredHost.billId,coveredHost.revision,null]);
 const groupMoney=await rpc('group_cards_get',[coverGroup]);
 ok(groupSaved.status==='saved'&&groupMoney.expenseCents['1']===0&&groupMoney.expenseCents['2']===1000,
  'group budgets attribute full covered costs only to the payer');
 await rpc('split_debt_settle',[1,coveredHost.billId,'user:2',null,500,500,true,'REPAY',bill(7203)]);

 await actor(1);
 ok((await rpc('person_debt_list')).every(l=>l.remainingCents===0),'all full repayments retain settled history without leftover debt');
 await actor(2);const retainedCount=(await rpc('person_debt_list')).length;
 await admin();await db.exec(expenseDb);await db.exec(expenseDb);
 ok(Number(await value("select count(*) as value from information_schema.tables where table_schema='public' and table_type='BASE TABLE'"))===14,
  'repeat installation retains the original fourteen application tables');
 // Deleting a settled account retains the counterparty financial history.
 await db.exec("delete from storage.objects where name like 'receipt/1/%'");
 await actor(1);ok(await rpc('account_delete_own',[true,'1@test.invalid'])===true,'a settled account may be deleted');
 await actor(2);loans=await rpc('person_debt_list');
 ok(loans.length===retainedCount&&loans.every(l=>l.remainingCents===0),'the other party keeps settled loan history');
 ok(loans.filter(l=>l.lender.id==='deleted:1').every(l=>!('sourceWalletId' in l)&&!('sourceWalletName' in l)),
  'archived history never leaks the deleted lender private wallet');
 ok(loans.some(l=>l.lender.id==='deleted:1'&&l.lender.userId===null),'deleted identities are removed from retained loan history');
 console.log(checks+' personal debt checks passed');
}catch(error){console.error(error.message,error.where??'');process.exitCode=1;}finally{await db.close();}
