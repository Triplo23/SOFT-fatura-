package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.MonoFontFamily
import com.google.firebase.auth.PhoneAuthProvider

private enum class AuthMethodTab(val labelPt: String) {
    GOOGLE("Conta Google"),
    PHONE("Telefone (SMS)")
}

private data class CountryDialPrefix(val label: String, val prefix: String)

private val DialPrefixes = listOf(
    CountryDialPrefix("AO +244", "+244"),
    CountryDialPrefix("PT +351", "+351"),
    CountryDialPrefix("MZ +258", "+258"),
    CountryDialPrefix("BR +55", "+55"),
    CountryDialPrefix("US +1", "+1")
)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableStateOf(AuthMethodTab.GOOGLE) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Phone auth state
    var countryPrefix by remember { mutableStateOf("+244") }
    var phoneDigits by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var smsCode by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        BrandNavyDeep,
                        BrandNavy,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Brand Logo Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_soft_tech),
                        contentDescription = stringResource(id = R.string.brand_logo_desc),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(106.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = BrandCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = BrandNavy,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Faturação Eletrónica Segura",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandNavy,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Faturas e Recibos em Segundos",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Escolha como pretende aceder à sua conta para emitir PDFs, gerir clientes e sincronizar documentos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Login Method Switcher Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AuthMethodTab.entries.forEachIndexed { index, tab ->
                            SegmentedButton(
                                selected = selectedTab == tab,
                                onClick = {
                                    if (!isLoading) {
                                        selectedTab = tab
                                        errorMessage = null
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AuthMethodTab.entries.size
                                ),
                                modifier = Modifier.testTag("auth_tab_${tab.name.lowercase()}")
                            ) {
                                Text(tab.labelPt)
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    AnimatedContent(targetState = selectedTab, label = "auth_tab_content") { tab ->
                        when (tab) {
                            AuthMethodTab.GOOGLE -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SecurityHighlightRow(
                                        icon = Icons.Filled.Bolt,
                                        title = "Acesso Instantâneo",
                                        subtitle = "Entre com 1 toque usando a sua conta Google."
                                    )
                                    Button(
                                        onClick = {
                                            errorMessage = null
                                            isLoading = true
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    isLoading = false
                                                    onAuthSuccess()
                                                },
                                                onAuthError = { msg ->
                                                    isLoading = false
                                                    errorMessage = msg
                                                },
                                                scope = scope,
                                                onAuthCancelled = { isLoading = false }
                                            )
                                        },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BrandNavy,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("google_sign_in_button")
                                    ) {
                                        if (isLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                color = Color.White,
                                                strokeWidth = 2.5.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("A autenticar...")
                                        } else {
                                            Text(
                                                text = stringResource(id = R.string.sign_in_google),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            AuthMethodTab.PHONE -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (verificationId == null) {
                                        Text(
                                            text = "Indicativo do país:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(DialPrefixes) { item ->
                                                FilterChip(
                                                    selected = countryPrefix == item.prefix,
                                                    onClick = { countryPrefix = item.prefix },
                                                    label = { Text(item.label) }
                                                )
                                            }
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedTextField(
                                                value = countryPrefix,
                                                onValueChange = { v ->
                                                    val clean = v.filter { it.isDigit() || it == '+' }.take(5)
                                                    countryPrefix = if (clean.startsWith("+")) clean else "+$clean"
                                                },
                                                label = { Text("Cód.") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                modifier = Modifier.width(96.dp)
                                            )
                                            OutlinedTextField(
                                                value = phoneDigits,
                                                onValueChange = { v ->
                                                    phoneDigits = v.filter { it.isDigit() }.take(15)
                                                },
                                                label = { Text("Número de telefone") },
                                                placeholder = { Text("912345678") },
                                                leadingIcon = {
                                                    Icon(Icons.Filled.Phone, contentDescription = null)
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("phone_number_input")
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                errorMessage = null
                                                val cleanNumber = phoneDigits.filter { it.isDigit() }
                                                if (cleanNumber.length < 7) {
                                                    errorMessage = "Introduza um número de telefone válido."
                                                    return@Button
                                                }
                                                val fullE164 = "$countryPrefix$cleanNumber"
                                                isLoading = true
                                                startPhoneVerification(
                                                    context = context,
                                                    phoneNumberE164 = fullE164,
                                                    scope = scope,
                                                    onCodeSent = { verId, token ->
                                                        isLoading = false
                                                        verificationId = verId
                                                        resendToken = token
                                                    },
                                                    onAuthSuccess = {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onAuthError = { msg ->
                                                        isLoading = false
                                                        errorMessage = msg
                                                    }
                                                )
                                            },
                                            enabled = !isLoading,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BrandNavy,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("send_phone_code_button")
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.5.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text("A enviar SMS...")
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Sms,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Enviar Código SMS")
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Código enviado para $countryPrefix$phoneDigits",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        OutlinedTextField(
                                            value = smsCode,
                                            onValueChange = { v ->
                                                smsCode = v.filter { it.isDigit() }.take(6)
                                            },
                                            label = { Text("Código de verificação (6 dígitos)") },
                                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = MonoFontFamily
                                            ),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("phone_otp_input")
                                        )

                                        Button(
                                            onClick = {
                                                errorMessage = null
                                                val vId = verificationId ?: return@Button
                                                if (smsCode.length < 4) {
                                                    errorMessage = "Introduza o código recebido por SMS."
                                                    return@Button
                                                }
                                                isLoading = true
                                                verifyPhoneOtpCode(
                                                    verificationId = vId,
                                                    smsCode = smsCode,
                                                    scope = scope,
                                                    onAuthSuccess = {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onAuthError = { msg ->
                                                        isLoading = false
                                                        errorMessage = msg
                                                    }
                                                )
                                            },
                                            enabled = !isLoading,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BrandNavy,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("verify_phone_code_button")
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.5.dp
                                                )
                                            } else {
                                                Text("Confirmar e Entrar")
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    verificationId = null
                                                    smsCode = ""
                                                    errorMessage = null
                                                }
                                            ) {
                                                Text("Alterar número")
                                            }
                                            TextButton(
                                                onClick = {
                                                    errorMessage = null
                                                    isLoading = true
                                                    startPhoneVerification(
                                                        context = context,
                                                        phoneNumberE164 = "$countryPrefix$phoneDigits",
                                                        resendToken = resendToken,
                                                        scope = scope,
                                                        onCodeSent = { verId, token ->
                                                            isLoading = false
                                                            verificationId = verId
                                                            resendToken = token
                                                        },
                                                        onAuthSuccess = {
                                                            isLoading = false
                                                            onAuthSuccess()
                                                        },
                                                        onAuthError = { msg ->
                                                            isLoading = false
                                                            errorMessage = msg
                                                        }
                                                    )
                                                },
                                                enabled = !isLoading
                                            ) {
                                                Text("Reenviar SMS")
                                            }
                                        }
                                    }

                                    HorizontalDivider()

                                    // Always keep Google Sign-In reachable as a 1-tap fallback
                                    OutlinedButton(
                                        onClick = {
                                            errorMessage = null
                                            isLoading = true
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    isLoading = false
                                                    onAuthSuccess()
                                                },
                                                onAuthError = { msg ->
                                                    isLoading = false
                                                    errorMessage = msg
                                                },
                                                scope = scope,
                                                onAuthCancelled = { isLoading = false }
                                            )
                                        },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Ou entrar com o Google")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Security highlights footer
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SecurityHighlightRow(
                        icon = Icons.Filled.Lock,
                        title = "Selo de Integridade SHA-256",
                        subtitle = "Cada documento recebe assinatura digital e código único."
                    )
                    SecurityHighlightRow(
                        icon = Icons.Filled.CloudDone,
                        title = "Múltiplos Acessos & Numeração Única",
                        subtitle = "Vários operadores podem entrar sem repetir números de fatura, identificando quem emitiu."
                    )
                }
            }
        }
    }
}

@Composable
private fun SecurityHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
