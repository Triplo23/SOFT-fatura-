package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.DocStatus
import com.example.data.ElectronicDocument
import com.example.data.InvoiceCalculator
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

object InvoicePdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val COLOR_NAVY = Color.parseColor("#0A2463")
    private val COLOR_CYAN = Color.parseColor("#0284C7")
    private val COLOR_CRIMSON = Color.parseColor("#C81E1E")
    private val COLOR_GREEN = Color.parseColor("#166534")
    private val COLOR_GREEN_BG = Color.parseColor("#DCFCE7")
    private val COLOR_AMBER = Color.parseColor("#92400E")
    private val COLOR_AMBER_BG = Color.parseColor("#FEF3C7")
    private val COLOR_RED_BG = Color.parseColor("#FEE2E2")
    private val COLOR_INK = Color.parseColor("#0F172A")
    private val COLOR_MUTED = Color.parseColor("#475569")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_ROW_ALT = Color.parseColor("#F8FAFC")
    private val COLOR_CARD_BG = Color.parseColor("#F1F5F9")

    fun suggestedPdfFilename(document: ElectronicDocument): String {
        val safeNumber = document.docNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return "${safeNumber}_${document.verificationCode}.pdf"
    }

    fun generatePdf(
        context: Context,
        document: ElectronicDocument,
        includeBrandLogo: Boolean
    ): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val outFile = File(pdfDir, suggestedPdfFilename(document))

        val pdf = PdfDocument()
        val logoBitmap = if (includeBrandLogo) {
            runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.logo_soft_tech)
            }.getOrNull()
        } else null

        try {
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas

            var y = drawHeader(canvas, document, logoBitmap)
            y = drawParties(canvas, document, y)
            y = drawTableHeader(canvas, y)

            val rowTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 9.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val rowNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 9f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val rowBoldNumPaint = Paint(rowNumPaint).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val altBgPaint = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 0.7f
            }

            document.items.forEachIndexed { index, item ->
                val descWidth = 205
                val staticLayout = StaticLayout.Builder
                    .obtain(item.description, 0, item.description.length, rowTextPaint, descWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.15f)
                    .build()
                val rowHeight = maxOf(24f, staticLayout.height + 12f)

                if (y + rowHeight > PAGE_HEIGHT - 220f) {
                    drawSecurityFooter(canvas, document, pageNumber)
                    drawStatusWatermark(canvas, document)
                    pdf.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = MARGIN
                    y = drawTableHeader(canvas, y)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + rowHeight, altBgPaint)
                }

                canvas.save()
                canvas.translate(MARGIN + 8f, y + 6f)
                staticLayout.draw(canvas)
                canvas.restore()

                val textBaseline = y + 15f
                val qtyStr = if (item.quantity % 1.0 == 0.0) {
                    item.quantity.toLong().toString()
                } else {
                    String.format(Locale.forLanguageTag("pt-PT"), "%.2f", item.quantity)
                }
                canvas.drawText(qtyStr, MARGIN + 258f, textBaseline, rowNumPaint)
                canvas.drawText(
                    InvoiceCalculator.formatCents(item.unitPriceCents, document.currencyCode),
                    MARGIN + 346f,
                    textBaseline,
                    rowNumPaint
                )
                canvas.drawText("${item.discountPercent}%", MARGIN + 392f, textBaseline, rowNumPaint)
                canvas.drawText("${item.taxRatePercent}%", MARGIN + 432f, textBaseline, rowNumPaint)
                canvas.drawText(
                    InvoiceCalculator.formatCents(item.lineTotalCents, document.currencyCode),
                    MARGIN + CONTENT_WIDTH - 8f,
                    textBaseline,
                    rowBoldNumPaint
                )

                y += rowHeight
                canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, linePaint)
            }

            if (y + 215f > PAGE_HEIGHT - MARGIN) {
                drawSecurityFooter(canvas, document, pageNumber)
                drawStatusWatermark(canvas, document)
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = MARGIN
            }

            y += 14f
            drawTotalsAndNotes(canvas, document, y)
            drawSecurityFooter(canvas, document, pageNumber)
            drawStatusWatermark(canvas, document)

            pdf.finishPage(page)
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
        } finally {
            pdf.close()
            logoBitmap?.recycle()
        }
        return outFile
    }

    private fun drawHeader(
        canvas: Canvas,
        doc: ElectronicDocument,
        logoBitmap: Bitmap?
    ): Float {
        val navyPaint = Paint().apply { color = COLOR_NAVY }
        val cyanPaint = Paint().apply { color = COLOR_CYAN }
        canvas.drawRect(0f, 0f, PAGE_WIDTH * 0.72f, 8f, navyPaint)
        canvas.drawRect(PAGE_WIDTH * 0.72f, 0f, PAGE_WIDTH.toFloat(), 8f, cyanPaint)

        var leftY = 26f
        if (logoBitmap != null) {
            val targetWidth = 175f
            val aspect = logoBitmap.height.toFloat() / logoBitmap.width.toFloat().coerceAtLeast(1f)
            val targetHeight = (targetWidth * aspect).coerceAtMost(84f)
            val scaledWidth = targetHeight / aspect
            val destRect = RectF(MARGIN, leftY, MARGIN + scaledWidth, leftY + targetHeight)
            canvas.drawBitmap(logoBitmap, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
            leftY += targetHeight + 6f
        } else {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_NAVY
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(doc.issuerName, MARGIN, leftY + 18f, titlePaint)
            leftY += 24f
            if (doc.issuerTagline.isNotBlank()) {
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 9.5f
                }
                canvas.drawText(doc.issuerTagline, MARGIN, leftY + 10f, subPaint)
                leftY += 16f
            }
        }

        val boxLeft = PAGE_WIDTH - MARGIN - 225f
        val boxRight = PAGE_WIDTH - MARGIN
        val boxTop = 26f
        val boxRect = RectF(boxLeft, boxTop, boxRight, boxTop + 106f)
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(boxRect, 8f, 8f, boxBgPaint)
        canvas.drawRoundRect(boxRect, 8f, 8f, boxBorderPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(doc.typeEnum.labelPt.uppercase(Locale.getDefault()), boxLeft + 12f, boxTop + 19f, badgePaint)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(doc.docNumber, boxLeft + 12f, boxTop + 38f, numPaint)

        val (statusBg, statusFg) = when (doc.statusEnum) {
            DocStatus.PAGO -> COLOR_GREEN_BG to COLOR_GREEN
            DocStatus.PENDENTE -> COLOR_AMBER_BG to COLOR_AMBER
            DocStatus.ANULADO -> COLOR_RED_BG to COLOR_CRIMSON
        }
        val pillRect = RectF(boxLeft + 12f, boxTop + 45f, boxLeft + 88f, boxTop + 62f)
        canvas.drawRoundRect(pillRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusBg })
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = statusFg
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(doc.statusEnum.labelPt.uppercase(Locale.getDefault()), boxLeft + 19f, boxTop + 56.5f, pillTextPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.3f
        }
        val operatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Emissão: ${doc.issuedDateIso}  •  ${doc.paymentMethodEnum.labelPt}", boxLeft + 12f, boxTop + 77f, metaPaint)
        val operatorName = doc.issuedByName.ifBlank { doc.issuerName }.take(28)
        canvas.drawText("Emitido por: $operatorName", boxLeft + 12f, boxTop + 93f, operatorPaint)

        return maxOf(leftY, boxTop + 116f)
    }

    private fun drawParties(canvas: Canvas, doc: ElectronicDocument, startY: Float): Float {
        val gap = 14f
        val cardWidth = (CONTENT_WIDTH - gap) / 2f
        val cardHeight = 98f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        val leftRect = RectF(MARGIN, startY, MARGIN + cardWidth, startY + cardHeight)
        val rightRect = RectF(MARGIN + cardWidth + gap, startY, MARGIN + CONTENT_WIDTH, startY + cardHeight)
        canvas.drawRoundRect(leftRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(leftRect, 6f, 6f, borderPaint)
        canvas.drawRoundRect(rightRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(rightRect, 6f, 6f, borderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.8f
        }

        // Issuer Card
        canvas.drawText("EMITENTE", MARGIN + 10f, startY + 16f, labelPaint)
        canvas.drawText(doc.issuerName.take(36), MARGIN + 10f, startY + 32f, namePaint)
        var iy = startY + 46f
        if (doc.issuerTaxId.isNotBlank()) {
            canvas.drawText("NIF: ${doc.issuerTaxId}", MARGIN + 10f, iy, infoPaint)
            iy += 12f
        }
        if (doc.issuerAddress.isNotBlank()) {
            canvas.drawText(doc.issuerAddress.take(42), MARGIN + 10f, iy, infoPaint)
            iy += 12f
        }
        val contact = listOf(doc.issuerPhone, doc.issuerEmail).filter { it.isNotBlank() }.joinToString(" • ")
        if (contact.isNotBlank()) {
            canvas.drawText(contact.take(44), MARGIN + 10f, iy, infoPaint)
        }

        // Client Card
        val cx = rightRect.left + 10f
        canvas.drawText("CLIENTE / DESTINATÁRIO", cx, startY + 16f, labelPaint)
        canvas.drawText(doc.clientName.take(36), cx, startY + 32f, namePaint)
        var cy = startY + 46f
        if (doc.clientTaxId.isNotBlank()) {
            canvas.drawText("NIF: ${doc.clientTaxId}", cx, cy, infoPaint)
            cy += 12f
        }
        if (doc.clientAddress.isNotBlank()) {
            canvas.drawText(doc.clientAddress.take(42), cx, cy, infoPaint)
            cy += 12f
        }
        val clientContact = listOf(doc.clientPhone, doc.clientEmail).filter { it.isNotBlank() }.joinToString(" • ")
        if (clientContact.isNotBlank()) {
            canvas.drawText(clientContact.take(44), cx, cy, infoPaint)
        }

        return startY + cardHeight + 16f
    }

    private fun drawTableHeader(canvas: Canvas, startY: Float): Float {
        val headerHeight = 24f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
        val rect = RectF(MARGIN, startY, MARGIN + CONTENT_WIDTH, startY + headerHeight)
        canvas.drawRoundRect(rect, 4f, 4f, bgPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightPaint = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT }

        val baseline = startY + 15.5f
        canvas.drawText("DESCRIÇÃO", MARGIN + 8f, baseline, textPaint)
        canvas.drawText("QTD", MARGIN + 258f, baseline, rightPaint)
        canvas.drawText("PREÇO UN.", MARGIN + 346f, baseline, rightPaint)
        canvas.drawText("DESC.", MARGIN + 392f, baseline, rightPaint)
        canvas.drawText("IVA", MARGIN + 432f, baseline, rightPaint)
        canvas.drawText("TOTAL", MARGIN + CONTENT_WIDTH - 8f, baseline, rightPaint)

        return startY + headerHeight
    }

    private fun drawTotalsAndNotes(canvas: Canvas, doc: ElectronicDocument, startY: Float) {
        val notesTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.4f
        }
        val paymentTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val notesTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val leftBoxWidth = 276f
        var ny = startY

        // Payment Details Box (IBAN, PayPay AO, Unitel Money)
        val detailsStr = doc.paymentDetails.ifBlank { doc.paymentMethodEnum.labelPt }
        val paymentLayout = StaticLayout.Builder
            .obtain(detailsStr, 0, detailsStr.length, paymentTextPaint, (leftBoxWidth - 20).toInt())
            .setLineSpacing(0f, 1.18f)
            .build()
        val paymentBoxHeight = 24f + paymentLayout.height + 8f
        val paymentRect = RectF(MARGIN, ny, MARGIN + leftBoxWidth, ny + paymentBoxHeight)
        canvas.drawRoundRect(paymentRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG })
        canvas.drawRoundRect(
            paymentRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )
        canvas.drawRoundRect(
            RectF(MARGIN, ny, MARGIN + 4f, ny + paymentBoxHeight),
            2f,
            2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CYAN }
        )
        canvas.drawText(
            "DADOS DE PAGAMENTO • ${doc.paymentMethodEnum.labelPt.uppercase(Locale.getDefault())}",
            MARGIN + 11f,
            ny + 14f,
            notesTitlePaint
        )
        canvas.save()
        canvas.translate(MARGIN + 11f, ny + 21f)
        paymentLayout.draw(canvas)
        canvas.restore()

        ny += paymentBoxHeight + 10f
        if (doc.dueDateIso.isNotBlank()) {
            canvas.drawText("Vencimento: ${doc.dueDateIso}", MARGIN, ny, notesTitlePaint)
            ny += 12f
        }
        if (doc.notes.isNotBlank()) {
            canvas.drawText("Observações", MARGIN, ny, notesTitlePaint)
            ny += 4f
            val layout = StaticLayout.Builder
                .obtain(doc.notes, 0, doc.notes.length, notesTextPaint, 270)
                .build()
            canvas.save()
            canvas.translate(MARGIN, ny)
            layout.draw(canvas)
            canvas.restore()
        }

        val boxLeft = MARGIN + 290f
        val boxRight = MARGIN + CONTENT_WIDTH
        val totalsBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val totalsBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val boxRect = RectF(boxLeft, startY, boxRight, startY + 102f)
        canvas.drawRoundRect(boxRect, 6f, 6f, totalsBg)
        canvas.drawRoundRect(boxRect, 6f, 6f, totalsBorder)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 9.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        var ty = startY + 20f
        canvas.drawText("Subtotal", boxLeft + 12f, ty, labelPaint)
        canvas.drawText(InvoiceCalculator.formatCents(doc.subtotalCents, doc.currencyCode), boxRight - 12f, ty, valPaint)

        ty += 18f
        canvas.drawText("Descontos", boxLeft + 12f, ty, labelPaint)
        canvas.drawText("- ${InvoiceCalculator.formatCents(doc.discountCents, doc.currencyCode)}", boxRight - 12f, ty, valPaint)

        ty += 18f
        canvas.drawText("Imposto / IVA", boxLeft + 12f, ty, labelPaint)
        canvas.drawText(InvoiceCalculator.formatCents(doc.taxCents, doc.currencyCode), boxRight - 12f, ty, valPaint)

        val totalBar = RectF(boxLeft + 6f, startY + 66f, boxRight - 6f, startY + 96f)
        canvas.drawRoundRect(totalBar, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY })
        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalValPaint = Paint(totalLabelPaint).apply {
            textAlign = Paint.Align.RIGHT
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("TOTAL", boxLeft + 14f, startY + 85f, totalLabelPaint)
        canvas.drawText(
            InvoiceCalculator.formatCents(doc.totalCents, doc.currencyCode),
            boxRight - 14f,
            startY + 85f,
            totalValPaint
        )
    }

    private fun drawSecurityFooter(canvas: Canvas, doc: ElectronicDocument, pageNumber: Int) {
        val footerTop = PAGE_HEIGHT - 86f
        val linePaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN, footerTop, MARGIN + CONTENT_WIDTH, footerTop, linePaint)

        val matrixSize = 42f
        val matrixTop = footerTop + 10f
        val cell = matrixSize / 7f
        val darkPaint = Paint().apply { color = COLOR_NAVY }
        val lightPaint = Paint().apply { color = COLOR_CARD_BG }
        canvas.drawRect(MARGIN, matrixTop, MARGIN + matrixSize, matrixTop + matrixSize, lightPaint)
        val hashBytes = doc.integrityHash.ifBlank { "0123456789abcdef" }
        for (row in 0 until 7) {
            for (col in 0 until 7) {
                val idx = (row * 7 + col) % hashBytes.length
                val ch = hashBytes[idx].code
                val isBorder = row == 0 || row == 6 || col == 0 || col == 6
                if (isBorder || (ch % 2 == 0)) {
                    canvas.drawRect(
                        MARGIN + col * cell,
                        matrixTop + row * cell,
                        MARGIN + (col + 1) * cell,
                        matrixTop + (row + 1) * cell,
                        darkPaint
                    )
                }
            }
        }

        val sealTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 7.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val pagePaint = Paint(monoPaint).apply { textAlign = Paint.Align.RIGHT }
        val tx = MARGIN + matrixSize + 12f
        canvas.drawText(
            "SELO ELETRÓNICO DE INTEGRIDADE  •  CÓDIGO: ${doc.verificationCode}",
            tx,
            matrixTop + 13f,
            sealTitlePaint
        )
        canvas.drawText("SHA-256: ${doc.integrityHash}", tx, matrixTop + 26f, monoPaint)
        val operatorName = doc.issuedByName.ifBlank { doc.issuerName }
        canvas.drawText(
            "Emitido por $operatorName via SoftFatura (${doc.issuerName})",
            tx,
            matrixTop + 39f,
            monoPaint
        )
        canvas.drawText(
            "Pág. $pageNumber",
            MARGIN + CONTENT_WIDTH,
            matrixTop + 39f,
            pagePaint
        )
    }

    private fun drawStatusWatermark(canvas: Canvas, doc: ElectronicDocument) {
        if (doc.statusEnum != DocStatus.ANULADO) return
        canvas.save()
        canvas.rotate(-32f, PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 200, 30, 30)
            textSize = 76f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("ANULADO", PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f, paint)
        canvas.restore()
    }

    fun renderPdfPages(file: File): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                val scale = 2
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val bmp = Bitmap.createBitmap(
                            page.width * scale,
                            page.height * scale,
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(
                            bmp,
                            null,
                            null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                        )
                        bitmaps.add(bmp)
                    }
                }
            }
        }
        return bitmaps
    }

    fun exportPdfToUri(context: Context, pdfFile: File, destinationUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                FileInputStream(pdfFile).use { input ->
                    input.copyTo(output)
                }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun sharePdf(context: Context, file: File, docNumber: String): Boolean {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Documento Eletrónico $docNumber")
            putExtra(Intent.EXTRA_TEXT, "Segue em anexo o documento eletrónico $docNumber.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.share_pdf_title))
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun printPdf(context: Context, file: File, docNumber: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "SoftFatura - $docNumber"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$docNumber.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
