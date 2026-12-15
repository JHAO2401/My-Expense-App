package com.example.myexpenseapp.ui.screens

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import com.example.myexpenseapp.data.chat.privateChatTopic
import com.example.myexpenseapp.data.repository.ExpenseRepository
import org.junit.Assert.assertEquals
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Explicit deployment check: reads schema only; never creates accounts, requests, groups or messages. */
@RunWith(AndroidJUnit4::class)
class SocialBackendReadinessTest {
    @get:org.junit.Rule
    val activityRule = androidx.test.ext.junit.rules.ActivityScenarioRule(androidx.activity.ComponentActivity::class.java)

    @org.junit.Before fun keepNetworkChecksForegrounded() {
        activityRule.scenario.onActivity {
            it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    @Test(timeout = 60_000) fun accountDeletionRejectsUnconfirmedRequestWithoutDeletingAnyAccount()=runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; account deletion policy was not checked.",user!=null)
        val client=SupabaseClientProvider.client
        assertEquals("self_only_files_before_account_v2",client.postgrest.rpc("account_deletion_policy").decodeAs<String>())
        try {
            client.postgrest.rpc("account_delete_own",buildJsonObject {put("p_confirm",false);put("p_email","invalid-readiness-only")})
            org.junit.Assert.fail("An unconfirmed request must never delete an account.")
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {assertEquals("42501",failure.code)}
        assertEquals(checkNotNull(user).id,SupabaseAuthRepository.currentAppUser()?.id)
    }

    @Test(timeout = 60_000) fun groupCardPrivacyMediaAndReadPermissionsAreDeployedWithoutChangingAnyCard() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; group card privacy was not checked.",user!=null)
        val client=SupabaseClientProvider.client
        assertEquals("Run supabase/expense_db.sql if unavailable.","member_card_only_shared_overview_v2",
            client.postgrest.rpc("group_card_privacy_policy").decodeAs<String>())
        client.from("group_table").select(columns=Columns.list("id,name,createdBy,createdAt,avatarPath,avatarMimeType,avatarPreset")) {limit(1)}
        try {
            client.from("group_table").select(columns=Columns.list("groupCards")) {limit(1)}
            org.junit.Assert.fail("Private raw card JSON must not be directly selectable.")
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {assertEquals("42501",failure.code)}
        assertFalse(client.postgrest.rpc("can_write_group_card_media",buildJsonObject {put("object_name","invalid-readiness-only")}).decodeAs<Boolean>())
        val groups=ExpenseRepository.getInstance(context).getGroupsByUser(checkNotNull(user).id)
        groups.firstOrNull()?.let {
            val state=com.example.myexpenseapp.data.repository.GroupCardRepository(context).get(it.id)
            assertEquals(it.id,state.groupId)
            state.cards.firstOrNull {card->card.userId==user.id}?.let {card->assertFalse(card.moneyHidden);assertFalse(card.informationHidden)}
        }
    }

    @Test(timeout = 60_000) fun senderOnlyDeletionPolicyIsDeployedWithoutDeletingAnyMessage() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; delete ownership was not checked.",user!=null)
        val policy=SupabaseClientProvider.client.postgrest.rpc("social_chat_delete_policy").decodeAs<String>()
        assertEquals("Run supabase/expense_db.sql if unavailable.","sender_only",policy)
    }

    @Test(timeout = 60_000) fun splitPagePresenceAndCompletePaymentsAreDeployedWithoutEnteringAnyBill() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; split attendance policy was not checked.",user!=null)
        assertEquals("Run supabase/expense_db.sql if unavailable.","presence_and_complete_payments",
            SupabaseClientProvider.client.postgrest.rpc("split_session_interaction_policy").decodeAs<String>())
    }

    @Test(timeout = 60_000) fun groupCardSplitAndEntryAdmissionUpgradeIsDeployedWithoutChangingAnyBill() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; group-card split upgrade was not checked.",user!=null)
        try {
            SupabaseClientProvider.client.postgrest.rpc("split_session_leave",buildJsonObject {
                put("p_owner_id",-1L);put("p_bill_id","invalid-readiness-only")
            })
            org.junit.Assert.fail("A nonexistent session must not change admission state.")
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.","42501",failure.code)
            assertTrue(failure.message.orEmpty().contains("unavailable to your account"))
        }
    }

    @Test(timeout = 60_000) fun sharedSplitSessionsAreDeployedWithoutJoiningOrChangingRealBills() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; shared split backend was not checked.",user!=null)
        SupabaseClientProvider.client.postgrest.rpc("split_session_list")
            .decodeList<com.example.myexpenseapp.data.entity.SplitSessionListing>()
        val failure=try {
            SupabaseClientProvider.client.postgrest.rpc("split_session_join",buildJsonObject {
                put("p_owner_id",checkNotNull(user).id);put("p_bill_id","invalid-readiness-only")
            })
            null
        } catch(error: Exception) {error}
        assertTrue("Run supabase/expense_db.sql if Join/Rejoin is unavailable.",
            failure?.message?.contains("This split is unavailable to your account.")==true)
    }

    @Test(timeout = 60_000) fun splitRemindersAndChosenCardsAreDeployedWithoutSendingOrPaying() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; split interaction backend was not checked.",user!=null)
        val id=checkNotNull(user).id
        val client=SupabaseClientProvider.client
        val reminderFailure = try {
            client.postgrest.rpc("split_remind_person",buildJsonObject {
                put("p_bill_id","00000000-0000-4000-8000-000000000000")
                put("p_user_id",id);put("p_title","Readiness check");put("p_group_id",kotlinx.serialization.json.JsonNull)
            })
            null
        } catch (failure: Exception) { failure }
        assertTrue("Run supabase/expense_db.sql: self-reminder must be refused.",
            reminderFailure?.message?.contains("Choose another participant.")==true)
        val paymentFailure = try {
            client.postgrest.rpc("split_confirm_group_payment_v2",buildJsonObject {
                put("p_expense_id",-1);put("p_confirmed",true);put("p_wallet_id",-1)
            })
            null
        } catch (failure: Exception) { failure }
        assertTrue("Chosen-card group payment backend is missing or has unexpected permissions.",
            paymentFailure?.message?.contains("This is not your bill to confirm.")==true)
    }

    @Test(timeout = 60_000) fun existingProjectHasTheSocialUpgrade() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; server readiness was not checked.", user != null)
        val client = SupabaseClientProvider.client
        try {
            val denied = client.postgrest.rpc("social_can_chat", buildJsonObject {
                put("topic_name", "invalid-readiness-check")
            }).decodeAs<Boolean>()
            assertFalse(denied)
            client.from("user_notification").select(columns = Columns.list("id,actorId,groupId,status")) {
                limit(1)
            }
        } catch (_: Exception) {
            throw AssertionError("Social server upgrade is unavailable. Run supabase/expense_db.sql in this app's Supabase project.")
        }
    }

    @Test(timeout = 60_000) fun persistedChatAndNameSearchAreAvailable() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; cloud chat was not checked.", user != null)
        val client = SupabaseClientProvider.client
        try {
            client.from("user_friend").select(columns = Columns.list("userId,friendId,chat")) { limit(1) }
            client.from("group_table").select(columns = Columns.list("id,chat")) { limit(1) }
            val empty = client.postgrest.rpc("social_search_people", buildJsonObject { put("search_name","") })
                .decodeList<com.example.myexpenseapp.data.repository.SocialPerson>()
            org.junit.Assert.assertTrue(empty.isEmpty())
            val repository = ExpenseRepository.getInstance(context)
            val friend = repository.getFriendsByUser(user!!.id).firstOrNull()
            if (friend != null) {
                com.example.myexpenseapp.data.chat.CloudChatRepository().read(friend.id, 0)
            }
            val group = repository.getGroupsByUser(user.id).firstOrNull()
            if (group != null) {
                com.example.myexpenseapp.data.chat.CloudChatRepository().read(-group.id, 0)
                val channel = client.channel("group-chat:${group.id}") { isPrivate = true }
                try {
                    withTimeout(20_000) { channel.subscribe(blockUntilSubscribed = true) }
                    assertEquals(RealtimeChannel.Status.SUBSCRIBED, channel.status.value)
                } finally { client.realtime.removeChannel(channel) }
            }
        } catch (failure: Exception) {
            throw AssertionError("Cloud chat server update is unavailable. Run supabase/expense_db.sql.", failure)
        }
    }

    @Test(timeout = 60_000) fun notificationScopesRejectUnknownValuesWithoutMarkingAnythingRead() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; notification scope was not checked.", user != null)
        try {
            SupabaseClientProvider.client.postgrest.rpc("social_mark_notifications_read_scope", buildJsonObject {
                put("notice_scope","invalid-readiness-check")
            })
            org.junit.Assert.fail("Unknown scope must be rejected.")
        } catch (failure: io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.", "P0001", failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("Invalid notification scope."))
        }
    }

    @Test(timeout = 60_000) fun receiptMatchingIsDeployedWithoutUsingOrChangingAReceipt() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; receipt amount policy was not checked.",user!=null)
        assertEquals("Run supabase/expense_db.sql if unavailable.","strict_cent_match",
            SupabaseClientProvider.client.postgrest.rpc("receipt_amount_policy").decodeAs<String>())
        SupabaseClientProvider.client.postgrest.rpc("receipt_require_matched",buildJsonObject {
            put("receipt",buildJsonObject {
                put("total","16.20");put("subtotal","15.00");put("tax","1.20")
                put("items",kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject {put("name","Synthetic receipt check");put("quantity","1");put("amount","15.00")})
                })
            })
        })
    }

    @Test(timeout = 60_000) fun groupBudgetCardsAreDeployedWithoutCreatingOrChangingAnyCard() = runBlocking<Unit> {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user=SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; group cards were not checked.",user!=null)
        try {
            SupabaseClientProvider.client.postgrest.rpc("group_cards_get",buildJsonObject {put("p_group_id",-1L)})
            org.junit.Assert.fail("A nonexistent group must not expose card data.")
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.","42501",failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("unavailable to your account"))
        }
    }

    @Test(timeout = 60_000) fun recentSplitSchemaIsDeployedWithoutJoiningPayingOrHidingAnyBill() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; Recent split was not checked.",user != null)
        com.example.myexpenseapp.data.repository.SplitBillRepository(context).sessions()
        try {
            SupabaseClientProvider.client.postgrest.rpc("split_session_hide",buildJsonObject {
                put("p_owner_id",user!!.id);put("p_bill_id","invalid-readiness-only")
            })
            org.junit.Assert.fail("A nonexistent Recent split must not be hidden.")
        } catch (failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.","42501",failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("unavailable to your account"))
        }
    }

    @Test(timeout = 60_000) fun memberCardApprovalIsDeployedWithoutConfirmingOrChangingAnyBill() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; member card approval was not checked.",user != null)
        try {
            SupabaseClientProvider.client.postgrest.rpc("split_session_confirm_card",buildJsonObject {
                put("p_owner_id",user!!.id);put("p_bill_id","invalid-readiness-only")
                put("p_wallet_id",kotlinx.serialization.json.JsonNull);put("p_confirmed",false)
                put("p_basis",buildJsonObject {})
            })
            org.junit.Assert.fail("A nonexistent split must not change any card approval.")
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.","42501",failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("unavailable to your account"))
        }
    }

    @Test(timeout = 60_000) fun billInvitationSchemaAndResponseAreAvailableWithoutSendingInvites() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; bill invitations were not checked.",user != null)
        val client = SupabaseClientProvider.client
        client.from("user_notification").select(columns = Columns.list("id,billId,isDismissed")) { limit(1) }
        try {
            client.postgrest.rpc("split_respond_invitation",buildJsonObject { put("p_notification_id",-1L);put("p_accept",false) })
            org.junit.Assert.fail("A nonexistent invitation must not be accepted.")
        } catch (failure: io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.","42501",failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("not your invitation"))
        }
    }

    @Test(timeout = 60_000) fun receiptSplitSchemaAndValidationAreAvailableWithoutSavingABill() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; split server was not checked.", user != null)
        val client = SupabaseClientProvider.client
        client.from("group_expense").select(columns = Columns.list("id,splitBill")) { limit(1) }
        client.from("transaction_record").select(columns = Columns.list("id,splitBill")) { limit(1) }
        try {
            client.postgrest.rpc("save_receipt_split", buildJsonObject {
                put("p_document", buildJsonObject { })
                put("p_wallet_id", kotlinx.serialization.json.JsonNull)
            })
            org.junit.Assert.fail("An empty receipt must never be saved.")
        } catch (failure: io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if unavailable.", "P0001", failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("Check the receipt"))
        }
    }

    @Test(timeout = 60_000) fun groupExitRpcRejectsInvalidTargetsWithoutChangingAnyGroup() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; group departure was not checked.", user != null)
        try {
            SupabaseClientProvider.client.postgrest.rpc("social_leave_group", buildJsonObject {
                put("target_group_id", 0)
            })
            org.junit.Assert.fail("An invalid group must be rejected.")
        } catch (failure: io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            assertEquals("Run supabase/expense_db.sql if the RPC is unavailable.", "P0001", failure.code)
            org.junit.Assert.assertTrue(failure.message.orEmpty().contains("Invalid group."))
        }
    }

    @Test(timeout = 60_000) fun anAcceptedFriendsPrivateRealtimeChannelCanConnect() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SupabaseClientProvider.initialize(context)
        val user = SupabaseAuthRepository.restoreAppUser(context)
        assumeTrue("No saved sign-in session; private connection was not checked.", user != null)
        val friend = ExpenseRepository.getInstance(context).getFriendsByUser(user!!.id).firstOrNull()
        assumeTrue("An accepted friend is needed for the private connection check.", friend != null)
        val client = SupabaseClientProvider.client
        val channel = client.channel(privateChatTopic(user.id, friend!!.id)) { isPrivate = true }
        try {
            // No track() and no broadcast(): check authorization without announcing presence or sending a message.
            withTimeout(20_000) { channel.subscribe(blockUntilSubscribed = true) }
            assertEquals(RealtimeChannel.Status.SUBSCRIBED, channel.status.value)
        } catch (_: Exception) {
            throw AssertionError("Private realtime connection is unavailable. Check Realtime service settings and the social SQL policies.")
        } finally {
            client.realtime.removeChannel(channel)
        }
    }
}
