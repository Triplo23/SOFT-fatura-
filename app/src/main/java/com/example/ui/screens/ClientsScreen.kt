package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Client
import com.example.data.DocStatus
import com.example.data.ElectronicDocument
import com.example.data.InvoiceCalculator
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState

@Composable
fun ClientsScreen(
    clientsState: UiState<List<Client>>,
    documentsState: UiState<List<ElectronicDocument>>,
    defaultCurrencyCode: String,
    currentUserId: String,
    isSaving: Boolean,
    onSaveClient: (Client) -> Unit,
    onDeleteClient: (String) -> Unit,
    onCreateInvoiceForClient: (Client) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var editingClient by remember { mutableStateOf<Client?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var deletingClient by remember { mutableStateOf<Client?>(null) }

    if (showEditorDialog) {
        ClientEditorDialog(
            initialClient = editingClient,
            currentUserId = currentUserId,
            isSaving = isSaving,
            onDismiss = { showEditorDialog = false },
            onSave = { client ->
                onSaveClient(client)
                showEditorDialog = false
            }
        )
    }

    deletingClient?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingClient = null },
            title = { Text("Eliminar cliente?") },
            text = {
                Text("Pretende remover «${target.name}» da sua carteira de clientes? As faturas já emitidas mantêm os dados guardados.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClient(target.id)
                        deletingClient = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingClient = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val clients = (clientsState as? UiState.Success)?.data.orEmpty()
    val documents = (documentsState as? UiState.Success)?.data.orEmpty()

    val statsByClientId = remember(documents) {
        documents
            .filter { it.statusEnum != DocStatus.ANULADO }
            .groupBy { it.clientId.ifBlank { it.clientName.lowercase() } }
            .mapValues { (_, docs) ->
                docs.size to docs.sumOf { it.totalCents }
            }
    }

    val filtered = remember(clients, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) clients
        else clients.filter {
            it.name.lowercase().contains(q) ||
                it.taxId.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Carteira de Clientes",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Nomes, NIF, morada e contactos para preenchimento automático",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            editingClient = null
                            showEditorDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_client_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Novo")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Procurar por nome, NIF, morada ou contacto...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clients_search_input")
                )
            }

            when (clientsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        EmptyStatePanel(
                            title = "Erro ao carregar clientes",
                            subtitle = clientsState.message,
                            icon = Icons.Filled.People
                        )
                    }
                }

                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = if (clients.isEmpty()) "Sem clientes registados" else "Nenhum cliente encontrado",
                                subtitle = if (clients.isEmpty()) {
                                    "Guarde os dados dos seus clientes (NIF, morada, telefone e email) para preenchimento automático nas próximas faturas."
                                } else {
                                    "Tente procurar por outro nome, NIF ou contacto."
                                },
                                icon = Icons.Filled.People
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { client ->
                            val stats = statsByClientId[client.id] ?: statsByClientId[client.name.lowercase()]
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("client_card_${client.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = client.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (client.taxId.isNotBlank()) {
                                                    Text(
                                                        text = "NIF: ${client.taxId}",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = MonoFontFamily
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                if (stats != null && stats.first > 0) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        shape = RoundedCornerShape(50)
                                                    ) {
                                                        Text(
                                                            text = "${stats.first} docs • ${
                                                                InvoiceCalculator.formatCents(stats.second, defaultCurrencyCode)
                                                            }",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingClient = client
                                                    showEditorDialog = true
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Edit,
                                                    contentDescription = "Editar cliente"
                                                )
                                            }
                                            IconButton(onClick = { deletingClient = client }) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Eliminar cliente",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    val contact = listOf(client.phone, client.email)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    if (contact.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Phone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = contact,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (client.address.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.LocationOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = client.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    FilledTonalButton(
                                        onClick = { onCreateInvoiceForClient(client) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("invoice_for_client_${client.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Receipt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Emitir Fatura com Preenchimento Automático")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientEditorDialog(
    initialClient: Client?,
    currentUserId: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Client) -> Unit
) {
    var name by remember { mutableStateOf(initialClient?.name ?: "") }
    var taxId by remember { mutableStateOf(initialClient?.taxId ?: "") }
    var phone by remember { mutableStateOf(initialClient?.phone ?: "") }
    var email by remember { mutableStateOf(initialClient?.email ?: "") }
    var address by remember { mutableStateOf(initialClient?.address ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialClient == null) "Novo Cliente" else "Editar Cliente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    Text(
                        text = error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Nome / Empresa *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_name")
                )
                OutlinedTextField(
                    value = taxId,
                    onValueChange = { taxId = it.take(40) },
                    label = { Text("NIF / NUIT") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_nif")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(40) },
                    label = { Text("Telefone / Telemóvel") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_phone")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_email")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(250) },
                    label = { Text("Morada") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_client_address")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Indique o nome do cliente."
                        return@Button
                    }
                    onSave(
                        (initialClient ?: Client(createdByUserId = currentUserId)).copy(
                            name = name.trim(),
                            taxId = taxId.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            address = address.trim()
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("dialog_save_client_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
