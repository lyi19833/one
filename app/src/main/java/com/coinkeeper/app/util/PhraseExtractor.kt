package com.coinkeeper.app.util

object PhraseExtractor {
    fun extractCandidatePhrases(title: String, content: String): List<String> {
        val raw = "$title $content"
        val segments = raw.split(Regex("[0-9\\s\\p{P}\\p{S}]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }

        val result = LinkedHashSet<String>()
        for (seg in segments) {
            if (seg.length in 3..4) {
                result.add(seg)
            } else if (seg.length > 4) {
                result.add(seg.take(4))
                result.add(seg.takeLast(4))
                var i = 0
                while (i + 4 <= seg.length && result.size < 10) {
                    result.add(seg.substring(i, i + 4))
                    i += 2
                }
                if (result.size < 10) {
                    result.add(seg.take(3))
                }
            } else {
                result.add(seg)
            }
            if (result.size >= 10) break
        }
        return result.toList().take(10)
    }
}
