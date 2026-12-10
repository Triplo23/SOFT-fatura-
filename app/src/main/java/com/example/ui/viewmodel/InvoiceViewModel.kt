package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BusinessProfile
import com.example.data.Client
import com.example.data.DocStatus
import com.example.data.DocType
import com.example.data.ElectronicDocument
import com.example.data.InvoiceCalculator
import com.example.data.InvoiceLineItem
import com.example.data.InvoiceRepository
import com.example.data.PaymentMethod
import com.example.data.Workspace
import com.example.data.WorkspaceMember
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DocumentFilter(val labelPt: String) {
    TODOS("Todos"),
    FATURAS("Faturas"),
    FATURA_RECIBO("Fatura-Recibo"),
    RECIBOS("Recibos"),
    PENDENTES("Pendentes"),
    PAGOS("Pagos"),
    ANULADOS("Anulados")
}

class InvoiceViewModel(
    private val repository: InvoiceRepository,
    private val currentUserId: String,
    initialOperatorName: String,
    initialOperatorContact: String
) : ViewModel() {

    private val _workspaceReady = MutableStateFlow(false)
    val workspaceReady: StateFlow<Boolean> = _workspaceReady.asStateFlow()

    private val _membershipError = MutableStateFlow<String?>(null)
    val membershipError: StateFlow<String?> = _membershipError.asStateFlow()

    val workspaceState: StateFlow<UiState<Workspace>> = repository.observeWorkspace(currentUserId)
        .map<Workspace?, UiState<Workspace>> { ws ->
            UiState.Success(ws ?: Workspace(createdBy = currentUserId, memberUids = listOf(currentUserId)))
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing workspace", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar sequência partilhada."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val memberState: StateFlow<UiState<WorkspaceMember>> = repository.observeMember(currentUserId)
        .map<WorkspaceMember?, UiState<WorkspaceMember>> { member ->
            UiState.Success(
                member ?: WorkspaceMember(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = initialOperatorName.ifBlank { "Operador" },
                    contact = initialOperatorContact
                )
            )
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing member profile", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar perfil do operador."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val profileState: StateFlow<UiState<BusinessProfile>> = repository.observeProfile(currentUserId)
        .map<BusinessProfile?, UiState<BusinessProfile>> { profile ->
            UiState.Success(profile ?: BusinessProfile(updatedByUserId = currentUserId))
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing business profile", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar perfil da empresa."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val clientsState: StateFlow<UiState<List<Client>>> = repository.observeClients(currentUserId)
        .map<List<Client>, UiState<List<Client>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing clients", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar clientes."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val documentsState: StateFlow<UiState<List<ElectronicDocument>>> = repository.observeDocuments(currentUserId)
        .map<List<ElectronicDocument>, UiState<List<ElectronicDocument>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing documents", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar documentos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(DocumentFilter.TODOS)
    val selectedFilter: StateFlow<DocumentFilter> = _selectedFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        ensureWorkspaceMembership(initialOperatorName, initialOperatorContact)
        viewModelScope.launch {
            combine(workspaceState, clientsState, documentsState) { ws, cl, docs ->
                Triple(
                    (ws as? UiState.Success)?.data?.memberUids.orEmpty(),
                    (cl as? UiState.Success)?.data.orEmpty(),
                    (docs as? UiState.Success)?.data.orEmpty()
                )
            }.collectLatest { (members, clients, documents) ->
                if (members.size > 1 && currentUserId in members) {
                    repository.syncHistoricalMembers(members, clients, documents)
                }
            }
        }
    }

    fun ensureWorkspaceMembership(displayName: String, contact: String) {
        viewModelScope.launch {
            _membershipError.value = null
            val res = repository.ensureWorkspaceAndMember(currentUserId, displayName, contact)
            res.onSuccess {
                _workspaceReady.value = true
            }.onFailure { err ->
                _membershipError.value = err.localizedMessage ?: "Erro ao associar conta ao espaço da empresa."
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: DocumentFilter) {
        _selectedFilter.value = filter
    }

    fun nextSequenceAndNumber(docType: DocType): Pair<Long, String> {
        val wsSeq = (workspaceState.value as? UiState.Success)?.data?.lastSequence ?: 0L
        val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val maxDocSeq = docs.maxOfOrNull { it.sequenceNumber } ?: 0L
        val nextSeq = maxOf(wsSeq, maxDocSeq) + 1L
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val formattedSeq = nextSeq.toString().padStart(4, '0')
        return nextSeq to "${docType.prefix} $year/$formattedSeq"
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun defaultDueDateIso(daysAhead: Int = 15): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, daysAhead)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun issueDocument(
        docType: DocType,
        paymentMethod: PaymentMethod,
        includeAllPaymentChannels: Boolean,
        markPaidImmediately: Boolean,
        currencyCode: String,
        issuedByName: String,
        issuer: BusinessProfile,
        clientId: String,
        clientName: String,
        clientTaxId: String,
        clientEmail: String,
        clientPhone: String,
        clientAddress: String,
        saveClientForReuse: Boolean,
        items: List<InvoiceLineItem>,
        issuedDateIso: String,
        dueDateIso: String,
        notes: String,
        onResult: (Result<String>) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val safeOperatorName = issuedByName.trim().ifBlank { "Operador" }.take(100)
                val memberMembers = (workspaceState.value as? UiState.Success)?.data?.memberUids
                    ?: listOf(currentUserId)

                val currentMember = (memberState.value as? UiState.Success)?.data
                if (currentMember == null || currentMember.displayName != safeOperatorName) {
                    repository.saveOperatorName(
                        displayName = safeOperatorName,
                        contact = currentMember?.contact.orEmpty()
                    )
                }

                var resolvedClientId = clientId
                if (saveClientForReuse && clientId.isBlank() && clientName.trim().isNotEmpty()) {
                    val savedClientRes = repository.saveClient(
                        client = Client(
                            createdByUserId = currentUserId,
                            name = clientName.trim(),
                            taxId = clientTaxId.trim(),
                            email = clientEmail.trim(),
                            phone = clientPhone.trim(),
                            address = clientAddress.trim()
                        ),
                        workspaceMemberUids = memberMembers
                    )
                    savedClientRes.onSuccess { resolvedClientId = it }
                }

                val totals = InvoiceCalculator.computeTotals(items)
                val status = when {
                    docType == DocType.RECIBO || docType == DocType.FATURA_RECIBO -> DocStatus.PAGO
                    markPaidImmediately -> DocStatus.PAGO
                    else -> DocStatus.PENDENTE
                }
                val paymentDetails = InvoiceCalculator.resolvePaymentDetails(
                    method = paymentMethod,
                    profile = issuer,
                    includeAllAngolanChannels = includeAllPaymentChannels
                )

                val res = repository.createDocumentAtomic(
                    docType = docType,
                    status = status,
                    paymentMethod = paymentMethod,
                    paymentDetails = paymentDetails,
                    currencyCode = currencyCode,
                    issuedByName = safeOperatorName,
                    issuer = issuer,
                    clientId = resolvedClientId,
                    clientName = clientName,
                    clientTaxId = clientTaxId,
                    clientEmail = clientEmail,
                    clientPhone = clientPhone,
                    clientAddress = clientAddress,
                    items = items,
                    totals = totals,
                    issuedDateIso = issuedDateIso,
                    dueDateIso = dueDateIso,
                    notes = notes
                )
                onResult(res)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateDocumentStatus(
        documentId: String,
        newStatus: DocStatus,
        paymentMethod: PaymentMethod,
        paymentDetails: String,
        notes: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                onResult(
                    repository.updateDocumentStatus(
                        documentId = documentId,
                        newStatus = newStatus,
                        paymentMethod = paymentMethod,
                        paymentDetails = paymentDetails,
                        notes = notes
                    )
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteDocument(documentId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                onResult(repository.deleteDocument(documentId))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveClient(client: Client, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val memberUids = (workspaceState.value as? UiState.Success)?.data?.memberUids
                    ?: listOf(currentUserId)
                onResult(repository.saveClient(client, memberUids))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteClient(clientId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                onResult(repository.deleteClient(clientId))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveProfile(profile: BusinessProfile, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                onResult(repository.saveProfile(profile))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveOperatorName(displayName: String, contact: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                onResult(repository.saveOperatorName(displayName, contact))
            } finally {
                _isSaving.value = false
            }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "InvoiceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
