package com.example.guide

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream

object HowToPlayPdfGenerator {

    private const val PAGE_WIDTH = 595   // A4 points
    private const val PAGE_HEIGHT = 842  // A4 points
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)

    suspend fun writeGuidePdfToUri(
        context: Context,
        language: GuideLanguage,
        uri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val outStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file"))
            outStream.use { stream ->
                generatePdf(context, language, stream)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generatePdf(
        context: Context,
        language: GuideLanguage,
        outputStream: OutputStream
    ) {
        val guide = HowToPlayContent.guideFor(language)
        val document = PdfDocument()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 240, 224)
            textSize = 11f
        }
        val noticePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 53, 15)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 93, 46) // TerracottaPrimary
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 33, 27)
            textSize = 10.5f
        }
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(109, 90, 74)
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 100, 88)
            textSize = 9f
        }

        val terracottaFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(198, 93, 46) }
        val creamCardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 250, 242) }
        val noticeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 243, 205) }
        val borderStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(228, 205, 178)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        fun drawFooter(c: Canvas, num: Int) {
            val footerText = "${guide.footerNote} (${guide.language.nativeName})  •  Page $num"
            c.drawText(footerText, MARGIN, PAGE_HEIGHT - 18f, footerPaint)
        }

        fun startNewPage() {
            drawFooter(canvas, pageNumber)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
        }

        // Top Header Banner
        val headerRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + 66f)
        canvas.drawRoundRect(headerRect, 12f, 12f, terracottaFill)
        val titleLayout = buildStaticLayout(guide.mainTitle, titlePaint, (CONTENT_WIDTH - 28f).toInt())
        canvas.save()
        canvas.translate(MARGIN + 14f, y + 10f)
        titleLayout.draw(canvas)
        canvas.restore()

        val subLayout = buildStaticLayout(guide.subtitle, subtitlePaint, (CONTENT_WIDTH - 28f).toInt())
        canvas.save()
        canvas.translate(MARGIN + 14f, y + 14f + titleLayout.height)
        subLayout.draw(canvas)
        canvas.restore()
        y += 76f

        // Fair Play Banner
        val noticeLayout = buildStaticLayout(guide.fairPlayNotice, noticePaint, (CONTENT_WIDTH - 24f).toInt())
        val noticeHeight = noticeLayout.height + 16f
        val noticeRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + noticeHeight)
        canvas.drawRoundRect(noticeRect, 8f, 8f, noticeFill)
        canvas.drawRoundRect(noticeRect, 8f, 8f, borderStroke)
        canvas.save()
        canvas.translate(MARGIN + 12f, y + 8f)
        noticeLayout.draw(canvas)
        canvas.restore()
        y += noticeHeight + 12f

        // Sections with illustrations
        guide.sections.forEach { section ->
            val secTitleLayout = buildStaticLayout(section.title, sectionTitlePaint, (CONTENT_WIDTH - 24f).toInt())
            val secBodyLayout = buildStaticLayout(section.body, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
            val captionLayout = buildStaticLayout(section.imageCaption, captionPaint, (CONTENT_WIDTH - 24f).toInt())

            val bitmap = decodeScaledBitmap(context, section.imageResId, maxWidth = 360)
            val imgDrawW = if (bitmap != null) (CONTENT_WIDTH - 24f).coerceAtMost(280f) else 0f
            val imgDrawH = if (bitmap != null && bitmap.width > 0) {
                (imgDrawW * bitmap.height.toFloat() / bitmap.width.toFloat()).coerceAtMost(145f)
            } else 0f

            val cardHeight = 14f + secTitleLayout.height + 6f +
                (if (bitmap != null) imgDrawH + 4f + captionLayout.height + 8f else 0f) +
                secBodyLayout.height + 14f

            if (y + cardHeight > PAGE_HEIGHT - 36f) {
                startNewPage()
            }

            val cardRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + cardHeight)
            canvas.drawRoundRect(cardRect, 10f, 10f, creamCardFill)
            canvas.drawRoundRect(cardRect, 10f, 10f, borderStroke)

            var curY = y + 12f
            canvas.save()
            canvas.translate(MARGIN + 12f, curY)
            secTitleLayout.draw(canvas)
            canvas.restore()
            curY += secTitleLayout.height + 6f

            if (bitmap != null) {
                val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
                val actualW = (imgDrawH * aspect).coerceAtMost(CONTENT_WIDTH - 24f)
                val imgLeft = MARGIN + (CONTENT_WIDTH - actualW) / 2f
                val dest = RectF(imgLeft, curY, imgLeft + actualW, curY + imgDrawH)
                canvas.drawBitmap(bitmap, null, dest, null)
                canvas.drawRect(dest, borderStroke)
                bitmap.recycle()
                curY += imgDrawH + 4f

                canvas.save()
                canvas.translate(MARGIN + 12f, curY)
                captionLayout.draw(canvas)
                canvas.restore()
                curY += captionLayout.height + 8f
            }

            canvas.save()
            canvas.translate(MARGIN + 12f, curY)
            secBodyLayout.draw(canvas)
            canvas.restore()

            y += cardHeight + 12f
        }

        // Quick Score Table
        val tableHeaderLayout = buildStaticLayout(guide.scoreTableTitle, sectionTitlePaint, (CONTENT_WIDTH - 24f).toInt())
        val rowLayouts = guide.scoreTableRows.map { (k, v) ->
            buildStaticLayout("$k  →  $v", bodyPaint, (CONTENT_WIDTH - 28f).toInt())
        }
        val tableHeight = 14f + tableHeaderLayout.height + 8f + rowLayouts.sumOf { it.height + 6 } + 10f
        if (y + tableHeight > PAGE_HEIGHT - 36f) {
            startNewPage()
        }

        val tableRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + tableHeight)
        canvas.drawRoundRect(tableRect, 10f, 10f, creamCardFill)
        canvas.drawRoundRect(tableRect, 10f, 10f, borderStroke)

        var ty = y + 12f
        canvas.save()
        canvas.translate(MARGIN + 12f, ty)
        tableHeaderLayout.draw(canvas)
        canvas.restore()
        ty += tableHeaderLayout.height + 8f

        rowLayouts.forEach { rl ->
            canvas.save()
            canvas.translate(MARGIN + 14f, ty)
            rl.draw(canvas)
            canvas.restore()
            ty += rl.height + 6f
        }

        drawFooter(canvas, pageNumber)
        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.08f)
            .setIncludePad(false)
            .build()
    }

    private fun decodeScaledBitmap(context: Context, resId: Int, maxWidth: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            var sample = 1
            while (opts.outWidth / sample > maxWidth * 2) {
                sample *= 2
            }
            val loadOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(context.resources, resId, loadOpts)
        } catch (_: Throwable) {
            null
        }
    }
}
