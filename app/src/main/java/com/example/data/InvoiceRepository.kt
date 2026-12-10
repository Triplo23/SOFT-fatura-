package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class InvoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val workspaceRef
        get() = db.collection("workspaces").document(DEFAULT_WORKSPACE_ID)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Inicie sessão para aceder aos documentos.")
    }

    suspend fun ensureWorkspaceAndMember(
        userId: String,
        initialDisplayName: String,
        contact: String
    ): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID"
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Sessão de utilizador inconsistente." }

            db.runTransaction { tx ->
                val snap = tx.get(workspaceRef)
                if (!snap.exists()) {
                    tx.set(
                        workspaceRef,
                        mapOf(
                            "workspaceId" to DEFAULT_WORKSPACE_ID,
                            "companyName" to "SOFT TECH",
                            "createdBy" to uid,
                            "memberUids" to listOf(uid),
                            "lastSequence" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val existingMembers = (snap.get("memberUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()
                    if (uid !in existingMembers) {
                        tx.update(
                            workspaceRef,
                            mapOf(
                                "memberUids" to FieldValue.arrayUnion(uid),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()

            val memberRef = workspaceRef.collection("members").document(uid)
            docPath = memberRef.path
            val memberSnap = memberRef.get().await()
            if (!memberSnap.exists()) {
                val safeName = initialDisplayName.trim().ifBlank { "Operador" }.take(100)
                val safeContact = contact.trim().take(120)
                memberRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "contact" to safeContact,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveOperatorName(displayName: String, contact: String): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/members"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().take(100)
            require(safeName.isNotEmpty()) { "Indique o nome do operador que emite as faturas." }
            val safeContact = contact.trim().take(120)

            val memberRef = workspaceRef.collection("members").document(uid)
            docPath = memberRef.path
            val snap = memberRef.get().await()
            if (!snap.exists()) {
                memberRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "contact" to safeContact,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                memberRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "contact" to safeContact,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeWorkspace(userId: String): Flow<Workspace?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "workspaces/$DEFAULT_WORKSPACE_ID"
        emitAll(
            workspaceRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Workspace::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeMember(userId: String): Flow<WorkspaceMember?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "workspaces/$DEFAULT_WORKSPACE_ID/members/$userId"
        emitAll(
            workspaceRef.collection("members").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WorkspaceMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<BusinessProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "workspaces/$DEFAULT_WORKSPACE_ID/profile/business"
        emitAll(
            workspaceRef.collection("profile").document("business")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BusinessProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeClients(userId: String): Flow<List<Client>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "workspaces/$DEFAULT_WORKSPACE_ID/clients"
        emitAll(
            workspaceRef.collection("clients")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Client::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeDocuments(userId: String): Flow<List<ElectronicDocument>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "workspaces/$DEFAULT_WORKSPACE_ID/documents"
        emitAll(
            workspaceRef.collection("documents")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ElectronicDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.sequenceNumber }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun syncHistoricalMembers(
        workspaceMemberUids: List<String>,
        clients: List<Client>,
        documents: List<ElectronicDocument>
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (workspaceMemberUids.size <= 1 || uid !in workspaceMemberUids) return

        val targetMembers = workspaceMemberUids.take(50)
        clients.filter { !it.memberUids.containsAll(targetMembers) }.take(20).forEach { client ->
            if (client.id.isNotBlank()) {
                runCatching {
                    workspaceRef.collection("clients").document(client.id).update(
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(*targetMembers.toTypedArray()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
        documents.filter { !it.memberUids.containsAll(targetMembers) }.take(20).forEach { doc ->
            if (doc.id.isNotBlank()) {
                runCatching {
                    workspaceRef.collection("documents").document(doc.id).update(
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(*targetMembers.toTypedArray()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun saveProfile(profile: BusinessProfile): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/profile/business"
        return try {
            val uid = requireUserId()
            val companyName = profile.companyName.trim().take(120)
            require(companyName.length >= 2) { "O nome da empresa deve ter pelo menos 2 caracteres." }

            val docRef = workspaceRef.collection("profile").document("business")
            docPath = docRef.path

            val safeTaxRate = profile.defaultTaxRatePercent.coerceIn(0L, 100L)
            val safeCurrency = CurrencyOption.fromCode(profile.currencyCode).code
            val iban = profile.ibanNumber.trim().take(80)
            val payPayEnt = profile.payPayEntity.trim().take(40)
            val payPayRef = profile.payPayReference.trim().take(40)
            val unitelEnt = profile.unitelEntity.trim().take(40)
            val unitelRef = profile.unitelReference.trim().take(40)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val createPayload = mapOf(
                    "workspaceId" to DEFAULT_WORKSPACE_ID,
                    "updatedByUserId" to uid,
                    "companyName" to companyName,
                    "tagline" to profile.tagline.trim().take(160),
                    "taxId" to profile.taxId.trim().take(40),
                    "address" to profile.address.trim().take(250),
                    "phone" to profile.phone.trim().take(40),
                    "email" to profile.email.trim().take(120),
                    "website" to profile.website.trim().take(120),
                    "currencyCode" to safeCurrency,
                    "defaultTaxRatePercent" to safeTaxRate,
                    "defaultNotes" to profile.defaultNotes.trim().take(500),
                    "ibanNumber" to iban,
                    "payPayEntity" to payPayEnt,
                    "payPayReference" to payPayRef,
                    "unitelEntity" to unitelEnt,
                    "unitelReference" to unitelRef,
                    "showBrandLogo" to profile.showBrandLogo,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "updatedByUserId" to uid,
                    "companyName" to companyName,
                    "tagline" to profile.tagline.trim().take(160),
                    "taxId" to profile.taxId.trim().take(40),
                    "address" to profile.address.trim().take(250),
                    "phone" to profile.phone.trim().take(40),
                    "email" to profile.email.trim().take(120),
                    "website" to profile.website.trim().take(120),
                    "currencyCode" to safeCurrency,
                    "defaultTaxRatePercent" to safeTaxRate,
                    "defaultNotes" to profile.defaultNotes.trim().take(500),
                    "ibanNumber" to iban,
                    "payPayEntity" to payPayEnt,
                    "payPayReference" to payPayRef,
                    "unitelEntity" to unitelEnt,
                    "unitelReference" to unitelRef,
                    "showBrandLogo" to profile.showBrandLogo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClient(client: Client, workspaceMemberUids: List<String>): Result<String> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/clients"
        return try {
            val uid = requireUserId()
            val name = client.name.trim().take(120)
            require(name.isNotEmpty()) { "Indique o nome do cliente." }
            val mergedMembers = (workspaceMemberUids + client.memberUids + uid).distinct().take(50)

            val clientsCol = workspaceRef.collection("clients")
            if (client.id.isBlank()) {
                val docRef = clientsCol.document()
                docPath = docRef.path
                val payload = mapOf(
                    "workspaceId" to DEFAULT_WORKSPACE_ID,
                    "createdByUserId" to uid,
                    "memberUids" to mergedMembers,
                    "name" to name,
                    "taxId" to client.taxId.trim().take(40),
                    "email" to client.email.trim().take(120),
                    "phone" to client.phone.trim().take(40),
                    "address" to client.address.trim().take(250),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = clientsCol.document(client.id)
                docPath = docRef.path
                val updatePayload = mapOf(
                    "name" to name,
                    "taxId" to client.taxId.trim().take(40),
                    "email" to client.email.trim().take(120),
                    "phone" to client.phone.trim().take(40),
                    "address" to client.address.trim().take(250),
                    "memberUids" to mergedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
                Result.success(client.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/clients/$clientId"
        return try {
            requireUserId()
            require(clientId.isNotBlank()) { "Client ID required" }
            val docRef = workspaceRef.collection("clients").document(clientId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createDocumentAtomic(
        docType: DocType,
        status: DocStatus,
        paymentMethod: PaymentMethod,
        paymentDetails: String,
        currencyCode: String,
        issuedByName: String,
        issuer: BusinessProfile,
        clientId: String,
        clientName: String,
        clientTaxId: String,
        clientEmail: String,
        clientPhone: String,
        clientAddress: String,
        items: List<InvoiceLineItem>,
        totals: ComputedTotals,
        issuedDateIso: String,
        dueDateIso: String,
        notes: String
    ): Result<String> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/documents"
        return try {
            val uid = requireUserId()
            val safeClientName = clientName.trim().take(120)
            require(safeClientName.isNotEmpty()) { "Indique o nome do cliente." }
            require(items.isNotEmpty()) { "Adicione pelo menos um artigo ou serviço." }
            require(items.size <= 50) { "Máximo de 50 artigos por documento." }

            val safeOperatorName = issuedByName.trim().ifBlank { "Operador" }.take(100)
            val safeIssuerName = issuer.companyName.trim().ifBlank { "SOFT TECH" }.take(120)
            val year = Calendar.getInstance().get(Calendar.YEAR)

            val createdDocId = db.runTransaction { tx ->
                val wsSnap = tx.get(workspaceRef)
                val currentSeq = wsSnap.getLong("lastSequence") ?: 0L
                val existingMembers = (wsSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val memberUids = (existingMembers + uid).distinct().take(50)

                val nextSeq = (currentSeq + 1L).coerceIn(1L, 9999999L)
                val formattedSeq = nextSeq.toString().padStart(4, '0')
                val docNumber = "${docType.prefix} $year/$formattedSeq"
                val docId = "seq_$nextSeq"
                val docRef = workspaceRef.collection("documents").document(docId)
                docPath = docRef.path

                val (hash, verificationCode) = InvoiceCalculator.generateIntegrityStamp(
                    docNumber = docNumber,
                    docType = docType,
                    issuerName = safeIssuerName,
                    issuerTaxId = issuer.taxId.trim(),
                    issuedByName = safeOperatorName,
                    clientName = safeClientName,
                    totalCents = totals.totalCents,
                    issuedDateIso = issuedDateIso.trim()
                )

                if (!wsSnap.exists()) {
                    tx.set(
                        workspaceRef,
                        mapOf(
                            "workspaceId" to DEFAULT_WORKSPACE_ID,
                            "companyName" to safeIssuerName,
                            "createdBy" to uid,
                            "memberUids" to memberUids,
                            "lastSequence" to nextSeq,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        workspaceRef,
                        mapOf(
                            "lastSequence" to nextSeq,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val payload = mapOf(
                    "workspaceId" to DEFAULT_WORKSPACE_ID,
                    "memberUids" to memberUids,
                    "issuedByUserId" to uid,
                    "issuedByName" to safeOperatorName,
                    "docType" to docType.name,
                    "docNumber" to docNumber,
                    "sequenceNumber" to nextSeq,
                    "status" to status.name,
                    "paymentMethod" to paymentMethod.name,
                    "paymentDetails" to paymentDetails.trim().take(400),
                    "currencyCode" to CurrencyOption.fromCode(currencyCode).code,
                    "issuerName" to safeIssuerName,
                    "issuerTagline" to issuer.tagline.trim().take(160),
                    "issuerTaxId" to issuer.taxId.trim().take(40),
                    "issuerAddress" to issuer.address.trim().take(250),
                    "issuerPhone" to issuer.phone.trim().take(40),
                    "issuerEmail" to issuer.email.trim().take(120),
                    "clientId" to clientId.trim().take(128),
                    "clientName" to safeClientName,
                    "clientTaxId" to clientTaxId.trim().take(40),
                    "clientEmail" to clientEmail.trim().take(120),
                    "clientPhone" to clientPhone.trim().take(40),
                    "clientAddress" to clientAddress.trim().take(250),
                    "items" to totals.normalizedItems.take(50).map { it.toMap() },
                    "subtotalCents" to totals.subtotalCents.coerceAtLeast(0L),
                    "discountCents" to totals.discountCents.coerceAtLeast(0L),
                    "taxCents" to totals.taxCents.coerceAtLeast(0L),
                    "totalCents" to totals.totalCents.coerceAtLeast(0L),
                    "issuedDateIso" to issuedDateIso.trim().take(20),
                    "dueDateIso" to dueDateIso.trim().take(20),
                    "notes" to notes.trim().take(500),
                    "integrityHash" to hash,
                    "verificationCode" to verificationCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(docRef, payload)
                docId
            }.await()

            Result.success(createdDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentStatus(
        documentId: String,
        newStatus: DocStatus,
        paymentMethod: PaymentMethod,
        paymentDetails: String,
        notes: String
    ): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/documents/$documentId"
        return try {
            requireUserId()
            require(documentId.isNotBlank()) { "Document ID required" }
            val docRef = workspaceRef.collection("documents").document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "paymentMethod" to paymentMethod.name,
                    "paymentDetails" to paymentDetails.trim().take(400),
                    "notes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(documentId: String): Result<Unit> {
        var docPath = "workspaces/$DEFAULT_WORKSPACE_ID/documents/$documentId"
        return try {
            requireUserId()
            require(documentId.isNotBlank()) { "Document ID required" }
            val docRef = workspaceRef.collection("documents").document(documentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfSignedIn(
        error: Throwable,
        operationType: OperationType,
        path: String,
        userId: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
