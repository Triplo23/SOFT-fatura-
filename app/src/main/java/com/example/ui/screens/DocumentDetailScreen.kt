package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BusinessProfile
import com.example.data.DocStatus
import com.example.data.ElectronicDocument
import com.example.data.InvoiceCalculator
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.components.DocTypeBadge
import com.example.ui.components.SecurityVerificationChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusPaidText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    document: ElectronicDocument?,
    profile: BusinessProfile,
    isSaving: Boolean,
    onBack: () -> Unit,
    onMarkPaid: (ElectronicDocument) -> Unit,
    onVoidDocument: (ElectronicDocument) -> Unit,
    onDeleteDocument: (ElectronicDocument) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isGeneratingPdf by remember { mutableStateOf(true) }
    var showVoidDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri ->
        val file = pdfFile
        if (destinationUri != null && file != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    InvoicePdfGenerator.exportPdfToUri(context, file, destinationUri)
                }
                onShowMessage(
                    if (ok) "PDF exportado com sucesso!"
                    else "Não foi possível guardar o ficheiro PDF."
                )
            }
        }
    }

    LaunchedEffect(
        document?.id,
        document?.status,
        document?.updatedAt,
        document?.paymentDetails,
        document?.issuedByName,
        profile.showBrandLogo
    ) {
        if (document == null) {
            isGeneratingPdf = false
            return@LaunchedEffect
        }
        isGeneratingPdf = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val file = InvoicePdfGenerator.generatePdf(
                    context = context,
                    document = document,
                    includeBrandLogo = profile.showBrandLogo
                )
                val pages = InvoicePdfGenerator.renderPdfPages(file)
                file to pages
            }
        }
        result.onSuccess { (file, pages) ->
            renderedPages.forEach { it.recycle() }
            pdfFile = file
            renderedPages = pages
        }.onFailure {
            onShowMessage("Erro ao gerar pré-visualização PDF: ${it.localizedMessage}")
        }
        isGeneratingPdf = false
    }

    DisposableEffect(Unit) {
        onDispose {
            renderedPages.forEach { it.recycle() }
        }
    }

    if (showVoidDialog && document != null) {
        AlertDialog(
            onDismissRequest = { showVoidDialog = false },
            title = { Text("Anular ${document.docNumber}?") },
            text = {
                Text("A anulação é permanente e protege a integridade fiscal: o documento ficará bloqueado contra alterações e marcado como ANULADO no PDF.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVoidDialog = false
                        onVoidDocument(document)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirmar Anulação")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoidDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showDeleteDialog && document != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar documento?") },
            text = {
                Text("Pretende eliminar definitivamente ${document.docNumber}? Esta ação remove o registo da sua nuvem.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteDocument(document)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = document?.docNumber ?: "Documento",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                actions = {
                    if (document != null && pdfFile != null) {
                        IconButton(
                            onClick = {
                                exportPdfLauncher.launch(InvoicePdfGenerator.suggestedPdfFilename(document))
                            },
                            modifier = Modifier.testTag("export_pdf_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Guardar PDF no dispositivo"
                            )
                        }
                        IconButton(
                            onClick = {
                                pdfFile?.let { InvoicePdfGenerator.printPdf(context, it, document.docNumber) }
                            },
                            modifier = Modifier.testTag("print_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = "Imprimir PDF"
                            )
                        }
                    }
                    if (document != null) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("delete_document_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Eliminar documento",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (document != null) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (document.statusEnum == DocStatus.PENDENTE) {
                            OutlinedButton(
                                onClick = { onMarkPaid(document) },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(50.dp)
                                    .testTag("mark_paid_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusPaidText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pago")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    exportPdfLauncher.launch(InvoicePdfGenerator.suggestedPdfFilename(document))
                                },
                                enabled = pdfFile != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(50.dp)
                                    .testTag("export_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Guardar")
                            }
                        }

                        Button(
                            onClick = {
                                val file = pdfFile
                                if (file == null) {
                                    onShowMessage("PDF ainda em preparação...")
                                } else {
                                    val launched = InvoicePdfGenerator.sharePdf(context, file, document.docNumber)
                                    if (!launched) {
                                        onShowMessage(context.getString(R.string.no_share_app))
                                    }
                                }
                            },
                            enabled = pdfFile != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(50.dp)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Partilhar PDF")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (document == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Documento não encontrado.")
            }
            return@Scaffold
        }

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Summary & Security Seal Header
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
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DocTypeBadge(docType = document.typeEnum)
                                    Text(
                                        text = document.typeEnum.labelPt,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                StatusPill(status = document.statusEnum)
                            }

                            Text(
                                text = "${document.clientName} • ${
                                    InvoiceCalculator.formatCents(document.totalCents, document.currencyCode)
                                }",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            if (document.issuedByName.isNotBlank()) {
                                Text(
                                    text = "Emitido por: ${document.issuedByName} • Pagamento: ${document.paymentMethodEnum.labelPt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (document.paymentDetails.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = document.paymentDetails,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SecurityVerificationChip(verificationCode = document.verificationCode)
                                Text(
                                    text = "Selo SHA-256 verificado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (document.statusEnum != DocStatus.ANULADO) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { showVoidDialog = true },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.testTag("void_document_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Block,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Anular documento",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    if (document.statusEnum == DocStatus.PENDENTE && pdfFile != null) {
                                        TextButton(
                                            onClick = {
                                                exportPdfLauncher.launch(
                                                    InvoicePdfGenerator.suggestedPdfFilename(document)
                                                )
                                            },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Exportar PDF",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live A4 PDF Preview Pages
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Pré-visualização Oficial A4 (PDF)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                if (isGeneratingPdf) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "A gerar documento PDF...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                } else {
                    items(renderedPages) { bitmap ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Página do documento PDF ${document.docNumber}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(595f / 842f)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
