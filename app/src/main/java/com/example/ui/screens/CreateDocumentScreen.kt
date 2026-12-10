package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BusinessProfile
import com.example.data.Client
import com.example.data.CurrencyOption
import com.example.data.DefaultServicePresets
import com.example.data.DocType
import com.example.data.InvoiceCalculator
import com.example.data.InvoiceLineItem
import com.example.data.PaymentMethod
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToLong

private data class DraftLineItem(
    val uid: Long,
    val description: String,
    val quantityText: String,
    val unitPriceText: String,
    val discountPercentText: String,
    val taxPercentText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateDocumentScreen(
    initialDocType: DocType,
    initialClient: Client?,
    profile: BusinessProfile,
    operatorDisplayName: String,
    savedClients: List<Client>,
    nextDocNumberProvider: (DocType) -> String,
    todayIso: String,
    defaultDueDateIso: String,
    isSaving: Boolean,
    onBack: () -> Unit,
    onIssueDocument: (
        docType: DocType,
        paymentMethod: PaymentMethod,
        includeAllPaymentChannels: Boolean,
        markPaidImmediately: Boolean,
        currencyCode: String,
        issuedByName: String,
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
        notes: String
    ) -> Unit
) {
    var docType by remember { mutableStateOf(initialDocType) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.IBAN) }
    var includeAllPaymentChannels by remember { mutableStateOf(true) }
    var issuedByName by remember(operatorDisplayName) { mutableStateOf(operatorDisplayName) }
    var markPaidImmediately by remember(docType) {
        mutableStateOf(docType == DocType.FATURA_RECIBO || docType == DocType.RECIBO)
    }
    var currency by remember { mutableStateOf(profile.currency) }

    var selectedClientId by remember { mutableStateOf(initialClient?.id ?: "") }
    var clientName by remember { mutableStateOf(initialClient?.name ?: "") }
    var clientTaxId by remember { mutableStateOf(initialClient?.taxId ?: "") }
    var clientEmail by remember { mutableStateOf(initialClient?.email ?: "") }
    var clientPhone by remember { mutableStateOf(initialClient?.phone ?: "") }
    var clientAddress by remember { mutableStateOf(initialClient?.address ?: "") }
    var saveClientForReuse by remember { mutableStateOf(initialClient == null) }
    var showClientExtra by remember { mutableStateOf(initialClient != null) }
    var showClientPickerSheet by remember { mutableStateOf(false) }

    fun applySavedClient(client: Client) {
        selectedClientId = client.id
        clientName = client.name
        clientTaxId = client.taxId
        clientEmail = client.email
        clientPhone = client.phone
        clientAddress = client.address
        saveClientForReuse = false
        showClientExtra = true
    }

    val autoFillSuggestions = remember(savedClients, selectedClientId, clientName, clientTaxId) {
        if (selectedClientId.isNotBlank()) {
            emptyList()
        } else {
            val nameQ = clientName.trim().lowercase()
            val nifQ = clientTaxId.trim().lowercase()
            if (nameQ.length < 2 && nifQ.length < 2) {
                emptyList()
            } else {
                savedClients.filter { c ->
                    (nameQ.length >= 2 && c.name.lowercase().contains(nameQ)) ||
                        (nifQ.length >= 2 && c.taxId.lowercase().contains(nifQ))
                }.take(3)
            }
        }
    }

    var nextItemUid by remember { mutableStateOf(2L) }
    val defaultTaxStr = profile.defaultTaxRatePercent.toString()
    val draftItems = remember {
        mutableStateListOf(
            DraftLineItem(
                uid = 1L,
                description = "",
                quantityText = "1",
                unitPriceText = "",
                discountPercentText = "0",
                taxPercentText = defaultTaxStr
            )
        )
    }

    var notes by remember { mutableStateOf(profile.defaultNotes) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedItems = remember(draftItems.toList()) {
        draftItems.mapNotNull { draft ->
            val desc = draft.description.trim()
            val qty = draft.quantityText.replace(',', '.').toDoubleOrNull() ?: 0.0
            val price = draft.unitPriceText.replace(',', '.').toDoubleOrNull() ?: 0.0
            val disc = draft.discountPercentText.toLongOrNull() ?: 0L
            val tax = draft.taxPercentText.toLongOrNull() ?: 0L
            if (desc.isEmpty() && price <= 0.0) {
                null
            } else {
                InvoiceLineItem(
                    description = desc,
                    quantity = qty.coerceAtLeast(0.0),
                    unitPriceCents = (price * 100.0).roundToLong().coerceAtLeast(0L),
                    discountPercent = disc.coerceIn(0L, 100L),
                    taxRatePercent = tax.coerceIn(0L, 100L)
                )
            }
        }
    }

    val totals = remember(parsedItems) { InvoiceCalculator.computeTotals(parsedItems) }
    val previewNumber = nextDocNumberProvider(docType)

    if (showClientPickerSheet) {
        ModalBottomSheet(onDismissRequest = { showClientPickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Selecionar Cliente Guardado",
                    style = MaterialTheme.typography.titleLarge
                )
                if (savedClients.isEmpty()) {
                    Text(
                        text = "Ainda não tem clientes guardados. Preencha os dados no formulário e ative «Guardar cliente».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    savedClients.forEach { client ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    applySavedClient(client)
                                    showClientPickerSheet = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = client.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val sub = listOfNotNull(
                                    client.taxId.takeIf { it.isNotBlank() }?.let { "NIF: $it" },
                                    client.phone.takeIf { it.isNotBlank() },
                                    client.email.takeIf { it.isNotBlank() },
                                    client.address.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Emitir Documento",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = previewNumber,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("create_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total do Documento",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Desc.: ${
                                    InvoiceCalculator.formatCents(totals.discountCents, currency.code)
                                } • IVA: ${
                                    InvoiceCalculator.formatCents(totals.taxCents, currency.code)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = InvoiceCalculator.formatCents(totals.totalCents, currency.code),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            validationError = null
                            if (issuedByName.trim().isEmpty()) {
                                validationError = "Indique o nome do operador que emite o documento."
                                return@Button
                            }
                            if (clientName.trim().isEmpty()) {
                                validationError = "Indique o nome do cliente."
                                return@Button
                            }
                            if (parsedItems.isEmpty() || parsedItems.any { it.description.isBlank() }) {
                                validationError = "Preencha a descrição de todos os artigos ou serviços."
                                return@Button
                            }
                            if (parsedItems.size > 50) {
                                validationError = "Máximo de 50 artigos por documento."
                                return@Button
                            }
                            onIssueDocument(
                                docType,
                                paymentMethod,
                                includeAllPaymentChannels,
                                markPaidImmediately,
                                currency.code,
                                issuedByName.trim(),
                                selectedClientId,
                                clientName,
                                clientTaxId,
                                clientEmail,
                                clientPhone,
                                clientAddress,
                                saveClientForReuse,
                                parsedItems,
                                todayIso,
                                if (docType == DocType.FATURA || docType == DocType.PROFORMA) defaultDueDateIso else "",
                                notes
                            )
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("issue_document_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("A emitir com segurança...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Emitir ${docType.labelPt} Eletrónica",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (validationError != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = validationError ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // 1. Document Type & Currency
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Tipo de Documento",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DocType.entries) { type ->
                                    FilterChip(
                                        selected = docType == type,
                                        onClick = { docType = type },
                                        label = { Text(type.labelPt) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("select_type_${type.name.lowercase()}")
                                    )
                                }
                            }

                            Text(
                                text = "Moeda",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CurrencyOption.entries) { opt ->
                                    FilterChip(
                                        selected = currency == opt,
                                        onClick = { currency = opt },
                                        label = { Text(opt.labelPt) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = issuedByName,
                                onValueChange = { issuedByName = it.take(100) },
                                label = { Text("Emitido por (Nome do Utilizador / Operador) *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("operator_name_input")
                            )
                        }
                    }
                }

                // 2. Client Info + Smart Auto-Fill
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Dados do Cliente",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(
                                    onClick = { showClientPickerSheet = true },
                                    modifier = Modifier.testTag("pick_saved_client_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Carteira (${savedClients.size})")
                                }
                            }

                            AnimatedVisibility(visible = selectedClientId.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Preenchido automaticamente da carteira",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                selectedClientId = ""
                                                clientName = ""
                                                clientTaxId = ""
                                                clientEmail = ""
                                                clientPhone = ""
                                                clientAddress = ""
                                                saveClientForReuse = true
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Limpar cliente selecionado",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = clientName,
                                onValueChange = {
                                    clientName = it
                                    if (selectedClientId.isNotEmpty()) selectedClientId = ""
                                },
                                label = { Text("Nome / Empresa do Cliente *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("client_name_input")
                            )

                            // Inline Autocomplete Suggestions
                            AnimatedVisibility(visible = autoFillSuggestions.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Sugestões para preenchimento automático:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        autoFillSuggestions.forEach { suggestion ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { applySavedClient(suggestion) }
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(
                                                        text = suggestion.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    val details = listOfNotNull(
                                                        suggestion.taxId.takeIf { it.isNotBlank() }?.let { "NIF: $it" },
                                                        suggestion.phone.takeIf { it.isNotBlank() },
                                                        suggestion.address.takeIf { it.isNotBlank() }
                                                    ).joinToString(" • ")
                                                    if (details.isNotBlank()) {
                                                        Text(
                                                            text = details,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = clientTaxId,
                                    onValueChange = { clientTaxId = it },
                                    label = { Text("NIF / NUIT") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("client_nif_input")
                                )
                                OutlinedTextField(
                                    value = clientPhone,
                                    onValueChange = { clientPhone = it },
                                    label = { Text("Telefone") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            AnimatedVisibility(visible = showClientExtra) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = clientEmail,
                                        onValueChange = { clientEmail = it },
                                        label = { Text("Email") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = clientAddress,
                                        onValueChange = { clientAddress = it },
                                        label = { Text("Morada") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showClientExtra = !showClientExtra }) {
                                    Text(if (showClientExtra) "Ocultar email/morada" else "Adicionar email e morada")
                                }
                                if (selectedClientId.isBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Guardar cliente",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = saveClientForReuse,
                                            onCheckedChange = { saveClientForReuse = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Quick Services Presets + Line Items
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Artigos e Serviços",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Adição rápida (toque para preencher):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DefaultServicePresets) { preset ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable {
                                            val priceStr = String.format(
                                                java.util.Locale.US,
                                                "%.2f",
                                                preset.defaultPriceCents / 100.0
                                            )
                                            val emptyIdx = draftItems.indexOfFirst {
                                                it.description.isBlank() && it.unitPriceText.isBlank()
                                            }
                                            if (emptyIdx >= 0) {
                                                draftItems[emptyIdx] = draftItems[emptyIdx].copy(
                                                    description = preset.title,
                                                    unitPriceText = priceStr
                                                )
                                            } else if (draftItems.size < 50) {
                                                draftItems.add(
                                                    DraftLineItem(
                                                        uid = nextItemUid++,
                                                        description = preset.title,
                                                        quantityText = "1",
                                                        unitPriceText = priceStr,
                                                        discountPercentText = "0",
                                                        taxPercentText = profile.defaultTaxRatePercent.toString()
                                                    )
                                                )
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = "+ ${preset.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            draftItems.forEachIndexed { index, item ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Item #${index + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (draftItems.size > 1) {
                                            IconButton(
                                                onClick = { draftItems.removeAt(index) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remover item",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = item.description,
                                        onValueChange = { v ->
                                            draftItems[index] = item.copy(description = v)
                                        },
                                        label = { Text("Descrição do serviço ou artigo *") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("item_desc_$index")
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = item.quantityText,
                                            onValueChange = { v ->
                                                draftItems[index] = item.copy(quantityText = v)
                                            },
                                            label = { Text("Qtd") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .weight(0.7f)
                                                .testTag("item_qty_$index")
                                        )
                                        OutlinedTextField(
                                            value = item.unitPriceText,
                                            onValueChange = { v ->
                                                draftItems[index] = item.copy(unitPriceText = v)
                                            },
                                            label = { Text("Preço (${currency.symbol})") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .testTag("item_price_$index")
                                        )
                                        OutlinedTextField(
                                            value = item.discountPercentText,
                                            onValueChange = { v ->
                                                draftItems[index] = item.copy(
                                                    discountPercentText = v.filter { it.isDigit() }.take(3)
                                                )
                                            },
                                            label = { Text("Desc%") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(0.75f)
                                        )
                                        OutlinedTextField(
                                            value = item.taxPercentText,
                                            onValueChange = { v ->
                                                draftItems[index] = item.copy(
                                                    taxPercentText = v.filter { it.isDigit() }.take(3)
                                                )
                                            },
                                            label = { Text("IVA%") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(0.75f)
                                        )
                                    }
                                }
                                if (index < draftItems.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                }
                            }

                            if (draftItems.size < 50) {
                                OutlinedButton(
                                    onClick = {
                                        draftItems.add(
                                            DraftLineItem(
                                                uid = nextItemUid++,
                                                description = "",
                                                quantityText = "1",
                                                unitPriceText = "",
                                                discountPercentText = "0",
                                                taxPercentText = profile.defaultTaxRatePercent.toString()
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_line_item_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Adicionar outro artigo")
                                }
                            }
                        }
                    }
                }

                // 4. Payment & Notes
                item {
                    val resolvedPaymentPreview = remember(paymentMethod, includeAllPaymentChannels, profile) {
                        InvoiceCalculator.resolvePaymentDetails(
                            method = paymentMethod,
                            profile = profile,
                            includeAllAngolanChannels = includeAllPaymentChannels
                        )
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Meio de Pagamento e Observações",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PaymentMethod.entries) { method ->
                                    FilterChip(
                                        selected = paymentMethod == method,
                                        onClick = { paymentMethod = method },
                                        label = { Text(method.labelPt) },
                                        modifier = Modifier.testTag("payment_method_${method.name.lowercase()}")
                                    )
                                }
                            }

                            if (paymentMethod == PaymentMethod.IBAN ||
                                paymentMethod == PaymentMethod.PAYPAY_AO ||
                                paymentMethod == PaymentMethod.UNITEL_MONEY ||
                                paymentMethod == PaymentMethod.TRANSFERENCIA
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Mostrar todos os canais na fatura",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "Imprime IBAN, PayPay AO e Unitel Money no PDF.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = includeAllPaymentChannels,
                                        onCheckedChange = { includeAllPaymentChannels = it }
                                    )
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Dados que constarão no PDF (${paymentMethod.labelPt}):",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = resolvedPaymentPreview,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }

                            if (docType == DocType.FATURA || docType == DocType.PROFORMA) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Marcar como Pago agora",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "Caso contrário será emitido como Pendente.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = markPaidImmediately,
                                        onCheckedChange = { markPaidImmediately = it }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it.take(500) },
                                label = { Text("Notas / Condições de pagamento") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
