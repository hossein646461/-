package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.DashboardSummary
import java.io.File
import java.io.FileOutputStream

object VisualReportCardGenerator {

    fun generateMonthlyCard(
        context: Context,
        summary: DashboardSummary,
        businessName: String,
        currencyUnit: CurrencyUnit
    ): File {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)

        val font = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        val boldFont = Typeface.create(font, Typeface.BOLD)

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141414")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#333333")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val whiteCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = boldFont
            textSize = 44f
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B0B0")
            typeface = font
            textSize = 28f
        }
        val whiteValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = boldFont
            textSize = 48f
        }
        val blackTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = boldFont
            textSize = 32f
        }
        val blackValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = boldFont
            textSize = 42f
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A8A8A8")
            typeface = font
            textSize = 26f
        }

        val margin = 64f
        val contentW = (width - margin * 2).toInt()
        val today = JalaliCalendar.today()
        val monthTitle = "${JalaliCalendar.monthName(today.month)} ${PersianFormatters.toPersianDigits(today.year.toString())}"

        // Header
        drawRtl(canvas, "گزارش ماهانه دفتر کل", brandPaint, width - margin, 82f, contentW)
        drawRtl(canvas, "$businessName  •  $monthTitle", subPaint, width - margin, 154f, contentW)
        canvas.drawLine(margin, 218f, width - margin, 218f, borderPaint)

        // Hero Net Profit / Loss White Card
        val heroRect = RectF(margin, 260f, width - margin, 470f)
        canvas.drawRoundRect(heroRect, 36f, 36f, whiteCardPaint)
        val profitLabel = if (summary.monthlyProfitToman >= 0) "سود خالص این ماه" else "زیان خالص این ماه"
        drawRtl(canvas, profitLabel, blackTitlePaint, width - margin - 36f, 300f, contentW - 72)
        drawRtl(
            canvas,
            PersianFormatters.formatMoney(summary.monthlyProfitToman, currencyUnit, showPositiveSign = true),
            blackValuePaint,
            width - margin - 36f,
            365f,
            contentW - 72
        )

        // Grid 2x2 metrics
        val gap = 28f
        val boxW = (width - margin * 2 - gap) / 2f
        val boxH = 210f
        val metrics = listOf(
            "درآمد این ماه" to PersianFormatters.formatMoney(summary.monthlyIncomeToman, currencyUnit),
            "هزینه این ماه" to PersianFormatters.formatMoney(summary.monthlyExpenseToman, currencyUnit),
            "موجودی کل نقد و بانک" to PersianFormatters.formatMoney(summary.totalCashAndBankToman, currencyUnit),
            "تعداد کل تراکنش‌ها" to "${PersianFormatters.formatNumber(summary.transactionCount.toLong())} سند"
        )

        metrics.forEachIndexed { idx, (label, value) ->
            val row = idx / 2
            val col = idx % 2
            val left = if (col == 0) width - margin - boxW else margin
            val top = 515f + row * (boxH + gap)
            val rect = RectF(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, 30f, 30f, cardBgPaint)
            canvas.drawRoundRect(rect, 30f, 30f, borderPaint)
            drawRtl(canvas, label, labelPaint, left + boxW - 28f, top + 36f, boxW.toInt() - 56)
            drawRtl(canvas, value, whiteValuePaint.apply { textSize = 36f }, left + boxW - 28f, top + 104f, boxW.toInt() - 56)
        }

        // Bottom Receivables vs Payables bar
        val bottomRect = RectF(margin, 985f, width - margin, 1175f)
        canvas.drawRoundRect(bottomRect, 30f, 30f, cardBgPaint)
        canvas.drawRoundRect(bottomRect, 30f, 30f, borderPaint)
        drawRtl(
            canvas,
            "مجموع طلب‌ها (بدهکاران):  ${PersianFormatters.formatMoney(summary.totalReceivablesToman, currencyUnit)}",
            subPaint.apply { color = Color.WHITE },
            width - margin - 32f,
            1025f,
            contentW - 64
        )
        drawRtl(
            canvas,
            "مجموع بدهی‌ها (بستانکاران):  ${PersianFormatters.formatMoney(summary.totalPayablesToman, currencyUnit)}",
            subPaint.apply { color = Color.parseColor("#CCCCCC") },
            width - margin - 32f,
            1092f,
            contentW - 64
        )

        // Footer watermark
        drawRtl(
            canvas,
            "GOD LEDGER  |  گزارش آفلاین حسابداری شخصی و کسب‌وکار",
            labelPaint,
            width - margin,
            1245f,
            contentW,
            align = Layout.Alignment.ALIGN_CENTER
        )

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "god_ledger_monthly_report.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }

    private fun drawRtl(
        canvas: Canvas,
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

    fun shareImage(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "گزارش مالی ماهانه - دفتر کل | GOD LEDGER")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری در تلگرام، واتساپ و..."))
    }
}
