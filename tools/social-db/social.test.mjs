import assert from 'node:assert/strict';
import {expenseDb,installTestDatabase,seedUsers} from './expense-db.mjs';
import { PGlite } from '@electric-sql/pglite';

const db = new PGlite();
const upgrade = expenseDb;
let checks = 0;
const ok = (condition, name) => { assert.ok(condition, name); checks++; console.log('PASS ' + name); };
const uid = id => '00000000-0000-0000-0000-' + String(id).padStart(12, '0');
async function actor(id, work) {
  await db.exec('reset role');
  await db.query("select set_config('request.jwt.claim.sub', $1, false)", [id ? uid(id) : '']);
  await db.exec(id ? 'set role authenticated' : 'set role anon');
  return work();
}
async function admin(work) { await db.exec('reset role'); return work(); }
async function value(sql, params = []) { return (await db.query(sql, params)).rows[0]?.value; }
async function denied(work, name) {
  let failed = false;
  try { await work(); } catch { failed = true; }
  ok(failed, name);
}
const rpc = (name, values = []) => value(
  'select public.' + name + '(' + values.map((_, i) => '$' + (i + 1)).join(',') + ') as value', values);

try {
  await installTestDatabase(db);
  await seedUsers(db, ['Alice', 'Bob', 'Carol', 'Dave', 'Eve']);
  await db.exec('insert into wallet(id,"userId",name,balance) overriding system value values(1,1,\'Cash\',500)');
  await db.exec('insert into user_friend("userId","friendId") values(1,2),(2,1)');
  ok(Number(await value('select count(*) as value from user_friend')) === 2, 'confirmed friends have reciprocal links');

  const request = await actor(2, () => rpc('social_request_friend', [3]));
  const duplicate = await actor(2, () => rpc('social_request_friend', [3]));
  ok(request === duplicate, 'repeated friend request is idempotent');
  await denied(() => actor(3, () => rpc('social_request_friend', [2])), 'reverse request must be answered in notifications');
  await denied(() => actor(1, () => rpc('social_respond_request', [request, true])), 'unrelated user cannot accept a friend request');
  ok(await actor(3, () => rpc('social_respond_request', [request, true])) === 'accepted', 'recipient accepts friend request');
  await actor(3, () => rpc('social_respond_request', [request, true]));
  ok(Number(await admin(() => value('select count(*) as value from user_friend where ("userId"=2 and "friendId"=3) or ("userId"=3 and "friendId"=2)'))) === 2, 'accept creates exactly two reciprocal links');
  ok(Number(await admin(() => value("select count(*) as value from user_notification where type='friend_accepted'"))) === 1, 'repeated accept sends only one notification');
  await denied(() => actor(2, () => rpc('social_request_friend', [2])), 'self-friending rejected');
  await denied(() => actor(2, () => rpc('social_request_friend', [999])), 'missing account rejected');
  await denied(() => actor(2, () => db.exec('insert into user_friend("userId","friendId") values(2,5)')), 'direct friendship forgery rejected');

  const declined = await actor(1, () => rpc('social_request_friend', [4]));
  await actor(4, () => db.query("update user_notification set status='accepted' where id=$1", [declined]));
  ok(await admin(() => value('select status as value from user_notification where id=$1', [declined])) === 'pending', 'client cannot forge acceptance via update');
  await denied(() => actor(4, () => db.exec("insert into user_notification(\"userId\",type,\"actorId\",status) values(4,'friend_request',1,'pending')")), 'client cannot forge a request notification');
  ok(await actor(4, () => rpc('social_respond_request', [declined, false])) === 'declined', 'recipient can decline');
  ok(Number(await admin(() => value('select count(*) as value from user_friend where "userId"=4 and "friendId"=1'))) === 0, 'declining does not create friendship');
  const again = await actor(1, () => rpc('social_request_friend', [4]));
  ok(again !== declined, 'new request allowed after decline');
  await actor(4, () => rpc('social_mark_notifications_read'));
  ok(await admin(() => value('select status as value from user_notification where id=$1', [again])) === 'pending', 'marking notifications read never accepts a request');

  const group = await actor(1, () => rpc('social_create_group', ['Weekend', [2]]));
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1', [group]))) === 1, 'creation adds owner only, friends remain invited');
  const invitation = await actor(2, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [group]));
  ok(!!invitation, 'group invitation reaches recipient notification bell');
  ok(Number(await actor(5, () => value('select count(*) as value from user_notification where id=$1', [invitation]))) === 0, 'outsider cannot read an invitation');
  await denied(() => actor(2, () => rpc('social_invite_group', [group, [3]])), 'invited user cannot invite before joining');
  await actor(2, () => rpc('social_respond_request', [invitation, true]));
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=2', [group]))) === 1, 'accepted invitation creates membership');

  await actor(2, () => db.query('update group_table set name=$1, "avatarPreset"=$2 where id=$3', ['Forged', 'x', group]));
  ok(await admin(() => value('select name as value from group_table where id=$1', [group])) === 'Weekend', 'member cannot edit group name or avatar');
  await actor(2, () => db.query('delete from group_member where "groupId"=$1 and "userId"=1', [group]));
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=1', [group]))) === 1, 'member cannot remove owner');
  await denied(() => actor(2, () => db.query('insert into group_member("groupId","userId") values($1,5)', [group])), 'member cannot add arbitrary accounts directly');
  await denied(() => actor(2, () => rpc('social_invite_group', [group, [5]])), 'member cannot invite non-friends');
  ok(Number(await actor(2, () => rpc('social_invite_group', [group, [3]]))) === 1, 'member can invite own accepted friends');
  ok(Number(await actor(2, () => rpc('social_invite_group', [group, [3]]))) === 0, 'duplicate group invitation is not queued');
  const carolInvite = await actor(3, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [group]));
  await actor(3, () => rpc('social_respond_request', [carolInvite, true]));
  await actor(2, () => db.query('delete from group_member where "groupId"=$1 and "userId"=3', [group]));
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=3', [group]))) === 1, 'member cannot remove another member');
  await actor(1, () => db.query('delete from group_member where "groupId"=$1 and "userId"=3', [group]));
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=3', [group]))) === 0, 'owner can remove a member');
  await actor(1, () => db.query('update group_table set name=$1 where id=$2', ['Updated', group]));
  ok(await admin(() => value('select name as value from group_table where id=$1', [group])) === 'Updated', 'owner can edit group');
  const before = Number(await admin(() => value('select count(*) as value from group_table')));
  await denied(() => actor(1, () => rpc('social_create_group', ['Invalid friends', [5]])), 'group creation with a non-friend fails');
  ok(Number(await admin(() => value('select count(*) as value from group_table'))) === before, 'failed creation rolls back group and membership');

  ok(await actor(1, () => rpc('social_can_chat', ['chat:1:2'])) === true, 'accepted friends may join canonical private chat');
  ok(await actor(2, () => rpc('social_can_chat', ['chat:1:2'])) === true, 'both participants may join');
  ok(await actor(5, () => rpc('social_can_chat', ['chat:1:2'])) === false, 'outsider cannot join a friend pair channel');
  ok(await actor(1, () => rpc('social_can_chat', ['chat:2:1'])) === false, 'reversed topic rejected');
  ok(await actor(1, () => rpc('social_can_chat', ['chat:1:5'])) === false, 'non-friend chat rejected');
  ok(await actor(1, () => rpc('social_can_chat', ['chat:1:2:extra'])) === false, 'malformed topic rejected');
  await actor(1, () => db.query("select set_config('realtime.topic','chat:1:2',false)"));
  await actor(1, () => db.exec("insert into realtime.messages(extension,payload) values('broadcast','{}')"));
  await denied(() => actor(5, () => db.exec("insert into realtime.messages(extension,payload) values('broadcast','{}')")), 'private broadcast policy rejects outsiders');
  await admin(() => db.exec('truncate realtime.messages'));
  await denied(() => actor(null, () => rpc('social_can_chat', ['chat:1:2'])), 'anonymous chat denied');
  await denied(() => actor(null, () => rpc('social_request_friend', [1])), 'anonymous friend request denied');

  await actor(2, () => rpc('social_invite_group', [group, [3]]));
  const expired = await actor(3, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [group]));
  await actor(1, () => db.query('delete from group_table where id=$1', [group]));
  ok(await actor(3, () => rpc('social_respond_request', [expired, true])) === 'cancelled', 'deleted group invitation expires safely');

  const count = Number(await admin(() => value('select count(*) as value from user_notification')));
  await admin(() => db.exec(upgrade));
  ok(Number(await value('select count(*) as value from user_notification')) === count, 'upgrade is repeatable without duplicating notifications');
  ok(Number(await value('select balance as value from wallet where id=1')) === 500, 'financial balances remain unchanged');
  ok(Number(await value("select count(*) as value from pg_tables where schemaname='public' and tablename like '%chat%'")) === 0, 'no chat message table created');

  const publicTablesBefore = Number(await admin(() => value("select count(*) as value from pg_tables where schemaname='public'")));
  const chatUpgrade = expenseDb;
  await admin(() => db.exec(chatUpgrade));
  const ownershipUpgrade = expenseDb;
  await admin(() => db.exec(ownershipUpgrade));
  ok(await actor(1, () => rpc('social_chat_delete_policy')) === 'sender_only', 'chat deletion policy is sender-only');
  await denied(() => actor(null, () => rpc('social_chat_delete_policy')), 'anonymous deletion-policy lookup is rejected');
  ok(Number(await admin(() => value("select count(*) as value from pg_tables where schemaname='public'"))) === publicTablesBefore, 'chat upgrade adds no public tables');
  const messageId = '11111111-1111-4111-8111-111111111111';
  const message2 = '22222222-2222-4222-8222-222222222222';
  const sent = await actor(1, () => rpc('social_chat_send', ['friend', 2, messageId, '  Hello offline Bob  ']));
  ok(sent.text === 'Hello offline Bob' && Number(sent.senderId) === 1 && sent.revision === 1, 'server stores message with authenticated sender, trimmed text and revision');
  const offline = await actor(2, () => rpc('social_chat_read', ['friend', 1, 0]));
  ok(offline.events.length === 1 && offline.events[0].text === sent.text, 'offline friend receives server history without realtime presence');
  await actor(1, () => rpc('social_chat_send', ['friend', 2, messageId, 'Hello offline Bob']));
  ok((await actor(2, () => rpc('social_chat_read', ['friend', 1, 0]))).events.length === 1, 'retry after timeout does not duplicate a message');
  await denied(() => actor(2, () => rpc('social_chat_send', ['friend', 1, messageId, 'spoof'])), 'another sender cannot reuse a message ID');
  await denied(() => actor(5, () => rpc('social_chat_read', ['friend', 1, 0])), 'non-friend cannot read chat');
  await denied(() => actor(null, () => rpc('social_chat_read', ['friend', 1, 0])), 'anonymous history read denied');
  await denied(() => actor(1, () => rpc('social_chat_send', ['friend', 2, message2, ' '])), 'blank messages rejected');
  await denied(() => actor(1, () => rpc('social_chat_send', ['friend', 2, message2, 'x'.repeat(2001)])), 'oversized messages rejected');
  await denied(() => actor(1, () => rpc('social_chat_read', ['friend', 2, -1])), 'invalid cursor rejected');
  const beforeForeignDelete = await admin(() => value('select chat::text as value from user_friend where "userId"=1 and "friendId"=2'));
  await denied(() => actor(2, () => rpc('social_chat_delete', ['friend', 1, messageId])), 'recipient cannot delete or hide another sender message');
  ok(await admin(() => value('select chat::text as value from user_friend where "userId"=1 and "friendId"=2')) === beforeForeignDelete,
    'rejected recipient deletion leaves content, revision and hidden flags unchanged');
  ok((await actor(2, () => rpc('social_chat_read', ['friend', 1, 0]))).events[0].text === sent.text, 'received message stays visible to the recipient');
  ok((await actor(1, () => rpc('social_chat_read', ['friend', 2, 0]))).events[0].text === sent.text, 'received message stays visible to the sender');
  await actor(1, () => rpc('social_chat_delete', ['friend', 2, messageId]));
  const deleted = await actor(2, () => rpc('social_chat_read', ['friend', 1, 1]));
  ok(deleted.events[0].kind === 'delete' && deleted.events[0].text === '', 'sender deletion reaches reconnecting recipients as a tombstone');
  ok(await admin(() => value('select chat::text as value from user_friend where "userId"=1 and "friendId"=2')).then(s => !s.includes('Hello offline Bob')), 'deleted content is removed from persisted JSON');
  await actor(1, () => rpc('social_chat_send', ['friend', 2, messageId, 'late retry']));
  ok((await actor(1, () => rpc('social_chat_read', ['friend', 2, 0]))).events[0].kind === 'delete', 'late send retry cannot resurrect a deletion');

  const legacyMessageId='44444444-4444-4444-8444-444444444444';
  await actor(1, () => rpc('social_chat_send', ['friend',2,legacyMessageId,'Legacy hidden message']));
  await admin(() => db.query(`update user_friend set chat=jsonb_set(chat,array['messages',
      (select (ordinality-1)::text from jsonb_array_elements(chat->'messages') with ordinality entries(message,ordinality)
       where message->>'id'=$1),'hiddenFor'],'[2]'::jsonb) where "userId"=1 and "friendId"=2`,[legacyMessageId]));
  const legacyHistory=await admin(() => value('select chat::text as value from user_friend where "userId"=1 and "friendId"=2'));
  await admin(() => db.exec(ownershipUpgrade));
  await admin(() => db.exec(ownershipUpgrade));
  ok(await admin(() => value('select chat::text as value from user_friend where "userId"=1 and "friendId"=2'))===legacyHistory,
    'ownership upgrade is repeatable without rewriting existing history');
  ok((await actor(2, () => rpc('social_chat_read',['friend',1,0]))).events.find(event=>event.id===legacyMessageId).kind==='delete',
    'ownership upgrade does not resurrect messages hidden by older versions');
  await denied(() => actor(2, () => rpc('social_chat_delete',['friend',1,legacyMessageId])), 'already-hidden foreign messages still cannot be deleted');

  const chatGroup = await actor(1, () => rpc('social_create_group', ['Chat group', [2]]));
  const chatInvite = await actor(2, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [chatGroup]));
  await actor(2, () => rpc('social_respond_request', [chatInvite, true]));
  ok(await actor(2, () => rpc('social_can_chat', ['group-chat:' + chatGroup])), 'group member can join group presence');
  ok(!(await actor(5, () => rpc('social_can_chat', ['group-chat:' + chatGroup]))), 'outsider cannot join group presence');
  await actor(2, () => rpc('social_chat_send', ['group', chatGroup, message2, 'Group hello']));
  ok((await actor(1, () => rpc('social_chat_read', ['group', chatGroup, 0]))).events[0].text === 'Group hello', 'group member message is readable by the owner');
  await denied(() => actor(1, () => rpc('social_chat_delete', ['group', chatGroup, message2])), 'group owner cannot delete or hide another member message');
  ok((await actor(1, () => rpc('social_chat_read', ['group', chatGroup, 0]))).events[0].text === 'Group hello', 'rejected group-owner deletion preserves the message');
  const ownGroupDelete = await actor(2, () => rpc('social_chat_delete', ['group', chatGroup, message2]));
  ok(ownGroupDelete.kind === 'delete', 'group member can delete their own message');
  ok((await actor(2, () => rpc('social_chat_delete', ['group', chatGroup, message2]))).revision === ownGroupDelete.revision, 'repeated own deletion does not create another revision');
  ok((await actor(1, () => rpc('social_chat_read', ['group', chatGroup, 0]))).events[0].kind === 'delete', 'own deletion reaches other group members');
  await denied(() => actor(5, () => rpc('social_chat_read', ['group', chatGroup, 0])), 'outsider cannot read group history');
  await denied(() => actor(5, () => rpc('social_chat_send', ['group', chatGroup, messageId, 'outsider'])), 'outsider cannot send to group');
  await denied(() => actor(1, () => db.query("update group_table set chat='{}' where id=$1", [chatGroup])), 'even owner cannot directly overwrite chat history');
  await denied(() => actor(1, () => db.exec("insert into group_table(name,\"createdBy\",chat) values('Forged',1,'{}')")), 'direct group insert cannot forge a chat document');
  await denied(() => actor(1, () => rpc('social_chat_commit', ['group', chatGroup, {}])), 'internal write helper is not publicly callable');
  await denied(() => actor(1, () => rpc('social_chat_document', ['group', chatGroup, true])), 'internal read helper is not publicly callable');
  await actor(1, () => db.query("update group_table set name='Renamed' where id=$1", [chatGroup]));
  ok(await admin(() => value('select name as value from group_table where id=$1', [chatGroup])) === 'Renamed', 'owner can still edit group name');
  await actor(1, () => db.query('delete from group_member where "groupId"=$1 and "userId"=2', [chatGroup]));
  await denied(() => actor(2, () => rpc('social_chat_read', ['group', chatGroup, 0])), 'removed member loses history access');
  await denied(() => actor(2, () => rpc('social_chat_delete', ['group', chatGroup, message2])), 'removed member cannot mutate old group messages');

  const pageGroup = await actor(1, () => rpc('social_create_group', ['Pagination', []]));
  for (let i = 1; i <= 205; i++) {
    await actor(1, () => rpc('social_chat_send', ['group', pageGroup, '33333333-3333-4333-8333-' + String(i).padStart(12,'0'), 'message ' + i]));
  }
  const firstPage = await actor(1, () => rpc('social_chat_read', ['group', pageGroup, 0]));
  const nextPage = await actor(1, () => rpc('social_chat_read', ['group', pageGroup, firstPage.cursor]));
  ok(firstPage.events.length === 200 && firstPage.hasMore && nextPage.events.length === 5 && !nextPage.hasMore, 'revision pagination returns all messages without silently truncating history');
  await actor(1, () => rpc('social_chat_delete', ['group', pageGroup, firstPage.events[0].id]));
  const delta = await actor(1, () => rpc('social_chat_read', ['group', pageGroup, nextPage.cursor]));
  ok(delta.events.length === 1 && delta.events[0].kind === 'delete', 'deletion of an old message appears in the next revision delta');

  const names = await actor(1, () => db.query("select * from social_search_people('bo')"));
  ok(names.rows.length === 1 && names.rows[0].name === 'Bob' && names.rows[0].relationship === 'friend', 'friend search uses profile name and relationship');
  ok(Object.keys(names.rows[0]).sort().join(',') === 'id,name,relationship', 'name search exposes no email or auth identity');
  ok((await actor(1, () => db.query("select * from social_search_people('bob@test.invalid')"))).rows.length === 0, 'email does not match name search');
  ok((await actor(1, () => db.query("select * from social_search_people('%')"))).rows.length === 0, 'wildcards are literal in name search');
  await admin(() => db.exec(chatUpgrade));
  ok((await actor(1, () => rpc('social_chat_read', ['group', pageGroup, 0]))).events.length === 200, 'rerunning chat upgrade preserves history');
  ok(Number(await admin(() => value('select balance as value from wallet where id=1'))) === 500, 'chat upgrade does not change wallet money');


  const membershipUpgrade = expenseDb;
  const tablesBeforeMembership = Number(await admin(() => value("select count(*) as value from pg_tables where schemaname='public'")));
  await admin(() => db.exec(membershipUpgrade));
  ok(Number(await value("select count(*) as value from pg_tables where schemaname='public'")) === tablesBeforeMembership, 'leaving groups adds no tables');
  const exitGroup = await actor(1, () => rpc('social_create_group', ['Group to leave', [2]]));
  const exitInvite = await actor(2, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [exitGroup]));
  await actor(2, () => rpc('social_respond_request', [exitInvite, true]));
  await actor(1, () => rpc('social_chat_send', ['group', exitGroup, messageId, 'Retained group history']));
  await denied(() => actor(5, () => rpc('social_leave_group', [exitGroup, null, false])), 'outsider cannot leave or alter someone else group');
  await denied(() => actor(null, () => rpc('social_leave_group', [exitGroup, null, false])), 'anonymous departure rejected');
  await denied(() => actor(2, () => rpc('social_leave_group', [exitGroup, 1, false])), 'ordinary member cannot transfer ownership');
  await denied(() => actor(2, () => rpc('social_leave_group', [exitGroup, null, true])), 'ordinary member cannot delete a group');
  await denied(() => actor(1, () => rpc('social_leave_group', [exitGroup, null, false])), 'owner must choose a successor when members remain');
  await denied(() => actor(1, () => rpc('social_leave_group', [exitGroup, 5, false])), 'owner cannot transfer to a non-member');
  await denied(() => actor(1, () => rpc('social_leave_group', [exitGroup, 1, false])), 'owner cannot select themselves as successor');
  await denied(() => actor(1, () => rpc('social_leave_group', [exitGroup, null, true])), 'stale empty-group dialog cannot delete a group with another member');
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1', [exitGroup]))) === 2, 'rejected departures leave membership intact');

  await actor(2, () => rpc('social_invite_group', [exitGroup, [3]]));
  const pendingExitInvite = await actor(3, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [exitGroup]));
  ok(await actor(2, () => rpc('social_leave_group', [exitGroup, null, false])) === 'left', 'member can leave their own group');
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=2', [exitGroup]))) === 0, 'departing member is removed');
  ok(await admin(() => value('select status as value from user_notification where id=$1', [pendingExitInvite])) === 'cancelled', 'departing member pending invitations are cancelled');
  ok((await actor(1, () => rpc('social_chat_read', ['group', exitGroup, 0]))).events[0].text === 'Retained group history', 'remaining member retains group chat history');
  await denied(() => actor(2, () => rpc('social_chat_read', ['group', exitGroup, 0])), 'departed member cannot read group chat');
  await denied(() => actor(1, () => rpc('social_leave_group', [exitGroup, null, false])), 'becoming the sole member never silently deletes the group');

  await actor(1, () => rpc('social_invite_group', [exitGroup, [2]]));
  const returnInvite = await actor(2, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [exitGroup]));
  await actor(2, () => rpc('social_respond_request', [returnInvite, true]));
  ok(await actor(1, () => rpc('social_leave_group', [exitGroup, 2, false])) === 'transferred', 'owner can transfer ownership and leave atomically');
  ok(Number(await admin(() => value('select "createdBy" as value from group_table where id=$1', [exitGroup]))) === 2, 'chosen member becomes owner');
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=1', [exitGroup]))) === 0, 'previous owner no longer belongs to the group');
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1 and "userId"=2', [exitGroup]))) === 1, 'new owner keeps their membership');
  await denied(() => actor(1, () => rpc('social_chat_read', ['group', exitGroup, 0])), 'previous owner loses group chat access');
  await denied(() => admin(() => db.query('delete from group_member where "groupId"=$1 and "userId"=2', [exitGroup])), 'owner membership guard prevents orphaned ownership');
  ok((await actor(2, () => rpc('social_chat_read', ['group', exitGroup, 0]))).events[0].text === 'Retained group history', 'ownership transfer preserves messages');
  await actor(1, () => db.query('delete from group_table where id=$1', [exitGroup]));
  ok(Number(await admin(() => value('select count(*) as value from group_table where id=$1', [exitGroup]))) === 1, 'former owner cannot delete the remaining group');
  ok(await actor(2, () => rpc('social_leave_group', [exitGroup, null, true])) === 'deleted', 'sole owner can explicitly confirm delete and leave');
  ok(Number(await admin(() => value('select count(*) as value from group_table where id=$1', [exitGroup]))) === 0, 'explicit deletion removes the group without membership trigger blocking cascade');

  const sharedAfterRemoval = await actor(1, () => rpc('social_create_group', ['Shared after removal', [2]]));
  const sharedInvite = await actor(2, () => value("select id as value from user_notification where type='group_invite' and status='pending' and \"groupId\"=$1", [sharedAfterRemoval]));
  await actor(2, () => rpc('social_respond_request', [sharedInvite, true]));
  await actor(1, () => rpc('social_chat_send', ['friend', 2, message2, 'Private chat to remove']));
  await actor(5, () => rpc('social_remove_friend', [2]));
  ok(Number(await admin(() => value('select count(*) as value from user_friend where ("userId"=1 and "friendId"=2) or ("userId"=2 and "friendId"=1)'))) === 2, 'outsider cannot delete another friendship');
  await actor(1, () => rpc('social_remove_friend', [2]));
  ok(Number(await admin(() => value('select count(*) as value from user_friend where ("userId"=1 and "friendId"=2) or ("userId"=2 and "friendId"=1)'))) === 0, 'remove friend deletes both reciprocal links and stored private history');
  ok(!(await actor(2, () => rpc('social_can_chat', ['chat:1:2']))), 'removed friendship cannot reconnect to private chat');
  await denied(() => actor(1, () => rpc('social_chat_read', ['friend', 2, 0])), 'private chat no longer readable after removing friend');
  ok(Number(await admin(() => value('select count(*) as value from group_member where "groupId"=$1', [sharedAfterRemoval]))) === 2, 'removing a friend preserves shared group membership');
  ok(Number(await admin(() => value('select count(*) as value from user_friend where ("userId"=2 and "friendId"=3) or ("userId"=3 and "friendId"=2)'))) === 2, 'removing a friend does not affect unrelated friendships');
  await actor(1, () => rpc('social_remove_friend', [2]));
  await admin(() => db.exec(membershipUpgrade));
  ok(Number(await value('select count(*) as value from group_member where "groupId"=$1', [sharedAfterRemoval])) === 2, 'membership upgrade is repeatable and preserves existing members');
  ok(Number(await value('select balance as value from wallet where id=1')) === 500, 'leaving and friend removal do not change wallet money');


  const notificationUpgrade = expenseDb;
  await admin(() => db.exec(notificationUpgrade));
  await admin(() => db.exec(`insert into user_notification("userId",type,"actorId",status,title,"isRead")
    values (1,'friend_request',5,'pending','Social pending',false),
      (1,'friend_accepted',2,'info','Social result',false),
      (1,'bill_reminder',null,null,'General reminder',false),
      (2,'bill_reminder',null,null,'Other account',false)`));
  await actor(1, () => rpc('social_mark_notifications_read_scope', ['general']));
  ok(await admin(() => value("select \"isRead\" as value from user_notification where title='General reminder'")), 'bell marks only general reminders read');
  ok(!(await admin(() => value("select \"isRead\" as value from user_notification where title='Social pending'"))), 'bell does not read friend requests');
  ok(!(await admin(() => value("select \"isRead\" as value from user_notification where title='Social result'"))), 'bell does not read friend acceptance results');
  ok(!(await admin(() => value("select \"isRead\" as value from user_notification where title='Other account'"))), 'reading reminders cannot affect another account');
  await admin(() => db.exec("update user_notification set \"isRead\"=false where title='General reminder'"));
  await actor(1, () => rpc('social_mark_notifications_read_scope', ['social']));
  ok(await admin(() => value("select \"isRead\" as value from user_notification where title='Social pending'")), 'people inbox marks friend requests read');
  ok(!(await admin(() => value("select \"isRead\" as value from user_notification where title='General reminder'"))), 'people inbox does not read general reminders');
  ok(await admin(() => value("select status as value from user_notification where title='Social pending'")) === 'pending', 'reading a request never accepts it');
  await denied(() => actor(1, () => rpc('social_mark_notifications_read_scope', ['all'])), 'unknown notification scope rejected');
  await denied(() => actor(null, () => rpc('social_mark_notifications_read_scope', ['social'])), 'anonymous notification marking rejected');
  await admin(() => db.exec(notificationUpgrade));
  ok(Number(await value("select count(*) as value from pg_tables where schemaname='public'")) === tablesBeforeMembership, 'notification upgrade adds no tables and is repeatable');

  console.log('OK (' + checks + ' PostgreSQL checks)');
} finally { await db.close(); }
