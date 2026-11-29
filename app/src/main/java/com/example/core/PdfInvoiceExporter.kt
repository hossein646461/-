package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.InvoiceWithItems
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfInvoiceExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f

    fun generateInvoicePdf(
        context: Context,
        invoiceWithItems: InvoiceWithItems,
        currencyUnit: CurrencyUnit
    ): File {
        val font = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        val boldFont = Typeface.create(font, Typeface.BOLD)
        val invoice = invoiceWithItems.invoice
        val items = invoiceWithItems.items

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val thinBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCCCCC")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val fillHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val fillSubHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F2F2F2")
            style = Paint.Style.FILL
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = boldFont
            textSize = 15f
        }
        val subtitleWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = font
            textSize = 10f
        }
        val boldDarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = boldFont
            textSize = 10.5f
        }
        val normalDarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = font
            textSize = 9.5f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#555555")
            typeface = font
            textSize = 8.5f
        }

        val contentWidth = PAGE_WIDTH - (MARGIN * 2)
        var y = MARGIN

        // Top Header Bar (Black Luxury Header)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 58f, fillHeaderPaint)
        val invoiceTitle = if (invoice.type == "SALE") "صورتحساب فروش کالا و خدمات" else "فاکتور خرید کالا و خدمات"
        drawRtlText(canvas, invoiceTitle, titlePaint, PAGE_WIDTH - MARGIN - 14f, y + 10f, 340)
        drawRtlText(
            canvas,
            "شماره فاکتور: ${PersianFormatters.toPersianDigits(invoice.invoiceNumber)}",
            subtitleWhitePaint,
            MARGIN + 180f,
            y + 12f,
            170,
            align = Layout.Alignment.ALIGN_OPPOSITE
        )
        val dateStr = JalaliCalendar.fromEpochMillis(invoice.dateMillis).formatNumeric(true)
        drawRtlText(
            canvas,
            "تاریخ صدور: $dateStr",
            subtitleWhitePaint,
            MARGIN + 180f,
            y + 32f,
            170,
            align = Layout.Alignment.ALIGN_OPPOSITE
        )
        drawRtlText(
            canvas,
            "دفتر کل | GOD LEDGER",
            subtitleWhitePaint,
            PAGE_WIDTH - MARGIN - 14f,
            y + 34f,
            240
        )

        y += 70f

        // Seller & Buyer Boxes
        val halfWidth = (contentWidth - 10f) / 2f
        val partyBoxHeight = 86f
        // Seller (Right box in RTL)
        val rightBoxLeft = PAGE_WIDTH - MARGIN - halfWidth
        canvas.drawRect(rightBoxLeft, y, PAGE_WIDTH - MARGIN, y + partyBoxHeight, thinBorderPaint)
        canvas.drawRect(rightBoxLeft, y, PAGE_WIDTH - MARGIN, y + 22f, fillSubHeaderPaint)
        drawRtlText(canvas, "مشخصات فروشنده", boldDarkPaint, PAGE_WIDTH - MARGIN - 8f, y + 4f, halfWidth.toInt() - 16)
        drawRtlText(canvas, "نام: ${invoice.sellerName}", normalDarkPaint, PAGE_WIDTH - MARGIN - 8f, y + 28f, halfWidth.toInt() - 16)
        val sellerExtra = buildList {
            if (invoice.sellerEconomicCode.isNotBlank()) add("کد اقتصادی: ${PersianFormatters.toPersianDigits(invoice.sellerEconomicCode)}")
            if (invoice.sellerNationalId.isNotBlank()) add("شناسه ملی: ${PersianFormatters.toPersianDigits(invoice.sellerNationalId)}")
            if (invoice.sellerPhone.isNotBlank()) add("تلفن: ${PersianFormatters.toPersianDigits(invoice.sellerPhone)}")
        }.joinToString("  |  ").ifBlank { "ثبت‌شده در سیستم" }
        drawRtlText(canvas, sellerExtra, mutedPaint, PAGE_WIDTH - MARGIN - 8f, y + 48f, halfWidth.toInt() - 16)

        // Buyer (Left box in RTL)
        canvas.drawRect(MARGIN, y, MARGIN + halfWidth, y + partyBoxHeight, thinBorderPaint)
        canvas.drawRect(MARGIN, y, MARGIN + halfWidth, y + 22f, fillSubHeaderPaint)
        drawRtlText(canvas, "مشخصات خریدار", boldDarkPaint, MARGIN + halfWidth - 8f, y + 4f, halfWidth.toInt() - 16)
        drawRtlText(canvas, "نام: ${invoice.buyerName}", normalDarkPaint, MARGIN + halfWidth - 8f, y + 28f, halfWidth.toInt() - 16)
        val buyerExtra = buildList {
            if (invoice.buyerEconomicCode.isNotBlank()) add("کد اقتصادی: ${PersianFormatters.toPersianDigits(invoice.buyerEconomicCode)}")
            if (invoice.buyerNationalId.isNotBlank()) add("شناسه ملی: ${PersianFormatters.toPersianDigits(invoice.buyerNationalId)}")
            if (invoice.buyerPhone.isNotBlank()) add("تلفن: ${PersianFormatters.toPersianDigits(invoice.buyerPhone)}")
        }.joinToString("  |  ").ifBlank { "—" }
        drawRtlText(canvas, buyerExtra, mutedPaint, MARGIN + halfWidth - 8f, y + 48f, halfWidth.toInt() - 16)

        y += partyBoxHeight + 14f

        // Table Header (RTL columns from right to left)
        val colWidths = floatArrayOf(34f, 185f, 48f, 88f, 76f, contentWidth - 431f)
        val headers = listOf("ردیف", "شرح کالا یا خدمات", "تعداد", "قیمت واحد", "تخفیف", "مبلغ کل")
        val rowHeight = 26f

        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, fillSubHeaderPaint)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, borderPaint)

        var colRight = PAGE_WIDTH - MARGIN
        for (i in headers.indices) {
            val w = colWidths[i]
            val colLeft = colRight - w
            if (i > 0) {
                canvas.drawLine(colRight, y, colRight, y + rowHeight, thinBorderPaint)
            }
            drawRtlText(
                canvas,
                headers[i],
                boldDarkPaint,
                colRight - 5f,
                y + 6f,
                (w - 10f).toInt().coerceAtLeast(10),
                align = if (i == 1) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
            )
            colRight = colLeft
        }
        y += rowHeight

        // Table Rows
        items.take(15).forEachIndexed { idx, item ->
            val h = 26f
            if (y + h > PAGE_HEIGHT - 160f) return@forEachIndexed
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + h, thinBorderPaint)
            val vals = listOf(
                PersianFormatters.toPersianDigits((idx + 1).toString()),
                item.title,
                PersianFormatters.formatNumber(item.quantity),
                PersianFormatters.formatMoney(item.unitPriceToman, currencyUnit, showUnit = false),
                PersianFormatters.formatMoney(item.discountToman, currencyUnit, showUnit = false),
                PersianFormatters.formatMoney(item.lineTotalToman, currencyUnit, showUnit = false)
            )
            var cr = PAGE_WIDTH - MARGIN
            for (i in vals.indices) {
                val w = colWidths[i]
                val cl = cr - w
                if (i > 0) {
                    canvas.drawLine(cr, y, cr, y + h, thinBorderPaint)
                }
                drawRtlText(
                    canvas,
                    vals[i],
                    normalDarkPaint,
                    cr - 5f,
                    y + 6f,
                    (w - 10f).toInt().coerceAtLeast(10),
                    align = if (i == 1) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                )
                cr = cl
            }
            y += h
        }

        y += 14f

        // Totals Summary Box on Left
        val summaryW = 240f
        val summaryH = 92f
        canvas.drawRect(MARGIN, y, MARGIN + summaryW, y + summaryH, borderPaint)
        drawRtlText(
            canvas,
            "جمع کل کالا/خدمات: ${PersianFormatters.formatMoney(invoice.subtotalToman, currencyUnit)}",
            normalDarkPaint,
            MARGIN + summaryW - 10f,
            y + 8f,
            summaryW.toInt() - 20
        )
        drawRtlText(
            canvas,
            "تخفیف کل: ${PersianFormatters.formatMoney(invoice.discountTotalToman, currencyUnit)}",
            normalDarkPaint,
            MARGIN + summaryW - 10f,
            y + 28f,
            summaryW.toInt() - 20
        )
        drawRtlText(
            canvas,
            "مالیات و عوارض (${PersianFormatters.toPersianDigits(invoice.taxPercent.toString())}٪): ${PersianFormatters.formatMoney(invoice.taxAmountToman, currencyUnit)}",
            normalDarkPaint,
            MARGIN + summaryW - 10f,
            y + 48f,
            summaryW.toInt() - 20
        )
        canvas.drawRect(MARGIN, y + 66f, MARGIN + summaryW, y + summaryH, fillHeaderPaint)
        drawRtlText(
            canvas,
            "مبلغ نهایی قابل پرداخت: ${PersianFormatters.formatMoney(invoice.finalAmountToman, currencyUnit)}",
            subtitleWhitePaint,
            MARGIN + summaryW - 10f,
            y + 72f,
            summaryW.toInt() - 20
        )

        // Payment Status & Notes on Right
        val statusText = if (invoice.isPaid) "وضعیت تسویه: پرداخت / تسویه کامل" else "وضعیت تسویه: نسیه (لحاظ در حساب طرف مقابل)"
        drawRtlText(canvas, statusText, boldDarkPaint, PAGE_WIDTH - MARGIN, y + 10f, 270)
        if (invoice.notes.isNotBlank()) {
            drawRtlText(canvas, "توضیحات: ${invoice.notes}", mutedPaint, PAGE_WIDTH - MARGIN, y + 32f, 270)
        }

        // Signature footer
        val footerY = PAGE_HEIGHT - 68f
        canvas.drawLine(MARGIN, footerY, PAGE_WIDTH - MARGIN, footerY, thinBorderPaint)
        drawRtlText(canvas, "مهر و امضای فروشنده", mutedPaint, PAGE_WIDTH - MARGIN - 20f, footerY + 10f, 160)
        drawRtlText(canvas, "مهر و امضای خریدار", mutedPaint, MARGIN + 180f, footerY + 10f, 160)

        document.finishPage(page)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeNumber = invoice.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportDir, "invoice_$safeNumber.pdf")
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        return file
    }

    private fun drawRtlText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        rightX: Float,
        topY: Float,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ) {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(rightX - width, topY)
        layout.draw(canvas)
        canvas.restore()
    }

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun sharePdf(context: Context, file: File) {
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری فاکتور PDF"))
    }

    fun printPdf(context: Context, file: File, jobTitle: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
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
        printManager.print(jobTitle, adapter, null)
    }
}
