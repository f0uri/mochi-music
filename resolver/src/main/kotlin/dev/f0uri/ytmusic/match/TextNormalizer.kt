package dev.f0uri.ytmusic.match

import java.text.Normalizer
import java.util.Locale

/**
 * YouTube titles are decorated ("Official Video", "(Lyrics)", "HD", "8D Audio") and Arabic
 * titles carry diacritics that Deezer does not send. Both sides are reduced to the same
 * shape before any comparison, otherwise "Get Lucky" never matches "Get Lucky (Official Video)".
 */
object TextNormalizer {

    private val BRACKETED = Regex("[(\u005B\u007B].*?[)\u005D\u007D]")
    private val ARABIC_DIACRITICS = Regex("[\u064B-\u0652\u0670\u0640]")
    private val NOISE = setOf(
        "official", "video", "audio", "music", "lyric", "lyrics", "hd", "hq", "4k", "8k",
        "remastered", "remaster", "visualizer", "visualiser", "explicit", "mv", "m", "v",
        "clip", "clipe", "full", "song", "prod", "feat", "ft", "featuring", "with",
        "the", "a", "an", "and", "of"
    )

    fun normalize(raw: String): String {
        var s = raw.lowercase(Locale.ROOT)
        s = BRACKETED.replace(s, " ")
        s = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        s = ARABIC_DIACRITICS.replace(s, "")
        s = s.replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')
            .replace('\u0649', '\u064A').replace('\u0629', '\u0647')
        s = s.replace(Regex("[^\\p{L}\\p{N}\\s]+"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    fun tokens(raw: String): Set<String> =
        normalize(raw).split(' ').filter { it.isNotEmpty() && it !in NOISE }.toSet()

    /** Words that mean this is not the studio track, unless the query asked for them. */
    private val VERSION_PENALTIES = listOf(
        "cover", "karaoke", "instrumental", "remix", "nightcore", "slowed", "reverb",
        "sped up", "speed up", "8d", "bass boosted", "reaction", "tutorial", "lesson",
        "live", "concert", "acoustic", "demo", "1 hour", "loop", "extended"
    )

    fun versionPenalty(title: String, queryHasVersionWord: Boolean): Double {
        if (queryHasVersionWord) return 0.0
        val n = normalize(title)
        var penalty = 0.0
        for (w in VERSION_PENALTIES) if (n.contains(w)) penalty += 0.12
        return penalty.coerceAtMost(0.6)
    }
}
