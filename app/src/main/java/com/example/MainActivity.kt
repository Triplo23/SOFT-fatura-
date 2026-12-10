package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BusinessProfile
import com.example.data.Client
import com.example.data.DocStatus
import com.example.data.DocType
import com.example.data.InvoiceRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.CreateDocumentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.theme.SoftFaturaTheme
import com.example.ui.viewmodel.InvoiceViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_CLIENTS = "clients"
private const val ROUTE_COMPANY = "company"
private const val ROUTE_CREATE = "create"
private const val ROUTE_DETAIL = "detail/{docId}"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoftFaturaTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val initialOperatorName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.phoneNumber?.takeIf { it.isNotBlank() }?.let { "Operador ${it.takeLast(4)}" }
            ?: "Operador"
        val initialOperatorContact = user.email?.takeIf { it.isNotBlank() }
            ?: user.phoneNumber.orEmpty()
        key(uid) {
            AuthenticatedAppShell(
                currentUserId = uid,
                initialOperatorName = initialOperatorName,
                initialOperatorContact = initialOperatorContact,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    initialOperatorName: String,
    initialOperatorContact: String,
    onSignOut: () -> Unit
) {
    val viewModel: InvoiceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                InvoiceViewModel(
                    repository = InvoiceRepository(db),
                    currentUserId = currentUserId,
                    initialOperatorName = initialOperatorName,
                    initialOperatorContact = initialOperatorContact
                )
            }
        }
    )

    val memberState by viewModel.memberState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val activeOperatorName = (memberState as? UiState.Success)?.data?.displayName
        ?.takeIf { it.isNotBlank() }
        ?: initialOperatorName

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingDocType by remember { mutableStateOf(DocType.FATURA) }
    var pendingClient by remember { mutableStateOf<Client?>(null) }

    val topDestinations = remember {
        listOf(
            TopDestination(
                route = ROUTE_DASHBOARD,
                labelRes = R.string.nav_documents,
                selectedIcon = Icons.Filled.Description,
                unselectedIcon = Icons.Outlined.Description,
                testTag = "nav_documents"
            ),
            TopDestination(
                route = ROUTE_CLIENTS,
                labelRes = R.string.nav_clients,
                selectedIcon = Icons.Filled.People,
                unselectedIcon = Icons.Outlined.People,
                testTag = "nav_clients"
            ),
            TopDestination(
                route = ROUTE_COMPANY,
                labelRes = R.string.nav_company,
                selectedIcon = Icons.Filled.Business,
                unselectedIcon = Icons.Outlined.Business,
                testTag = "nav_company"
            )
        )
    }

    val isTopLevelRoute = currentRoute in listOf(ROUTE_DASHBOARD, ROUTE_CLIENTS, ROUTE_COMPANY)

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == ROUTE_DASHBOARD) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            pendingDocType = DocType.FATURA
                            pendingClient = null
                            navController.navigate(ROUTE_CREATE)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null
                            )
                        },
                        text = { Text(stringResource(id = R.string.new_document_fab)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("new_document_fab")
                    )
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(id = dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(id = dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useNavRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(id = dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(id = dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                documentsState = documentsState,
                                operatorName = activeOperatorName,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onFilterChange = viewModel::updateFilter,
                                onOpenDocument = { docId ->
                                    navController.navigate("detail/$docId")
                                },
                                onCreateNew = { docType ->
                                    pendingDocType = docType
                                    pendingClient = null
                                    navController.navigate(ROUTE_CREATE)
                                }
                            )
                        }

                        composable(ROUTE_CLIENTS) {
                            val profile = (profileState as? UiState.Success)?.data
                                ?: BusinessProfile(updatedByUserId = currentUserId)
                            ClientsScreen(
                                clientsState = clientsState,
                                documentsState = documentsState,
                                defaultCurrencyCode = profile.currencyCode,
                                currentUserId = currentUserId,
                                isSaving = isSaving,
                                onSaveClient = { client ->
                                    viewModel.saveClient(client) { res ->
                                        res.onSuccess { showMessage("Cliente guardado.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao guardar cliente.") }
                                    }
                                },
                                onDeleteClient = { clientId ->
                                    viewModel.deleteClient(clientId) { res ->
                                        res.onSuccess { showMessage("Cliente eliminado.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao eliminar cliente.") }
                                    }
                                },
                                onCreateInvoiceForClient = { client ->
                                    pendingDocType = DocType.FATURA
                                    pendingClient = client
                                    navController.navigate(ROUTE_CREATE)
                                }
                            )
                        }

                        composable(ROUTE_COMPANY) {
                            BusinessProfileScreen(
                                profileState = profileState,
                                memberState = memberState,
                                isSaving = isSaving,
                                onSaveProfile = { updated ->
                                    viewModel.saveProfile(updated) { res ->
                                        res.onSuccess { showMessage("Dados da empresa guardados.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao guardar perfil.") }
                                    }
                                },
                                onSaveOperatorName = { name, contact ->
                                    viewModel.saveOperatorName(name, contact) { res ->
                                        res.onSuccess { showMessage("Nome do operador atualizado.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao guardar operador.") }
                                    }
                                },
                                onSignOut = onSignOut
                            )
                        }

                        composable(ROUTE_CREATE) {
                            val profile = (profileState as? UiState.Success)?.data
                                ?: BusinessProfile(updatedByUserId = currentUserId)
                            val clients = (clientsState as? UiState.Success)?.data.orEmpty()
                            CreateDocumentScreen(
                                initialDocType = pendingDocType,
                                initialClient = pendingClient,
                                profile = profile,
                                operatorDisplayName = activeOperatorName,
                                savedClients = clients,
                                nextDocNumberProvider = { t -> viewModel.nextSequenceAndNumber(t).second },
                                todayIso = viewModel.todayIso(),
                                defaultDueDateIso = viewModel.defaultDueDateIso(),
                                isSaving = isSaving,
                                onBack = { navController.popBackStack() },
                                onIssueDocument = { type, method, includeAllChannels, markPaid, currCode, operatorName, cId, cName, cNif, cMail, cPhone, cAddr, saveCli, items, issuedIso, dueIso, notes ->
                                    viewModel.issueDocument(
                                        docType = type,
                                        paymentMethod = method,
                                        includeAllPaymentChannels = includeAllChannels,
                                        markPaidImmediately = markPaid,
                                        currencyCode = currCode,
                                        issuedByName = operatorName,
                                        issuer = profile,
                                        clientId = cId,
                                        clientName = cName,
                                        clientTaxId = cNif,
                                        clientEmail = cMail,
                                        clientPhone = cPhone,
                                        clientAddress = cAddr,
                                        saveClientForReuse = saveCli,
                                        items = items,
                                        issuedDateIso = issuedIso,
                                        dueDateIso = dueIso,
                                        notes = notes
                                    ) { result ->
                                        result.onSuccess { newDocId ->
                                            showMessage("Documento emitido com sucesso!")
                                            navController.navigate("detail/$newDocId") {
                                                popUpTo(ROUTE_CREATE) { inclusive = true }
                                            }
                                        }.onFailure { err ->
                                            showMessage(err.localizedMessage ?: "Falha ao emitir documento.")
                                        }
                                    }
                                }
                            )
                        }

                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("docId") { type = NavType.StringType })
                        ) { entry ->
                            val docId = entry.arguments?.getString("docId") ?: ""
                            val documents = (documentsState as? UiState.Success)?.data.orEmpty()
                            val doc = documents.firstOrNull { it.id == docId }
                            val profile = (profileState as? UiState.Success)?.data
                                ?: BusinessProfile(updatedByUserId = currentUserId)
                            DocumentDetailScreen(
                                document = doc,
                                profile = profile,
                                isSaving = isSaving,
                                onBack = { navController.popBackStack() },
                                onMarkPaid = { target ->
                                    viewModel.updateDocumentStatus(
                                        documentId = target.id,
                                        newStatus = DocStatus.PAGO,
                                        paymentMethod = target.paymentMethodEnum,
                                        paymentDetails = target.paymentDetails,
                                        notes = target.notes
                                    ) { res ->
                                        res.onSuccess { showMessage("Documento marcado como Pago.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao atualizar estado.") }
                                    }
                                },
                                onVoidDocument = { target ->
                                    viewModel.updateDocumentStatus(
                                        documentId = target.id,
                                        newStatus = DocStatus.ANULADO,
                                        paymentMethod = target.paymentMethodEnum,
                                        paymentDetails = target.paymentDetails,
                                        notes = target.notes
                                    ) { res ->
                                        res.onSuccess { showMessage("Documento anulado.") }
                                            .onFailure { showMessage(it.localizedMessage ?: "Erro ao anular documento.") }
                                    }
                                },
                                onDeleteDocument = { target ->
                                    viewModel.deleteDocument(target.id) { res ->
                                        res.onSuccess {
                                            showMessage("Documento eliminado.")
                                            navController.popBackStack()
                                        }.onFailure {
                                            showMessage(it.localizedMessage ?: "Erro ao eliminar documento.")
                                        }
                                    }
                                },
                                onShowMessage = ::showMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
