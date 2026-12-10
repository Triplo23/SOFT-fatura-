package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

const val DEFAULT_WORKSPACE_ID = "softtech_principal"
const val DEFAULT_IBAN = "AO06 0040 0000 7403 9662 1015 9"
const val DEFAULT_PAYPAY_ENTITY = "10116"
const val DEFAULT_PAYPAY_REF = "945971149"
const val DEFAULT_UNITEL_ENTITY = "00930"
const val DEFAULT_UNITEL_REF = "945971149"

enum class DocType(val labelPt: String, val prefix: String, val shortLabel: String) {
    FATURA("Fatura", "FT", "FT"),
    FATURA_RECIBO("Fatura-Recibo", "FR", "FR"),
    RECIBO("Recibo", "RC", "RC"),
    PROFORMA("Proforma", "PF", "PF");

    companion object {
        fun fromRaw(raw: String?): DocType =
            entries.firstOrNull { it.name == raw } ?: FATURA
    }
}

enum class DocStatus(val labelPt: String) {
    PAGO("Pago"),
    PENDENTE("Pendente"),
    ANULADO("Anulado");

    companion object {
        fun fromRaw(raw: String?): DocStatus =
            entries.firstOrNull { it.name == raw } ?: PENDENTE
    }
}

enum class PaymentMethod(val labelPt: String) {
    IBAN("IBAN"),
    PAYPAY_AO("PayPay AO"),
    UNITEL_MONEY("Unitel Money"),
    TRANSFERENCIA("Transferência"),
    NUMERARIO("Numerário"),
    MULTIBANCO("Multibanco / TPA"),
    CARTAO("Cartão"),
    OUTRO("Outro");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: IBAN
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val labelPt: String) {
    AOA("AOA", "Kz", "Kwanza (Kz)"),
    EUR("EUR", "€", "Euro (€)"),
    MZN("MZN", "MT", "Metical (MT)"),
    BRL("BRL", "R$", "Real (R$)"),
    USD("USD", "$", "Dólar ($)");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: AOA
    }
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = DEFAULT_WORKSPACE_ID,
    val workspaceId: String = DEFAULT_WORKSPACE_ID,
    val companyName: String = "SOFT TECH",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val lastSequence: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val contact: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    @DocumentId val id: String = "business",
    val workspaceId: String = DEFAULT_WORKSPACE_ID,
    val updatedByUserId: String = "",
    val companyName: String = "SOFT TECH",
    val tagline: String = "Soluções gráficas e design gráfico",
    val taxId: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val currencyCode: String = CurrencyOption.AOA.code,
    val defaultTaxRatePercent: Long = 14L,
    val defaultNotes: String = "Documento processado eletronicamente com garantia de integridade.",
    val ibanNumber: String = DEFAULT_IBAN,
    val payPayEntity: String = DEFAULT_PAYPAY_ENTITY,
    val payPayReference: String = DEFAULT_PAYPAY_REF,
    val unitelEntity: String = DEFAULT_UNITEL_ENTITY,
    val unitelReference: String = DEFAULT_UNITEL_REF,
    val showBrandLogo: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currency: CurrencyOption
        get() = CurrencyOption.fromCode(currencyCode)
}

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val workspaceId: String = DEFAULT_WORKSPACE_ID,
    val createdByUserId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val taxId: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val description: String = "",
    val quantity: Double = 1.0,
    val unitPriceCents: Long = 0L,
    val discountPercent: Long = 0L,
    val taxRatePercent: Long = 0L,
    val lineTotalCents: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "description" to description.take(160),
        "quantity" to quantity,
        "unitPriceCents" to unitPriceCents,
        "discountPercent" to discountPercent,
        "taxRatePercent" to taxRatePercent,
        "lineTotalCents" to lineTotalCents
    )
}

@Keep
@IgnoreExtraProperties
data class ElectronicDocument(
    @DocumentId val id: String = "",
    val workspaceId: String = DEFAULT_WORKSPACE_ID,
    val memberUids: List<String> = emptyList(),
    val issuedByUserId: String = "",
    val issuedByName: String = "",
    val docType: String = DocType.FATURA.name,
    val docNumber: String = "",
    val sequenceNumber: Long = 1L,
    val status: String = DocStatus.PENDENTE.name,
    val paymentMethod: String = PaymentMethod.IBAN.name,
    val paymentDetails: String = "",
    val currencyCode: String = CurrencyOption.AOA.code,
    val issuerName: String = "SOFT TECH",
    val issuerTagline: String = "Soluções gráficas e design gráfico",
    val issuerTaxId: String = "",
    val issuerAddress: String = "",
    val issuerPhone: String = "",
    val issuerEmail: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientTaxId: String = "",
    val clientEmail: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val items: List<InvoiceLineItem> = emptyList(),
    val subtotalCents: Long = 0L,
    val discountCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val issuedDateIso: String = "",
    val dueDateIso: String = "",
    val notes: String = "",
    val integrityHash: String = "",
    val verificationCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: DocType get() = DocType.fromRaw(docType)
    val statusEnum: DocStatus get() = DocStatus.fromRaw(status)
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val currency: CurrencyOption get() = CurrencyOption.fromCode(currencyCode)
}

data class QuickServicePreset(
    val title: String,
    val defaultPriceCents: Long
)

val DefaultServicePresets = listOf(
    QuickServicePreset("Design de Logótipo / Identidade Visual", 1500000L),
    QuickServicePreset("Cartões de Visita (1000 un.)", 450000L),
    QuickServicePreset("Impressão Digital / Flyer A5", 350000L),
    QuickServicePreset("Banner / Lona Publicitária", 650000L),
    QuickServicePreset("Gestão e Arte para Redes Sociais", 900000L),
    QuickServicePreset("Serviço de Consultoria Técnica", 500000L)
)

data class ComputedTotals(
    val subtotalCents: Long,
    val discountCents: Long,
    val taxCents: Long,
    val totalCents: Long,
    val normalizedItems: List<InvoiceLineItem>
)

object InvoiceCalculator {
    fun computeTotals(items: List<InvoiceLineItem>): ComputedTotals {
        var subtotal = 0L
        var discount = 0L
        var tax = 0L
        val normalized = items.map { item ->
            val safeQty = item.quantity.coerceAtLeast(0.0)
            val safePrice = item.unitPriceCents.coerceAtLeast(0L)
            val safeDiscPct = item.discountPercent.coerceIn(0L, 100L)
            val safeTaxPct = item.taxRatePercent.coerceIn(0L, 100L)

            val grossCents = (safeQty * safePrice).roundToLong()
            val discCents = (grossCents * safeDiscPct / 100.0).roundToLong()
            val netAfterDisc = (grossCents - discCents).coerceAtLeast(0L)
            val itemTaxCents = (netAfterDisc * safeTaxPct / 100.0).roundToLong()
            val lineTotal = netAfterDisc + itemTaxCents

            subtotal += grossCents
            discount += discCents
            tax += itemTaxCents

            item.copy(
                description = item.description.trim().take(160),
                quantity = safeQty,
                unitPriceCents = safePrice,
                discountPercent = safeDiscPct,
                taxRatePercent = safeTaxPct,
                lineTotalCents = lineTotal
            )
        }
        val total = (subtotal - discount + tax).coerceAtLeast(0L)
        return ComputedTotals(
            subtotalCents = subtotal,
            discountCents = discount,
            taxCents = tax,
            totalCents = total,
            normalizedItems = normalized
        )
    }

    fun formatCents(cents: Long, currencyCode: String): String {
        val currency = CurrencyOption.fromCode(currencyCode)
        val amount = cents / 100.0
        val nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-PT")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val formattedNumber = nf.format(amount)
        return when (currency) {
            CurrencyOption.EUR -> "$formattedNumber €"
            CurrencyOption.AOA -> "$formattedNumber Kz"
            CurrencyOption.MZN -> "$formattedNumber MT"
            CurrencyOption.BRL -> "R$ $formattedNumber"
            CurrencyOption.USD -> "$ $formattedNumber"
        }
    }

    fun resolvePaymentDetails(
        method: PaymentMethod,
        profile: BusinessProfile,
        includeAllAngolanChannels: Boolean = false
    ): String {
        val iban = profile.ibanNumber.ifBlank { DEFAULT_IBAN }
        val payPayEnt = profile.payPayEntity.ifBlank { DEFAULT_PAYPAY_ENTITY }
        val payPayRef = profile.payPayReference.ifBlank { DEFAULT_PAYPAY_REF }
        val unitelEnt = profile.unitelEntity.ifBlank { DEFAULT_UNITEL_ENTITY }
        val unitelRef = profile.unitelReference.ifBlank { DEFAULT_UNITEL_REF }

        if (includeAllAngolanChannels) {
            return listOf(
                "IBAN: $iban",
                "PayPay AO — ENTIDADE: $payPayEnt | REFERÊNCIA: $payPayRef",
                "Unitel Money — ENTIDADE: $unitelEnt | REFERÊNCIA: $unitelRef"
            ).joinToString("\n").take(400)
        }

        return when (method) {
            PaymentMethod.IBAN -> "IBAN: $iban"
            PaymentMethod.PAYPAY_AO -> "PayPay AO • ENTIDADE: $payPayEnt | REFERÊNCIA: $payPayRef"
            PaymentMethod.UNITEL_MONEY -> "Unitel Money • ENTIDADE: $unitelEnt | REFERÊNCIA: $unitelRef"
            PaymentMethod.TRANSFERENCIA -> "Transferência Bancária • IBAN: $iban"
            PaymentMethod.NUMERARIO -> "Pagamento em Numerário"
            PaymentMethod.MULTIBANCO -> "Pagamento por Multibanco / TPA"
            PaymentMethod.CARTAO -> "Pagamento com Cartão"
            PaymentMethod.OUTRO -> "Outro meio de pagamento acordado"
        }.take(400)
    }

    fun generateIntegrityStamp(
        docNumber: String,
        docType: DocType,
        issuerName: String,
        issuerTaxId: String,
        issuedByName: String,
        clientName: String,
        totalCents: Long,
        issuedDateIso: String
    ): Pair<String, String> {
        val rawPayload = "$docNumber|${docType.name}|$issuerName|$issuerTaxId|$issuedByName|$clientName|$totalCents|$issuedDateIso"
        val digest = MessageDigest.getInstance("SHA-256").digest(rawPayload.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        val shortCode = "ST-${hex.substring(0, 4).uppercase()}-${hex.substring(4, 8).uppercase()}"
        return hex to shortCode
    }
}
