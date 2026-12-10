package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BusinessProfile
import com.example.data.CurrencyOption
import com.example.data.WorkspaceMember
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun BusinessProfileScreen(
    profileState: UiState<BusinessProfile>,
    memberState: UiState<WorkspaceMember>,
    isSaving: Boolean,
    onSaveProfile: (BusinessProfile) -> Unit,
    onSaveOperatorName: (String, String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val loadedProfile = (profileState as? UiState.Success)?.data ?: BusinessProfile()
    val loadedMember = (memberState as? UiState.Success)?.data ?: WorkspaceMember()
    val currentUser = Firebase.auth.currentUser

    var operatorName by remember { mutableStateOf(loadedMember.displayName) }
    var companyName by remember { mutableStateOf(loadedProfile.companyName) }
    var tagline by remember { mutableStateOf(loadedProfile.tagline) }
    var taxId by remember { mutableStateOf(loadedProfile.taxId) }
    var address by remember { mutableStateOf(loadedProfile.address) }
    var phone by remember { mutableStateOf(loadedProfile.phone) }
    var email by remember { mutableStateOf(loadedProfile.email) }
    var website by remember { mutableStateOf(loadedProfile.website) }
    var currency by remember { mutableStateOf(loadedProfile.currency) }
    var defaultTaxText by remember { mutableStateOf(loadedProfile.defaultTaxRatePercent.toString()) }
    var defaultNotes by remember { mutableStateOf(loadedProfile.defaultNotes) }
    var ibanNumber by remember { mutableStateOf(loadedProfile.ibanNumber) }
    var payPayEntity by remember { mutableStateOf(loadedProfile.payPayEntity) }
    var payPayReference by remember { mutableStateOf(loadedProfile.payPayReference) }
    var unitelEntity by remember { mutableStateOf(loadedProfile.unitelEntity) }
    var unitelReference by remember { mutableStateOf(loadedProfile.unitelReference) }
    var showBrandLogo by remember { mutableStateOf(loadedProfile.showBrandLogo) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(loadedMember) {
        if (loadedMember.displayName.isNotBlank()) {
            operatorName = loadedMember.displayName
        }
    }

    LaunchedEffect(loadedProfile) {
        companyName = loadedProfile.companyName
        tagline = loadedProfile.tagline
        taxId = loadedProfile.taxId
        address = loadedProfile.address
        phone = loadedProfile.phone
        email = loadedProfile.email
        website = loadedProfile.website
        currency = loadedProfile.currency
        defaultTaxText = loadedProfile.defaultTaxRatePercent.toString()
        defaultNotes = loadedProfile.defaultNotes
        ibanNumber = loadedProfile.ibanNumber
        payPayEntity = loadedProfile.payPayEntity
        payPayReference = loadedProfile.payPayReference
        unitelEntity = loadedProfile.unitelEntity
        unitelReference = loadedProfile.unitelReference
        showBrandLogo = loadedProfile.showBrandLogo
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Dados da Empresa",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Personalize o emitente das suas faturas e recibos PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Brand Logo Toggle Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_soft_tech),
                                contentDescription = stringResource(id = R.string.brand_logo_desc),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .padding(10.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Imprimir logótipo nos PDFs",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Inclui o logótipo Soft Tech no cabeçalho dos documentos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = showBrandLogo,
                                onCheckedChange = { showBrandLogo = it }
                            )
                        }
                    }
                }
            }

            // Company Form
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (validationError != null) {
                            Text(
                                text = validationError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it.take(120) },
                            label = { Text("Nome da Empresa *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_name_input")
                        )
                        OutlinedTextField(
                            value = tagline,
                            onValueChange = { tagline = it.take(160) },
                            label = { Text("Subtítulo / Área de atuação") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = taxId,
                                onValueChange = { taxId = it.take(40) },
                                label = { Text("NIF / NUIT") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = defaultTaxText,
                                onValueChange = { defaultTaxText = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("IVA padrão %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it.take(250) },
                            label = { Text("Morada") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.take(40) },
                                label = { Text("Telefone") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it.take(120) },
                                label = { Text("Email") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Moeda padrão",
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
                            value = defaultNotes,
                            onValueChange = { defaultNotes = it.take(500) },
                            label = { Text("Notas padrão no rodapé") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Canais de Pagamento da Empresa",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedTextField(
                            value = ibanNumber,
                            onValueChange = { ibanNumber = it.take(80) },
                            label = { Text("IBAN") },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_iban_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = payPayEntity,
                                onValueChange = { payPayEntity = it.take(40) },
                                label = { Text("PayPay AO Entidade") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = payPayReference,
                                onValueChange = { payPayReference = it.take(40) },
                                label = { Text("PayPay AO Referência") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = unitelEntity,
                                onValueChange = { unitelEntity = it.take(40) },
                                label = { Text("Unitel Money Entidade") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = unitelReference,
                                onValueChange = { unitelReference = it.take(40) },
                                label = { Text("Unitel Money Referência") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1.2f)
                            )
                        }

                        Button(
                            onClick = {
                                validationError = null
                                if (companyName.trim().length < 2) {
                                    validationError = "O nome da empresa deve ter pelo menos 2 caracteres."
                                    return@Button
                                }
                                val safeTax = (defaultTaxText.toLongOrNull() ?: 0L).coerceIn(0L, 100L)
                                onSaveProfile(
                                    loadedProfile.copy(
                                        companyName = companyName.trim(),
                                        tagline = tagline.trim(),
                                        taxId = taxId.trim(),
                                        address = address.trim(),
                                        phone = phone.trim(),
                                        email = email.trim(),
                                        website = website.trim(),
                                        currencyCode = currency.code,
                                        defaultTaxRatePercent = safeTax,
                                        defaultNotes = defaultNotes.trim(),
                                        ibanNumber = ibanNumber.trim(),
                                        payPayEntity = payPayEntity.trim(),
                                        payPayReference = payPayReference.trim(),
                                        unitelEntity = unitelEntity.trim(),
                                        unitelReference = unitelReference.trim(),
                                        showBrandLogo = showBrandLogo
                                    )
                                )
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_profile_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardar Dados da Empresa")
                            }
                        }
                    }
                }
            }

            // Authenticated Operator & Sign Out
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val accountTitle = operatorName.ifBlank {
                                    currentUser?.displayName?.takeIf { it.isNotBlank() }
                                        ?: currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
                                        ?: "Operador Autenticado"
                                }
                                val accountSub = currentUser?.email?.takeIf { it.isNotBlank() }
                                    ?: currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
                                    ?: currentUser?.uid.orEmpty()
                                Text(
                                    text = accountTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = accountSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedTextField(
                            value = operatorName,
                            onValueChange = { operatorName = it.take(100) },
                            label = { Text("Nome do operador exibido nas faturas") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("operator_profile_name_input")
                        )
                        Button(
                            onClick = {
                                val contact = currentUser?.email?.takeIf { it.isNotBlank() }
                                    ?: currentUser?.phoneNumber.orEmpty()
                                if (operatorName.trim().isNotEmpty()) {
                                    onSaveOperatorName(operatorName.trim(), contact)
                                }
                            },
                            enabled = !isSaving && operatorName.trim().isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_operator_name_button")
                        ) {
                            Text("Guardar Nome do Operador")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(id = R.string.sign_out))
                        }
                    }
                }
            }
        }
    }
}
