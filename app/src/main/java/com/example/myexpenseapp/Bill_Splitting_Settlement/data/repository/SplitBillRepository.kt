package com.example.myexpenseapp.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.remote.CloudMediaRepository
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.upload
import io.github.jan.supabase.storage.downloadAuthenticatedTo
import io.ktor.http.ContentType
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** Store the IDs created when saving a split. */
@Serializable
internal data class SplitSaveResult(val groupExpenseId: Long? = null, val transactionId: Long? = null)

internal class SplitBillRepository(private val context: Context) : SplitInvitationService, SplitSessionService {
    private val client get() = SupabaseClientProvider.client
    private var allocationReady=false
    private suspend fun requireAllocationPolicy(document: SplitBillDocument) {
        if(document.allocationMode==SplitAllocationMode.DEFAULT || allocationReady)return
        try {
            check(client.postgrest.rpc("split_allocation_policy").decodeAs<String>()=="default_equal_percentage_v1")
            allocationReady=true
        } catch(cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
        catch(failure: Exception) {throw IllegalStateException(com.example.myexpenseapp.data.preferences.AppSettings.tr(
            "Split modes need a service update before they can be shared.",
            "平均与百分比分账需要先更新服务，才能共享或保存。"),failure)}
    }

    /** Save the split and its receipt photos. */
    suspend fun save(document: SplitBillDocument, wallet: Wallet?, photos: List<File>, originals: List<File?>): SplitSaveResult =
        withContext(Dispatchers.IO) {
            requireAllocationPolicy(document)
            require(document.validationError() == null) { document.validationError().orEmpty() }
            require(photos.size <= 20 && (originals.isEmpty() || originals.size == photos.size))
            require(photos.isNotEmpty() || receiptWebLink(document.receipt.sourceUrl.orEmpty()) != null) { "Add a receipt photo before saving." }
            val paths = photos.mapIndexed { index, file -> upload(document, "page-${index + 1}", file) }
            val originalPaths = originals.mapIndexed { index, file -> file?.let { upload(document, "original-${index + 1}", it) }.orEmpty() }
            val ready = document.copy(receipt = document.receipt.copy(
                id = document.id, pages = paths, originalPages = originalPaths,
                walletId = if(document.groupId==null)wallet?.id else null, wallet = if(document.groupId==null)wallet?.name else null
            ))
            client.postgrest.rpc("save_receipt_split", buildJsonObject {
                put("p_document", ready.toJson())
                put("p_wallet_id", wallet?.id?.let(::JsonPrimitive) ?: JsonNull)
            }).decodeAs<SplitSaveResult>()
        }

    /** Load the user's shared split sessions. */
    override suspend fun sessions(): List<SplitSessionListing> =
        client.postgrest.rpc("split_session_list").decodeList<SplitSessionListing>()

    /** Prepare the receipt and people for sharing. */
    override suspend fun prepare(document: SplitBillDocument, photos: List<String>, originals: List<String?>): SplitBillDocument =
        withContext(Dispatchers.IO) {
            document.receipt.requireSplitTimestamp()
            if (document.receipt.pages.isNotEmpty()) return@withContext document
            val pages = photos.mapIndexed { index, path -> upload(document, "page-${index + 1}", File(path)) }
            val sourcePages = originals.mapIndexed { index, path ->
                path?.let { upload(document, "original-${index + 1}", File(it)) }.orEmpty()
            }
            document.copy(receipt = document.receipt.copy(pages = pages, originalPages = sourcePages))
        }

    /** Load wallets available for split payments. */
    override suspend fun paymentWallets(userId: Long): List<Wallet> =
        ExpenseRepository.getInstance(context).getWalletsByUser(userId)

    /** Publish the split for other people to join. */
    override suspend fun publish(document: SplitBillDocument, revision: Long?): SplitSession {
        document.receipt.requireSplitTimestamp()
        requireAllocationPolicy(document)
        return client.postgrest.rpc("split_session_publish", buildJsonObject {
            put("p_document", document.toJson())
            put("p_revision", revision?.let(::JsonPrimitive) ?: JsonNull)
        }).decodeAs<SplitSession>()
    }

    /** Load the latest shared split session. */
    override suspend fun read(key: SplitSessionKey): SplitSession =
        client.postgrest.rpc("split_session_read", buildJsonObject {
            put("p_owner_id", key.ownerId); put("p_bill_id", key.billId)
        }).decodeAs<SplitSession>()

    /** Join the selected split session. */
    override suspend fun join(key: SplitSessionKey): SplitSession =
        client.postgrest.rpc("split_session_join", buildJsonObject {
            put("p_owner_id", key.ownerId); put("p_bill_id", key.billId)
        }).decodeAs<SplitSession>()

    /** Update an item assignment in the shared split. */
    override suspend fun assign(key: SplitSessionKey, item: Int, person: String, undo: Boolean, requestId: String): SplitSession =
        client.postgrest.rpc("split_session_assign", buildJsonObject {
            put("p_owner_id", key.ownerId); put("p_bill_id", key.billId); put("p_item", item)
            put("p_person", person); put("p_undo", undo); put("p_request", requestId)
        }).decodeAs<SplitSession>()

    /** Update one person's share percentage. */
    override suspend fun setPercentage(key: SplitSessionKey, person: String, basisPoints: Int, requestId: String): SplitSession =
        client.postgrest.rpc("split_session_set_percentage",buildJsonObject {
            put("p_owner_id",key.ownerId);put("p_bill_id",key.billId);put("p_person",person)
            put("p_basis_points",basisPoints);put("p_request",requestId)
        }).decodeAs<SplitSession>()

    /** Choose who will pay another person's share. */
    override suspend fun coverShare(session: SplitSession, personId: String): SplitSession =
        client.postgrest.rpc("split_session_cover_share", buildJsonObject {
            put("p_owner_id", session.ownerId)
            put("p_bill_id", session.billId)
            put("p_person", personId)
            put("p_basis", session.document.cardPaymentBasis())
        }).decodeAs<SplitSession>()

    /** Save the confirmed shared split. */
    override suspend fun saveSession(session: SplitSession, walletId: Long?): SplitSession {
        requireAllocationPolicy(session.document)
        session.document.receipt.requireSplitTimestamp()
        return client.postgrest.rpc("split_session_save", buildJsonObject {
            put("p_bill_id", session.billId); put("p_revision", session.revision); put("p_wallet_id", walletId?.let(::JsonPrimitive) ?: JsonNull)
        }).decodeAs<SplitSession>()
    }

    /** Confirm the wallet used for this split. */
    override suspend fun confirmCard(session: SplitSession, walletId: Long?, confirmed: Boolean): SplitSession =
        client.postgrest.rpc("split_session_confirm_card", buildJsonObject {
            put("p_owner_id",session.ownerId);put("p_bill_id",session.billId)
            put("p_wallet_id",walletId?.let(::JsonPrimitive) ?: JsonNull);put("p_confirmed",confirmed)
            put("p_basis",session.document.cardPaymentBasis())
        }).decodeAs<SplitSession>()

    /** Leave the current split session. */
    override suspend fun leave(key: SplitSessionKey) {
        client.postgrest.rpc("split_session_leave",buildJsonObject {put("p_owner_id",key.ownerId);put("p_bill_id",key.billId)})
    }

    /** Hide this split from the user's recent list. */
    override suspend fun hideSession(key: SplitSessionKey) {
        client.postgrest.rpc("split_session_hide", buildJsonObject {
            put("p_owner_id", key.ownerId); put("p_bill_id", key.billId)
        })
    }

    /** Update the user's presence in the conversation. */
    override suspend fun presence(key: SplitSessionKey, clientId: String, active: Boolean) {
        client.postgrest.rpc("split_session_presence",buildJsonObject {
            put("p_owner_id",key.ownerId);put("p_bill_id",key.billId);put("p_client_id",clientId);put("p_active",active)
        })
    }

    /** End the current split session. */
    override suspend fun closeSession(billId: String) {
        client.postgrest.rpc("split_session_close", buildJsonObject { put("p_bill_id", billId) })
    }

    private suspend fun upload(document: SplitBillDocument, label: String, file: File): String {
        require(file.isFile && file.length() in 1..(50L * 1024 * 1024)) { "A receipt photo is missing or too large. Import it again." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "This receipt photo is damaged." }
        val mime = bounds.outMimeType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
        val extension = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16384)
            while (true) { val count = input.read(buffer); if (count < 0) break; hash.update(buffer, 0, count) }
        }
        val digest = hash.digest().take(12).joinToString("") { "%02x".format(it) }
        val path = "receipt/${document.receipt.userId}/${document.id}-$label-$digest.$extension"
        // The content hash keeps retries stable without replacing a different version of a photo.
        client.storage.from(CloudMediaRepository.BUCKET).upload(path, file) { upsert = true; contentType = ContentType.parse(mime) }
        return path
    }

    /** Download or read the receipt photo. */
    suspend fun photo(path: String): File = withContext(Dispatchers.IO) {
        require(Regex("^receipt/[1-9][0-9]*/[a-zA-Z0-9-]+\\.(jpg|png|webp|gif)$").matches(path)) { "Invalid receipt photo." }
        val cache = File(context.cacheDir, "split-photos").apply { mkdirs() }
        val name = MessageDigest.getInstance("SHA-256").digest(path.toByteArray()).joinToString("") { "%02x".format(it) }
        val target = File(cache, name)
        if (!target.isFile) {
            val partial = File.createTempFile("split-download-", ".tmp", cache)
            try {
                client.storage.from(CloudMediaRepository.BUCKET).downloadAuthenticatedTo(path, partial)
                check(partial.renameTo(target) || partial.copyTo(target, overwrite = true).isFile)
            } finally { partial.delete() }
        }
        target
    }

    /** Update a group member's payment confirmation. */
    suspend fun confirmGroupPayment(expenseId: Long, confirmed: Boolean, walletId: Long? = null) {
        client.postgrest.rpc(if (walletId == null) "split_confirm_group_payment" else "split_confirm_group_payment_v2", buildJsonObject {
            put("p_expense_id", expenseId); put("p_confirmed", confirmed)
            if (walletId != null) put("p_wallet_id", walletId)
        })
    }

    /** Load invitations for this split bill. */
    override suspend fun invitations(billId: String): List<SplitBillInvitation> =
        client.postgrest.rpc("split_bill_invitations", buildJsonObject { put("p_bill_id", billId) }).decodeList<SplitBillInvitation>()

    /** Invite a person to the split bill. */
    override suspend fun invite(billId: String, friendId: Long, title: String) {
        client.postgrest.rpc("split_invite_friend", buildJsonObject {
            put("p_bill_id", billId); put("p_friend_id", friendId); put("p_title", title)
        })
    }

    /** Remove one split bill invitation. */
    override suspend fun removeInvitation(billId: String, friendId: Long) {
        client.postgrest.rpc("split_cancel_invitation", buildJsonObject {
            put("p_bill_id", billId); put("p_friend_id", friendId)
        })
    }

    /** Cancel the bill's outstanding invitations. */
    override suspend fun cancelInvitations(billId: String) {
        client.postgrest.rpc("split_cancel_invitation", buildJsonObject {
            put("p_bill_id", billId); put("p_friend_id", JsonNull)
        })
    }

    /** Send a reminder about this split bill. */
    override suspend fun remind(billId: String, userId: Long, title: String, groupId: Long?) {
        client.postgrest.rpc("split_remind_person", buildJsonObject {
            put("p_bill_id", billId); put("p_user_id", userId); put("p_title", title)
            put("p_group_id", groupId?.let(::JsonPrimitive) ?: JsonNull)
        })
    }

    /** Accept or decline a split bill invitation. */
    suspend fun respondInvitation(notificationId: Long, accept: Boolean): String =
        client.postgrest.rpc("split_respond_invitation", buildJsonObject {
            put("p_notification_id", notificationId); put("p_accept", accept)
        }).decodeAs<String>()

    /** Dismiss the selected notification. */
    suspend fun dismissNotification(notificationId: Long) {
        client.postgrest.rpc("split_dismiss_notification", buildJsonObject { put("p_notification_id", notificationId) })
    }

    /** Load a custom bill shared with the user. */
    suspend fun sharedCustomBill(documentId: String, ownerId: Long): SplitBillDocument =
        client.postgrest.rpc("split_custom_bill", buildJsonObject {
            put("p_bill_id", documentId); put("p_owner_id", ownerId)
        }).decodeAs<SplitBillDocument>()

    /** Update a person's payment confirmation. */
    suspend fun confirmCustomPayment(documentId: String, ownerId: Long, personId: String, confirmed: Boolean, walletId: Long? = null) {
        client.postgrest.rpc(if (walletId == null) "split_confirm_custom_payment_v2" else "split_confirm_custom_payment_v3", buildJsonObject {
            put("p_document_id", documentId); put("p_owner_id", ownerId)
            put("p_person_id", personId); put("p_confirmed", confirmed)
            if (walletId != null) put("p_wallet_id", walletId)
        })
    }
}
