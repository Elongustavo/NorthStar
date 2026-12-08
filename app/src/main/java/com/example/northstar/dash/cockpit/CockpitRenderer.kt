package com.example.northstar.dash.cockpit

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.northstar.media.NotificationInfoProvider

/**
 * Desenha o menu de cockpit por cima do quadro do mapa (526 × 300, tela redonda).
 * Tudo fica numa faixa central horizontal, que é a parte que o bisel redondo não corta.
 */
object CockpitRenderer {

    private val gold = Color.rgb(232, 182, 72)
    private val textHi = Color.WHITE
    private val textLo = Color.rgb(190, 196, 204)

    private val dimPaint = Paint().apply { color = Color.argb(225, 10, 12, 15) }
    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 36, 42) }
    private val tileSelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(58, 50, 30) }
    private val borderSel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textHi; style = Paint.Style.FILL }
    private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textHi; style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND
    }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold; textSize = 15f; isFakeBoldText = true; textAlign = Paint.Align.CENTER; letterSpacing = 0.15f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textHi; textSize = 17f; isFakeBoldText = true; textAlign = Paint.Align.CENTER
    }
    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textHi; textSize = 24f; isFakeBoldText = true; textAlign = Paint.Align.CENTER
    }
    private val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textLo; textSize = 18f; textAlign = Paint.Align.CENTER
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textLo; textSize = 13f; textAlign = Paint.Align.CENTER
    }

    private val rect = RectF()
    private val path = Path()

    fun draw(canvas: Canvas, w: Int, h: Int) {
        if (!CockpitMenu.isOpen()) return
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), dimPaint)
        when (CockpitMenu.page) {
            CockpitMenu.Page.HOME -> drawHome(canvas, w, h)
            CockpitMenu.Page.MUSIC -> drawMusic(canvas, w, h)
            CockpitMenu.Page.MESSAGES -> drawMessages(canvas, w, h)
        }
    }

    // ── Início: 3 cards lado a lado ──────────────────────────────────────
    private fun drawHome(canvas: Canvas, w: Int, h: Int) {
        val cx = w / 2f; val cy = h / 2f
        canvas.drawText("NORTHSTAR", cx, 52f, headPaint)

        val items = CockpitMenu.homeItems
        val tileW = 118f; val tileH = 112f; val gap = 14f
        val total = items.size * tileW + (items.size - 1) * gap
        var left = cx - total / 2f
        val top = cy - tileH / 2f
        items.forEachIndexed { i, name ->
            val sel = i == CockpitMenu.selected
            rect.set(left, top, left + tileW, top + tileH)
            canvas.drawRoundRect(rect, 16f, 16f, if (sel) tileSelPaint else tilePaint)
            if (sel) canvas.drawRoundRect(rect, 16f, 16f, borderSel)
            val icx = left + tileW / 2f
            val icy = top + 44f
            iconPaint.color = if (sel) gold else textHi
            iconStroke.color = if (sel) gold else textHi
            when (name) {
                "Música" -> drawNote(canvas, icx, icy)
                "Mensagens" -> drawEnvelope(canvas, icx, icy)
                else -> drawPin(canvas, icx, icy, if (sel) tileSelPaint.color else tilePaint.color)
            }
            canvas.drawText(name, icx, top + tileH - 18f, labelPaint)
            left += tileW + gap
        }
        canvas.drawText("lados: escolher · cima/centro: abrir · baixo: fechar", cx, h - 40f, hintPaint)
    }

    // ── Música ───────────────────────────────────────────────────────────
    private fun drawMusic(canvas: Canvas, w: Int, h: Int) {
        val cx = w / 2f; val cy = h / 2f
        canvas.drawText("MÚSICA", cx, 52f, headPaint)
        val np = CockpitMenu.media?.nowPlaying?.value
        if (np == null) {
            canvas.drawText("Nada tocando", cx, cy, bigPaint)
        } else {
            canvas.drawText(fit(np.title.ifBlank { "Sem título" }, bigPaint, w * 0.72f), cx, cy - 8f, bigPaint)
            canvas.drawText(fit(np.artist, midPaint, w * 0.72f), cx, cy + 22f, midPaint)
            val playing = CockpitMenu.media?.isPlaying() ?: false
            canvas.drawText(if (playing) "tocando" else "pausado", cx, cy + 50f, hintPaint)
        }
        canvas.drawText("lados: faixa · cima/centro: play/pause · baixo: voltar", cx, h - 40f, hintPaint)
    }

    // ── Mensagens ────────────────────────────────────────────────────────
    private fun drawMessages(canvas: Canvas, w: Int, h: Int) {
        val cx = w / 2f; val cy = h / 2f
        val list = NotificationInfoProvider.history.value
        if (list.isEmpty()) {
            canvas.drawText("MENSAGENS", cx, 52f, headPaint)
            canvas.drawText("Sem mensagens", cx, cy, bigPaint)
        } else {
            val i = CockpitMenu.messageIndex.coerceIn(0, list.size - 1)
            val m = list[i]
            canvas.drawText("MENSAGENS  ${i + 1}/${list.size}", cx, 52f, headPaint)
            val maxW = w * 0.74f
            val head = if (m.title.isNotBlank()) "${m.app} · ${m.title}" else m.app
            canvas.drawText(fit(head, labelPaint, maxW), cx, cy - 34f, labelPaint)
            wrap(m.text, midPaint, maxW, 3).forEachIndexed { line, s ->
                canvas.drawText(s, cx, cy - 4f + line * 24f, midPaint)
            }
        }
        canvas.drawText("lados: anterior/próxima · baixo: voltar", cx, h - 40f, hintPaint)
    }

    // ── Ícones simples (desenhados, sem depender de fonte) ──────────────
    private fun drawNote(c: Canvas, x: Float, y: Float) {
        c.drawCircle(x - 8f, y + 12f, 7f, iconPaint)
        c.drawLine(x - 1.5f, y + 12f, x - 1.5f, y - 16f, iconStroke)
        c.drawLine(x - 1.5f, y - 16f, x + 12f, y - 10f, iconStroke)
    }

    private fun drawEnvelope(c: Canvas, x: Float, y: Float) {
        rect.set(x - 18f, y - 12f, x + 18f, y + 12f)
        c.drawRoundRect(rect, 3f, 3f, iconStroke)
        path.reset()
        path.moveTo(x - 18f, y - 11f); path.lineTo(x, y + 2f); path.lineTo(x + 18f, y - 11f)
        c.drawPath(path, iconStroke)
    }

    private fun drawPin(c: Canvas, x: Float, y: Float, hole: Int) {
        path.reset()
        path.moveTo(x, y + 18f)
        path.lineTo(x - 11f, y - 2f)
        path.lineTo(x + 11f, y - 2f)
        path.close()
        c.drawPath(path, iconPaint)
        c.drawCircle(x, y - 6f, 12f, iconPaint)
        val keep = iconPaint.color
        iconPaint.color = hole
        c.drawCircle(x, y - 6f, 4.5f, iconPaint)
        iconPaint.color = keep
    }

    // ── Texto ────────────────────────────────────────────────────────────
    private fun fit(s: String, p: Paint, maxW: Float): String {
        if (p.measureText(s) <= maxW) return s
        var end = s.length
        while (end > 0 && p.measureText(s.substring(0, end) + "…") > maxW) end--
        return s.substring(0, end).trimEnd() + "…"
    }

    private fun wrap(s: String, p: Paint, maxW: Float, maxLines: Int): List<String> {
        val words = s.replace('\n', ' ').split(' ').filter { it.isNotBlank() }
        val lines = mutableListOf<String>()
        var cur = ""
        for (word in words) {
            val tryLine = if (cur.isEmpty()) word else "$cur $word"
            if (p.measureText(tryLine) <= maxW) { cur = tryLine; continue }
            if (cur.isNotEmpty()) lines += cur
            cur = word
            if (lines.size == maxLines) break
        }
        if (lines.size < maxLines && cur.isNotEmpty()) lines += cur
        if (lines.size > maxLines) return lines.take(maxLines)
        // Se sobrou texto, marca o fim da última linha com reticências.
        val used = lines.joinToString(" ").length
        if (used < words.joinToString(" ").length && lines.isNotEmpty()) {
            lines[lines.size - 1] = fit(lines.last() + " …", p, maxW)
        }
        return lines.map { fit(it, p, maxW) }
    }
}
