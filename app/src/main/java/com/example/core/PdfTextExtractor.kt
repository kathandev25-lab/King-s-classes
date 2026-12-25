package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Inflater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PdfExtractionResult(
    val fileName: String,
    val title: String,
    val pageCount: Int,
    val extractedText: String,
    val wordCount: Int,
    val isScannedLikely: Boolean,
    val isTextUnreadable: Boolean,
    val rawPdfBytes: ByteArray?,
    val samplePageBitmaps: List<Bitmap>
) {
    val needsAiExtraction: Boolean get() = isScannedLikely || isTextUnreadable
}

object PdfTextExtractor {
    private const val MAX_FILE_BYTES = 15L * 1024L * 1024L // 15 MB safety cap
    private const val MAX_INLINE_PDF_BYTES = 6 * 1024 * 1024 // 6 MB direct Gemini PDF cap
    private const val MAX_EXTRACTED_CHARS = 160_000
    private const val MAX_OCR_SAMPLE_PAGES = 10
    private const val MAX_BITMAP_EDGE = 960

    suspend fun extract(context: Context, uri: Uri): Result<PdfExtractionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val fileName = queryDisplayName(context, uri) ?: "StudyDocument.pdf"
                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_BYTES) {
                            throw IllegalArgumentException("PDF exceeds the 15 MB limit.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IllegalArgumentException("Could not open the selected PDF file.")

                if (rawBytes.size < 8 || !String(rawBytes, 0, 5, Charsets.US_ASCII).startsWith("%PDF-")) {
                    throw IllegalArgumentException("Selected file is not a valid PDF document.")
                }

                // Write to a temporary cache file so PdfRenderer can inspect page count & render bitmaps if needed
                val tempFile = File.createTempFile("ql_pdf_", ".pdf", context.cacheDir)
                try {
                    FileOutputStream(tempFile).use { it.write(rawBytes) }
                    val pageCount = maxOf(1, countPages(tempFile))
                    val extracted = extractTextFromPdfBytes(rawBytes)
                        .replace(Regex("[ \\t\\x0B\\f]+"), " ")
                        .replace(Regex("\\n{3,}"), "\n\n")
                        .trim()
                        .take(MAX_EXTRACTED_CHARS)

                    val words = if (extracted.isBlank()) 0 else extracted.split(Regex("\\s+")).size
                    val minExpectedWords = maxOf(25, pageCount * 20)
                    val isScanned = words < minExpectedWords
                    val isUnreadable = words > 0 && !isReadableText(extracted)

                    // Prefer sending the actual PDF bytes directly to Gemini (<= 6 MB) so custom textbook
                    // fonts, Identity-H CMaps, tables, captions, and scanned pages are read faithfully.
                    val attachRawPdf = rawBytes.size <= MAX_INLINE_PDF_BYTES
                    val bitmaps = if (!attachRawPdf && (isScanned || isUnreadable || words < pageCount * 90)) {
                        renderSpreadPages(tempFile, pageCount, MAX_OCR_SAMPLE_PAGES)
                    } else {
                        emptyList()
                    }

                    val cleanTitle = fileName
                        .removeSuffix(".pdf")
                        .removeSuffix(".PDF")
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                        .take(100)
                        .ifBlank { "Study Document" }

                    PdfExtractionResult(
                        fileName = fileName.take(160),
                        title = cleanTitle,
                        pageCount = pageCount,
                        extractedText = extracted,
                        wordCount = words,
                        isScannedLikely = isScanned,
                        isTextUnreadable = isUnreadable,
                        rawPdfBytes = if (attachRawPdf) rawBytes else null,
                        samplePageBitmaps = bitmaps
                    )
                } finally {
                    tempFile.delete()
                }
            }
        }

    /**
     * Heuristic check to catch broken CIDFont/Identity-H/font-encoded gibberish that naive
     * stream extraction sometimes produces instead of real prose.
     */
    fun isReadableText(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 40) return false
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size < 8) return false

        val vowelRegex = Regex("[aeiouyAEIOUY\\u00C0-\\u024F]")
        var realWordCount = 0
        var singleCharCount = 0
        var totalTokenLen = 0
        var sampleCount = 0

        for (rawTok in tokens) {
            if (sampleCount >= 400) break
            val tok = rawTok.trim('.', ',', ';', ':', '!', '?', '(', ')', '[', ']', '"', '\'', '-', '—', '/')
            if (tok.isEmpty()) continue
            sampleCount++
            totalTokenLen += tok.length
            if (tok.length == 1 && !tok[0].isDigit()) {
                singleCharCount++
            }
            val letterCount = tok.count { it.isLetter() }
            val digitCount = tok.count { it.isDigit() }
            val looksLikeWord = when {
                digitCount == tok.length -> true
                tok.length >= 2 && letterCount.toFloat() / tok.length >= 0.72f -> {
                    tok.length <= 2 || vowelRegex.containsMatchIn(tok)
                }
                else -> false
            }
            if (looksLikeWord) realWordCount++
        }

        if (sampleCount < 6) return false
        val realRatio = realWordCount.toFloat() / sampleCount
        val singleCharRatio = singleCharCount.toFloat() / sampleCount
        val avgLen = totalTokenLen.toFloat() / sampleCount

        val sampleChars = trimmed.take(4000)
        val garbageChars = sampleChars.count { ch ->
            !ch.isLetterOrDigit() && !ch.isWhitespace() &&
                ch !in ".,;:!?()-—/'\"%°+&=*[]{}•–"
        }
        val garbageRatio = garbageChars.toFloat() / maxOf(1, sampleChars.length)

        return realRatio >= 0.58f &&
            singleCharRatio <= 0.30f &&
            garbageRatio <= 0.08f &&
            avgLen in 2.3f..16.0f
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun countPages(file: File): Int = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        }
    }.getOrDefault(1)

    private fun renderSpreadPages(file: File, pageCount: Int, maxPages: Int): List<Bitmap> = runCatching {
        val result = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val total = renderer.pageCount.coerceAtMost(pageCount)
                if (total <= 0) return@use
                val targetCount = minOf(total, maxPages)
                val indices = if (total <= targetCount) {
                    (0 until total).toList()
                } else {
                    (0 until targetCount).map { i ->
                        ((i.toFloat() * (total - 1)) / maxOf(1, targetCount - 1)).toInt()
                    }.distinct()
                }
                for (i in indices) {
                    renderer.openPage(i).use { page ->
                        val scale = minOf(
                            MAX_BITMAP_EDGE.toFloat() / maxOf(1, page.width),
                            MAX_BITMAP_EDGE.toFloat() / maxOf(1, page.height),
                            2f
                        )
                        val width = maxOf(1, (page.width * scale).toInt())
                        val height = maxOf(1, (page.height * scale).toInt())
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bitmap)
                    }
                }
            }
        }
        result
    }.getOrDefault(emptyList())

    /**
     * Lightweight pure-Kotlin PDF stream scanner that inflates FlateDecode streams
     * and extracts readable text from BT..ET text blocks (`Tj`, `TJ`, `'`, `"`).
     */
    private fun extractTextFromPdfBytes(bytes: ByteArray): String {
        val latin = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()
        var searchFrom = 0

        while (true) {
            val streamIdx = latin.indexOf("stream", searchFrom)
            if (streamIdx == -1) break
            var dataStart = streamIdx + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val endStreamIdx = latin.indexOf("endstream", dataStart)
            if (endStreamIdx == -1) break

            val headerWindowStart = maxOf(0, streamIdx - 320)
            val header = latin.substring(headerWindowStart, streamIdx)
            var dataEnd = endStreamIdx
            while (dataEnd > dataStart && (bytes[dataEnd - 1] == '\n'.code.toByte() || bytes[dataEnd - 1] == '\r'.code.toByte())) {
                dataEnd--
            }

            if (dataEnd > dataStart && !header.contains("/Subtype /Image") && !header.contains("/Subtype/Image")) {
                val slice = bytes.copyOfRange(dataStart, dataEnd)
                val contentBytes = if (header.contains("FlateDecode")) {
                    inflateZlib(slice)
                } else {
                    slice
                }
                if (contentBytes != null) {
                    val content = String(contentBytes, Charsets.ISO_8859_1)
                    if (content.contains("BT") && content.contains("ET")) {
                        val parsed = parseTextOperators(content)
                        if (parsed.isNotBlank()) {
                            out.append(parsed).append('\n')
                            if (out.length >= MAX_EXTRACTED_CHARS) break
                        }
                    }
                }
            }
            searchFrom = endStreamIdx + 9
        }
        return out.toString()
    }

    private fun inflateZlib(compressed: ByteArray): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(compressed)
            val output = ByteArrayOutputStream(compressed.size * 2)
            val buffer = ByteArray(4096)
            var total = 0
            val maxInflated = 2 * 1024 * 1024 // guard against zip bombs
            while (!inflater.finished() && !inflater.needsInput()) {
                val count = inflater.inflate(buffer)
                if (count == 0 && inflater.needsDictionary()) break
                if (count <= 0) break
                total += count
                if (total > maxInflated) break
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun parseTextOperators(stream: String): String {
        val sb = StringBuilder()
        var idx = 0
        while (idx < stream.length) {
            val bt = stream.indexOf("BT", idx)
            if (bt == -1) break
            val et = stream.indexOf("ET", bt + 2)
            if (et == -1) break
            val block = stream.substring(bt + 2, et)
            var i = 0
            while (i < block.length) {
                when (block[i]) {
                    '(' -> {
                        val parsed = readPdfLiteralString(block, i)
                        if (parsed.first.isNotEmpty()) {
                            sb.append(parsed.first)
                        }
                        i = parsed.second
                    }
                    '<' -> {
                        if (i + 1 < block.length && block[i + 1] != '<') {
                            val end = block.indexOf('>', i + 1)
                            if (end != -1) {
                                val hex = block.substring(i + 1, end).filter { !it.isWhitespace() }
                                sb.append(decodeHexString(hex))
                                i = end + 1
                            } else {
                                i++
                            }
                        } else {
                            i += 2
                        }
                    }
                    'T' -> {
                        if (i + 1 < block.length && (block[i + 1] == 'd' || block[i + 1] == 'D' || block[i + 1] == '*')) {
                            sb.append('\n')
                            i += 2
                        } else {
                            i++
                        }
                    }
                    '[' -> {
                        val endBracket = block.indexOf(']', i + 1)
                        if (endBracket != -1) {
                            val arraySeg = block.substring(i + 1, endBracket)
                            var j = 0
                            while (j < arraySeg.length) {
                                when (arraySeg[j]) {
                                    '(' -> {
                                        val p = readPdfLiteralString(arraySeg, j)
                                        sb.append(p.first)
                                        j = p.second
                                    }
                                    '-' -> {
                                        val numEnd = (j + 1 until arraySeg.length).firstOrNull {
                                            !arraySeg[it].isDigit() && arraySeg[it] != '.'
                                        } ?: arraySeg.length
                                        val valNum = arraySeg.substring(j, numEnd).toFloatOrNull() ?: 0f
                                        if (valNum < -120f) sb.append(' ')
                                        j = numEnd
                                    }
                                    else -> j++
                                }
                            }
                            sb.append(' ')
                            i = endBracket + 1
                        } else {
                            i++
                        }
                    }
                    else -> i++
                }
            }
            sb.append('\n')
            idx = et + 2
        }
        return sb.toString()
            .replace(Regex("[^\\x09\\x0A\\x0D\\x20-\\x7E\\u00A0-\\u024F]"), "")
            .replace(Regex("[ ]{2,}"), " ")
    }

    private fun readPdfLiteralString(src: String, start: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = start + 1
        var depth = 1
        while (i < src.length && depth > 0) {
            val ch = src[i]
            if (ch == '\\' && i + 1 < src.length) {
                i++
                when (val esc = src[i]) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'b' -> {}
                    'f' -> sb.append(' ')
                    '(', ')', '\\' -> sb.append(esc)
                    in '0'..'7' -> {
                        val octEnd = minOf(src.length, i + 3)
                        val octStr = src.substring(i, octEnd).takeWhile { it in '0'..'7' }
                        val code = octStr.toIntOrNull(8)
                        if (code != null && code in 32..126) sb.append(code.toChar())
                        i += octStr.length - 1
                    }
                    else -> sb.append(esc)
                }
            } else if (ch == '(') {
                depth++
                sb.append(ch)
            } else if (ch == ')') {
                depth--
                if (depth > 0) sb.append(ch)
            } else {
                sb.append(ch)
            }
            i++
        }
        return sb.toString() to i
    }

    private fun decodeHexString(hex: String): String {
        if (hex.length < 2) return ""
        val padded = if (hex.length % 2 == 1) "${hex}0" else hex
        val out = StringBuilder()
        // Detect UTF-16BE BOM
        if (padded.startsWith("FEFF", ignoreCase = true) && padded.length >= 8) {
            var i = 4
            while (i + 3 < padded.length) {
                val code = padded.substring(i, i + 4).toIntOrNull(16) ?: break
                if (code in 32..126 || code in 160..591) out.append(code.toChar())
                i += 4
            }
            return out.toString()
        }
        var i = 0
        while (i + 1 < padded.length) {
            val code = padded.substring(i, i + 2).toIntOrNull(16) ?: break
            if (code in 32..126) out.append(code.toChar())
            i += 2
        }
        return out.toString()
    }
}
