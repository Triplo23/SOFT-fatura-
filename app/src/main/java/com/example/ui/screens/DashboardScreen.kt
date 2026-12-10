package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BusinessProfile
import com.example.data.DocStatus
import com.example.data.DocType
import com.example.data.ElectronicDocument
import com.example.data.InvoiceCalculator
import com.example.ui.components.DocTypeBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricCard
import com.example.ui.components.SecurityVerificationChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusPaidText
import com.example.ui.theme.StatusPendingText
import com.example.ui.viewmodel.DocumentFilter
import com.example.ui.viewmodel.UiState

@Composable
fun DashboardScreen(
    profileState: UiState<BusinessProfile>,
    documentsState: UiState<List<ElectronicDocument>>,
    operatorName: String,
    searchQuery: String,
    selectedFilter: DocumentFilter,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (DocumentFilter) -> Unit,
    onOpenDocument: (String) -> Unit,
    onCreateNew: (DocType) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data ?: BusinessProfile()
    val documents = (documentsState as? UiState.Success)?.data.orEmpty()

    val filteredDocuments = remember(documents, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        documents.filter { doc ->
            val matchesFilter = when (selectedFilter) {
                DocumentFilter.TODOS -> true
                DocumentFilter.FATURAS -> doc.typeEnum == DocType.FATURA
                DocumentFilter.FATURA_RECIBO -> doc.typeEnum == DocType.FATURA_RECIBO
                DocumentFilter.RECIBOS -> doc.typeEnum == DocType.RECIBO
                DocumentFilter.PENDENTES -> doc.statusEnum == DocStatus.PENDENTE
                DocumentFilter.PAGOS -> doc.statusEnum == DocStatus.PAGO
                DocumentFilter.ANULADOS -> doc.statusEnum == DocStatus.ANULADO
            }
            val matchesQuery = q.isEmpty() ||
                doc.docNumber.lowercase().contains(q) ||
                doc.clientName.lowercase().contains(q) ||
                doc.clientTaxId.lowercase().contains(q) ||
                doc.issuedByName.lowercase().contains(q) ||
                doc.verificationCode.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val totalPaidCents = remember(documents) {
        documents.filter { it.statusEnum == DocStatus.PAGO }.sumOf { it.totalCents }
    }
    val totalPendingCents = remember(documents) {
        documents.filter { it.statusEnum == DocStatus.PENDENTE }.sumOf { it.totalCents }
    }
    val activeCurrency = profile.currencyCode

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Executive Brand Banner
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(BrandNavyDeep, BrandNavy, BrandCyan)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.logo_soft_tech),
                                        contentDescription = stringResource(id = R.string.brand_logo_desc),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .width(124.dp)
                                            .height(52.dp)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "${documents.size} docs",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = profile.companyName.ifBlank { "SOFT TECH" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Operador ativo: $operatorName • Numeração partilhada",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }

                            // 1-Tap Quick Issue Chips
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    listOf(
                                        DocType.FATURA to "Nova Fatura",
                                        DocType.FATURA_RECIBO to "Fatura-Recibo",
                                        DocType.RECIBO to "Novo Recibo",
                                        DocType.PROFORMA to "Proforma"
                                    )
                                ) { (type, label) ->
                                    Surface(
                                        color = Color.White.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .clickable { onCreateNew(type) }
                                            .testTag("quick_create_${type.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // KPI Metrics Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = "Total Recebido",
                        value = InvoiceCalculator.formatCents(totalPaidCents, activeCurrency),
                        icon = Icons.Filled.CheckCircle,
                        accentColor = StatusPaidText,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Por Receber",
                        value = InvoiceCalculator.formatCents(totalPendingCents, activeCurrency),
                        icon = Icons.Filled.Schedule,
                        accentColor = StatusPendingText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Procurar por nº, cliente, NIF ou código...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Procurar"
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Limpar pesquisa"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input")
                )
            }

            // Filter Chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DocumentFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.labelPt) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Documents List State
            when (documentsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        EmptyStatePanel(
                            title = "Não foi possível carregar os documentos",
                            subtitle = documentsState.message,
                            icon = Icons.Filled.Description
                        )
                    }
                }

                is UiState.Success -> {
                    if (filteredDocuments.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = if (documents.isEmpty()) {
                                    "Ainda não emitiu documentos"
                                } else {
                                    "Sem resultados para este filtro"
                                },
                                subtitle = if (documents.isEmpty()) {
                                    "Toque em «Nova Fatura / Recibo» para gerar o seu primeiro documento eletrónico em PDF."
                                } else {
                                    "Experimente limpar a pesquisa ou selecionar outro estado."
                                }
                            )
                        }
                    } else {
                        items(filteredDocuments, key = { it.id }) { doc ->
                            DocumentListItemCard(
                                document = doc,
                                onClick = { onOpenDocument(doc.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentListItemCard(
    document: ElectronicDocument,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("document_card_${document.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    DocTypeBadge(docType = document.typeEnum)
                    Text(
                        text = document.docNumber,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(status = document.statusEnum)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.clientName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = buildString {
                        append(document.issuedDateIso)
                        append(" • ")
                        append("${document.items.size} ")
                        append(if (document.items.size == 1) "artigo" else "artigos")
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = InvoiceCalculator.formatCents(document.totalCents, document.currencyCode),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SecurityVerificationChip(verificationCode = document.verificationCode)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = document.paymentMethodEnum.labelPt,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (document.issuedByName.isNotBlank()) {
                        Text(
                            text = "Por: ${document.issuedByName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
