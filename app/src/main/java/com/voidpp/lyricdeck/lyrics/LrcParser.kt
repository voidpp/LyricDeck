package com.voidpp.lyricdeck.lyrics

import com.voidpp.lyricdeck.model.LyricLine

object LrcParser {
    private val timestampRegex = Regex("""\[(\d{2}):(\d{2})\.(\d{2,3})\]""")

    fun parse(lrc: String): List<LyricLine> {
        return lrc.lines()
            .flatMap { parseLine(it) }
            .sortedBy { it.timestampMs }
            .filter { it.text.isNotBlank() }
    }

    private fun parseLine(line: String): List<LyricLine> {
        val text = timestampRegex.replace(line, "").trim()
        return timestampRegex.findAll(line).map { match ->
            val minutes = match.groupValues[1].toLong()
            val seconds = match.groupValues[2].toLong()
            val millis = match.groupValues[3].let { cs ->
                if (cs.length == 2) cs.toLong() * 10L else cs.toLong()
            }
            LyricLine(
                timestampMs = minutes * 60_000L + seconds * 1_000L + millis,
                text = text,
            )
        }.toList()
    }
}
