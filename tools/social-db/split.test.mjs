import assert from 'node:assert/strict';
import {expenseDb,installTestDatabase,seedUsers} from './expense-db.mjs';
import { PGlite } from '@electric-sql/pglite';
const db = new PGlite();
let checks = 0;
const ok = (value, name) => { assert.ok(value, name); checks++; console.log('PASS ' + name); };
const uid = id => '00000000-0000-0000-0000-' + String(id).padStart(12, '0');
const docId = n => '10000000-0000-4000-8000-' + String(n).padStart(12, '0');
async function actor(id, work) {
  await db.exec('reset role');
  await db.query("select set_config('request.jwt.claim.sub',$1,false)", [id ? uid(id) : '']);
  await db.exec(id ? 'set role authenticated' : 'set role anon');
  return work();
}
async function admin(work) { await db.exec('reset role'); return work(); }
const value = async (sql, params = []) => (await db.query(sql, params)).rows[0]?.value;
const rpc = (name, args) => value('select public.' + name + '(' + args.map((_,i)=>'$'+(i+1)).join(',') + ') as value', args);
async function denied(work, name) { let rejected = false; try { await work(); } catch { rejected = true; } ok(rejected, name); }
const clone = value => structuredClone(value);
function document(n, groupId = null) {
  const id = docId(n);
  return {
    id, groupId, exchangeRate:'1', paidPeople:[],
    receipt:{ id,userId:1,merchant:'Demo cafe',purchaseDate:1795248000000,timeKnown:true,dateKnown:true,savedAt:1795248000000,
      total:'16.20',currency:'MYR',tax:'1.20',category:null,wallet:'Cash',walletId:1,codes:[],subtotal:'15.00',
      items:[{name:'Bread',quantity:'2',amount:'10.00'},{name:'Milk',quantity:'1',amount:'5.00'}],
      pages:['receipt/1/'+id+'-page-1-test.jpg'],originalPages:[],reviewed:true },
    people:[{id:'user:1',name:'Alice',userId:1},{id:'user:2',name:'Bob',userId:2}],
    portions:[{id:docId(100),itemIndex:0,quantity:'1',people:['user:1']},
      {id:docId(101),itemIndex:0,quantity:'1',people:['user:2']},
      {id:docId(102),itemIndex:1,quantity:'1',people:['user:1','user:2']}]
  };
}
try {
  await installTestDatabase(db);
  await seedUsers(db, ['Alice','Bob','Carol']);
  await db.exec(`insert into wallet(id,"userId",name,balance,"isDefault") overriding system value
    values(1,1,'Cash',1000,true),(2,2,'Cash',1000,true),(22,2,'Selected',1000,false),(3,3,'Cash',1000,true);
    insert into user_friend("userId","friendId") values(1,2),(2,1);
    insert into group_table(id,name,"createdBy") overriding system value values(10,'Trip',1);
    insert into group_member("groupId","userId") values(10,1),(10,2),(10,3);`);
  const cardRequest=n=>'50000000-0000-4000-8000-'+String(n).padStart(12,'0');
  for (const id of [1,2]) await actor(id,()=>rpc('group_cards_save',[10,'Card '+id,'#7968F2',10000,0,cardRequest(id)]));
  const walletSnapshot=()=>admin(()=>value('select jsonb_agg(to_jsonb(w) order by id) as value from wallet w'));
  const recent=id=>actor(id,async()=> (await db.query('select * from split_session_list()')).rows);
  const basis=d=>({id:d.id,groupId:d.groupId??null,exchangeRate:d.exchangeRate,
    receipt:{merchant:d.receipt.merchant,currency:d.receipt.currency,total:d.receipt.total,pages:d.receipt.pages??[],
      sourceUrl:d.receipt.sourceUrl??null,items:d.receipt.items.map(({name,quantity,amount})=>({name,quantity,amount}))},
    people:d.people.map(p=>p.id),portions:d.portions.map(({itemIndex,quantity,people})=>({itemIndex,quantity,people}))});
  async function payable(n,groupId=null) {
    const d=document(n,groupId);d.portions=[];
    let s=await actor(1,()=>rpc('split_session_publish',[d,null]));
    if(!groupId)await actor(1,()=>rpc('split_invite_friend',[d.id,2,'Card test']));
    else await actor(1,()=>rpc('split_remind_person',[d.id,2,'Card test',groupId]));
    await actor(2,()=>rpc('split_session_join',[1,d.id]));
    for(const [item,person] of [[0,1],[0,2],[1,2]])
      s=await actor(person,()=>rpc('split_session_assign',[1,d.id,item,'user:'+person,false,docId(n*10+item+person)]));
    return s;
  }
  const balance=id=>admin(()=>value('select balance as value from wallet where id=$1',[id]));
  const records=id=>admin(()=>value('select count(*) as value from transaction_record where "splitBill"->>\'id\'=$1',[id]));
  const clientA=cardRequest(100),clientB=cardRequest(101);
  let attended=await payable(920,10);
  const attendedId=attended.billId;
  let current=await actor(1,()=>rpc('split_session_read',[1,attendedId]));
  ok(current.activePeople.includes(2),'successful Join immediately marks the participant inside');
  ok(!current.callWindows['2'] && (await actor(2,()=>rpc('split_session_read',[1,attendedId]))).rejoinUntil===null,'joining consumes the countdown in both host and member views');
  ok((await recent(2)).find(x=>x.billId===attendedId).inside && !(await recent(2)).find(x=>x.billId===attendedId).canJoin,'an inside participant has no second Recent Join/Rejoin action');
  ok(!(await recent(2)).find(x=>x.billId===attendedId).unread,'entry marks that split invitation and Call as read');
  await denied(()=>actor(1,()=>rpc('split_remind_person',[attendedId,2,'Already here',10])),'server blocks another Call while the participant is inside');
  const presenceRevision=current.revision;
  await actor(2,()=>rpc('split_session_presence',[1,attendedId,clientA,true]));
  await actor(2,()=>rpc('split_session_presence',[1,attendedId,clientB,true]));
  current=await actor(1,()=>rpc('split_session_read',[1,attendedId]));
  ok(current.revision===presenceRevision,'heartbeats do not invalidate the host reviewed document revision');
  await actor(1,()=>rpc('split_session_presence',[1,attendedId,clientA,false]));
  ok((await actor(1,()=>rpc('split_session_read',[1,attendedId]))).activePeople.includes(2),'one account cannot clear another participant attendance');
  await actor(2,()=>rpc('split_session_presence',[1,attendedId,clientA,false]));
  await actor(2,()=>rpc('split_session_leave',[1,attendedId]));
  ok((await actor(1,()=>rpc('split_session_read',[1,attendedId]))).activePeople.includes(2),'leaving one device preserves another active device in the split');
  await denied(()=>actor(1,()=>rpc('split_remind_person',[attendedId,2,'Other device inside',10])),'another active device still blocks repeated Calls');
  await actor(2,()=>rpc('split_session_presence',[1,attendedId,clientB,false]));
  await actor(2,()=>rpc('split_session_leave',[1,attendedId]));
  ok(!(await actor(1,()=>rpc('split_session_read',[1,attendedId]))).activePeople.includes(2),'leaving the final device releases attendance');
  await actor(1,()=>rpc('split_remind_person',[attendedId,2,'Come back',10]));
  let outside=(await recent(2)).find(x=>x.billId===attendedId);
  ok(outside.canJoin && outside.unread && outside.rejoinUntil>outside.serverNow,'a new Call outside opens a new visible countdown and red-dot activity');
  await actor(2,()=>rpc('split_session_join',[1,attendedId]));
  await actor(2,()=>rpc('split_session_presence',[1,attendedId,clientA,true]));
  await admin(()=>db.query('update user_notification set "splitSession"=jsonb_set("splitSession",array[\'activeClients\',\'2\',$2],to_jsonb($3::bigint)) where type=\'bill_session\' and "actorId"=1 and "billId"=$1',
      [attendedId,clientA,Date.now()-21000]));
  ok(!(await actor(1,()=>rpc('split_session_read',[1,attendedId]))).activePeople.includes(2),'a lost connection expires its page attendance without permanent blocking');
  await actor(1,()=>rpc('split_remind_person',[attendedId,2,'After disconnect',10]));
  await actor(2,()=>rpc('split_session_join',[1,attendedId]));
  ok(!(await actor(1,()=>rpc('split_session_read',[1,attendedId]))).callWindows['2'],'re-entering clears the fresh host countdown again');
  await denied(()=>actor(3,()=>rpc('split_session_presence',[1,attendedId,clientA,true])),'an account that has not joined cannot forge attendance');
  await denied(()=>actor(null,()=>rpc('split_session_presence',[1,attendedId,clientA,true])),'anonymous attendance is rejected');

  async function pendingNamed(work,names,label) {
    let message='';try {await work();}catch(error){message=error.message;}
    ok(message.includes('Waiting for payment confirmation:') && names.every(name=>message.includes(name)),label);
  }
  const allWalletsBefore=await walletSnapshot(),expenseBeforePending=await admin(()=>value('select count(*) as value from group_expense'));
  current=await actor(1,()=>rpc('split_session_read',[1,attendedId]));
  await pendingNamed(()=>actor(1,()=>rpc('split_session_save',[attendedId,current.revision,null])),['Alice','Bob'],'save lists every participant who has not confirmed payment');
  ok(await admin(()=>value('select count(*) as value from group_expense'))===expenseBeforePending,'pending payments create no partial group expense');
  assert.deepEqual(await walletSnapshot(),allWalletsBefore);ok(true,'pending-save rejection changes no wallet balances');
  const forged=clone(current.document);forged.paidPeople=forged.people.map(p=>p.id);
  await pendingNamed(()=>actor(1,()=>rpc('save_receipt_split',[forged,null])),['Alice','Bob'],'legacy direct save cannot forge shared participant confirmations');
  current=await actor(1,()=>rpc('split_session_confirm_card',[1,attendedId,null,true,basis(current.document)]));
  await pendingNamed(()=>actor(1,()=>rpc('split_session_save',[attendedId,current.revision,null])),['Bob'],'confirming the host alone still names the unpaid participant');
  current=await actor(2,()=>rpc('split_session_confirm_card',[1,attendedId,null,true,basis(current.document)]));
  await pendingNamed(()=>actor(1,()=>rpc('save_receipt_split',[current.document,null])),['Carol'],'every listed group member must confirm, including a zero-amount member');
  await actor(3,()=>rpc('group_cards_save',[10,'Carol group card','#7968F2',0,0,cardRequest(102)]));
  await actor(1,()=>rpc('split_remind_person',[attendedId,3,'Confirm your share',10]));
  await actor(3,()=>rpc('split_session_join',[1,attendedId]));
  current=await actor(3,()=>rpc('split_session_confirm_card',[1,attendedId,null,true,basis(current.document)]));
  const allGroup=await actor(1,()=>rpc('save_receipt_split',[current.document,null]));
  ok(allGroup.groupExpenseId>0 && allGroup.transactionId===null,'all-confirmed group saves through the guarded public entry point');
  assert.deepEqual(await walletSnapshot(),allWalletsBefore);ok(true,'all-confirmed group records continue to leave private wallets unchanged');
  const allGroupRetry=await actor(1,()=>rpc('save_receipt_split',[current.document,null]));
  ok(allGroupRetry.groupExpenseId===allGroup.groupExpenseId,'all-confirmed public save retries return the same group bill');
  await denied(()=>actor(1,()=>rpc('split_save_receipt_confirmed_core',[current.document,null])),'the internal recording helper cannot bypass payment checks from a client');

  let allCustom=await payable(921);
  const customAllBefore=await balance(22);
  await pendingNamed(()=>actor(1,()=>rpc('split_session_save',[allCustom.billId,allCustom.revision,1])),['Alice','Bob'],'Custom sessions require all account confirmations too');
  allCustom=await actor(1,()=>rpc('split_session_confirm_card',[1,allCustom.billId,1,true,basis(allCustom.document)]));
  await pendingNamed(()=>actor(1,()=>rpc('split_session_save',[allCustom.billId,allCustom.revision,1])),['Bob'],'Custom host cannot save before its invited App participant confirms');
  allCustom=await actor(2,()=>rpc('split_session_confirm_card',[1,allCustom.billId,22,true,basis(allCustom.document)]));
  allCustom=await actor(1,()=>rpc('split_session_save',[allCustom.billId,allCustom.revision,1]));
  ok(allCustom.status==='saved' && Math.round((customAllBefore-await balance(22))*100)===1080,'all-confirmed Custom keeps the selected private-card recording behavior');
  const localGuest=document(922),localGuestId='guest:'+docId(9220);
  localGuest.people[1]={id:localGuestId,name:'Cat',animal:'🐱'};
  localGuest.portions=localGuest.portions.map(p=>({...p,people:p.people.map(id=>id==='user:2'?localGuestId:id)}));
  localGuest.paidPeople=['user:1'];
  await pendingNamed(()=>actor(1,()=>rpc('save_receipt_split',[localGuest,1])),['Cat'],'a Custom Guest must also be marked paid before Save split');
  localGuest.paidPeople.push(localGuestId);
  ok((await actor(1,()=>rpc('save_receipt_split',[localGuest,1]))).transactionId>0,'local Custom saves when the host and Guest confirmations are complete');
  ok(Number(await admin(()=>value("select count(*) as value from information_schema.tables where table_schema='public' and table_type='BASE TABLE'")))===14,'presence, red-dot metadata and complete-payment rules retain fourteen tables');

  const strictUpgrade=expenseDb;
  const ledgerSnapshot=()=>admin(()=>value(`select jsonb_build_object(
    'wallets',(select jsonb_agg(to_jsonb(w) order by id) from wallet w),
    'transactions',(select jsonb_agg(to_jsonb(t) order by id) from transaction_record t),
    'expenses',(select jsonb_agg(to_jsonb(e) order by id) from group_expense e),
    'shares',(select jsonb_agg(to_jsonb(s) order by "groupExpenseId","userId") from expense_share s)) as value`));
  const beforeStrict=await ledgerSnapshot();
  await admin(()=>db.exec(strictUpgrade));await admin(()=>db.exec(strictUpgrade));
  ok(await actor(1,()=>rpc('receipt_amount_policy',[]))==='strict_cent_match','receipt matching policy can be checked without changing a bill');
  assert.deepEqual(await ledgerSnapshot(),beforeStrict);checks++;console.log('PASS repeatable receipt upgrade preserves all prior bills, shares and balances');
  const strictReceipt=document(400);
  ok((await admin(()=>rpc('split_bill_quote',[strictReceipt]))).reduce((n,s)=>n+s.totalCents,0)===1620,'matching item, subtotal and tax totals remain usable');
  for(const [description,change] of [
    ['one cent subtotal mismatch',r=>{r.subtotal='15.01'}],
    ['one cent final total mismatch',r=>{r.total='16.21'}],
    ['missing declared tax',r=>{r.tax=null}],
    ['invalid tax percentage',r=>{r.tax='101';r.taxUnit='PERCENT'}],
    ['invalid tax text',r=>{r.tax='not-a-number'}],
    ['invalid fee',r=>{r.charges=[{name:'Service',amount:'-1',unit:'PERCENT'}]}],
    ['invalid discount',r=>{r.discount='-1'}]
  ]) {
    const bad=clone(strictReceipt);change(bad.receipt);
    await denied(()=>admin(()=>rpc('split_bill_quote',[bad])),'strict quote rejects '+description);
  }
  const supplied=document(401);supplied.receipt.items=[
    {name:'Lorem',quantity:'1',amount:'1.30'},{name:'Ipsum',quantity:'1',amount:'2.20'},
    {name:'Dolor',quantity:'1',amount:'3.30'},{name:'Consectetur',quantity:'1',amount:'4.60'}];
  supplied.receipt.subtotal='16.50';supplied.receipt.total='16.50';supplied.receipt.tax=null;
  supplied.portions=supplied.receipt.items.map((row,i)=>({id:docId(800+i),itemIndex:i,quantity:'1',people:['user:1','user:2']}));
  await denied(()=>admin(()=>rpc('split_bill_quote',[supplied])),'supplied 11.40 item sum cannot consume a 16.50 receipt');
  supplied.receipt.subtotal='11.40';supplied.receipt.total='11.40';
  ok((await admin(()=>rpc('split_bill_quote',[supplied]))).reduce((n,s)=>n+s.totalCents,0)===1140,'correcting the supplied mismatch enables the receipt immediately');
  const fees=clone(strictReceipt);
  fees.receipt.items=[{name:'Meal',quantity:'1',amount:'100.00'}];fees.receipt.subtotal='100.00';
  fees.receipt.total='111.60';fees.receipt.tax='6';fees.receipt.taxUnit='PERCENT';
  fees.receipt.discount='5';fees.receipt.discountUnit='AMOUNT';fees.receipt.charges=[{name:'Service',amount:'10',unit:'PERCENT'}];
  fees.portions=[{id:docId(801),itemIndex:0,quantity:'1',people:['user:1','user:2']}];
  ok((await admin(()=>rpc('split_bill_quote',[fees]))).reduce((n,s)=>n+s.totalCents,0)===11160,'fee percentages, tax on fees and discount reconcile identically to the app');
  const rounding=clone(fees);rounding.receipt.items[0].amount='11.42';rounding.receipt.subtotal='11.42';rounding.receipt.total='11.40';
  rounding.receipt.tax=null;rounding.receipt.discount=null;rounding.receipt.charges=[{name:'Rounding',amount:'-0.02',unit:'AMOUNT'}];
  ok((await admin(()=>rpc('split_bill_quote',[rounding]))).reduce((n,s)=>n+s.totalCents,0)===1140,'explicit rounding adjustment can match a cash receipt');
  const noSubtotal=clone(strictReceipt);noSubtotal.receipt.subtotal=null;
  ok((await admin(()=>rpc('split_bill_quote',[noSubtotal]))).reduce((n,s)=>n+s.totalCents,0)===1620,'an absent printed subtotal still reconciles all item amounts and tax');
  const publishBad=document(410,10);publishBad.portions=[];publishBad.receipt.subtotal='15.01';
  const noticesBefore=Number(await admin(()=>value('select count(*) as value from user_notification')));
  await denied(()=>actor(1,()=>rpc('split_session_publish',[publishBad,null])),'host cannot share or invite people to a mismatched receipt');
  ok(Number(await admin(()=>value('select count(*) as value from user_notification')))===noticesBefore,'invalid receipt sharing creates no draft or notification');
  const saveBad=document(411);saveBad.receipt.total='16.21';saveBad.paidPeople=saveBad.people.map(p=>p.id);
  await denied(()=>actor(1,()=>rpc('save_receipt_split',[saveBad,1])),'all confirmed flags cannot bypass receipt matching at Save split');
  const liveStrict=document(412,10);
  liveStrict.portions=[{id:docId(810),itemIndex:0,quantity:'2',people:['user:1']},{id:docId(811),itemIndex:1,quantity:'1',people:['user:1']}];
  const strictSession=await actor(1,()=>rpc('split_session_publish',[liveStrict,null]));
  ok(strictSession.document.receipt.total==='16.20','a fully matching group receipt can still be published');
  const stale=clone(liveStrict);stale.receipt.total='16.21';
  await admin(()=>db.query(`update user_notification set "splitSession"=jsonb_set("splitSession",'{document}', $1::jsonb)
    where type='bill_session' and "actorId"=1 and "billId"=$2`,[JSON.stringify(stale),stale.id]));
  const refreshedStale=await actor(1,()=>rpc('split_session_read',[1,stale.id]));
  const strictBasis=await admin(()=>rpc('split_session_card_basis',[refreshedStale.document]));
  let mismatchFailure='';try {await actor(1,()=>rpc('split_session_confirm_card',[1,stale.id,null,true,strictBasis]));}
  catch(error) {mismatchFailure=error.message;}
  ok(mismatchFailure.includes('Total paid does not match'),'an older stored mismatch is rejected by the amount check when confirming group-card payment: '+mismatchFailure);
  assert.deepEqual(await ledgerSnapshot(),beforeStrict);checks++;console.log('PASS every rejected receipt leaves all prior expenses, shares, transactions and wallet balances unchanged');
  ok(Number(await admin(()=>value("select count(*) as value from information_schema.tables where table_schema='public' and table_type='BASE TABLE'")))===14,'strict receipt matching retains exactly fourteen tables');
  console.log('Passed '+checks+' receipt split PostgreSQL checks.');
} finally { await db.close(); }
