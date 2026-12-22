package dev.f0uri.ytmusic.match

import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.model.Track
import kotlin.math.abs
import kotlin.math.min

/**
 * Decides which YouTube video is the track the catalog asked for.
 *
 * Weighting: title 45%, artist 30%, duration 25%. Duration is also a hard gate - a
 * result 30 s off the catalog duration is rejected outright, because that is how
 * "album version" vs "radio edit" vs "10 minute extended mix" gets caught.
 *
 * Nothing is auto-played below [AUTO_PLAY_THRESHOLD]; the caller gets the ranked
 * alternatives and asks the user.
 */
object TrackMatcher {

    const val AUTO_PLAY_THRESHOLD = 0.62
    private const val HARD_REJECT_SCORE = -1.0
    private const val MAX_DURATION_DELTA_SEC = 30

    fun rank(track: Track, candidates: List<MatchCandidate>): List<MatchCandidate> =
        candidates
            .map { it.copy(score = score(track, it)) }
            .filter { it.score > HARD_REJECT_SCORE }
            .sortedByDescending { it.score }

    fun score(track: Track, candidate: MatchCandidate): Double {
        // Live streams and premieres never match a studio track.
        if (candidate.durationSec <= 0) return HARD_REJECT_SCORE

        val delta = if (track.durationSec > 0) abs(candidate.durationSec - track.durationSec) else 0
        if (track.durationSec > 0 && delta > MAX_DURATION_DELTA_SEC) return HARD_REJECT_SCORE

        // Official uploads put the artist in the title too ("Daft Punk - Get Lucky"), which
        // dilutes a plain token overlap against the catalog title. Score both the raw title
        // and the title with the artist's own name removed, and keep the better one.
        val titleScore = maxOf(
            tokenScore(track.title, candidate.title),
            tokenScore(track.title, stripArtist(candidate.title, track.artistName))
        )
        val artistScore = artistScore(track.artistName, candidate)
        val durationScore = when {
            track.durationSec <= 0 -> 0.6
            delta <= 3 -> 1.0
            delta <= 8 -> 0.85
            delta <= 15 -> 0.6
            delta <= 22 -> 0.35
            else -> 0.15
        }
        val queryHasVersionWord = TextNormalizer.normalize(track.title).let { n ->
            listOf("remix", "live", "acoustic", "instrumental", "cover", "demo").any { n.contains(it) }
        }
        val penalty = TextNormalizer.versionPenalty(candidate.title, queryHasVersionWord)

        val base = 0.45 * titleScore + 0.30 * artistScore + 0.25 * durationScore
        return (base - penalty).coerceIn(0.0, 1.0)
    }

    private fun tokenScore(want: String, got: String): Double {
        val a = TextNormalizer.tokens(want)
        val b = TextNormalizer.tokens(got)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.intersect(b).size.toDouble()
        val jaccard = inter / (a.union(b).size.toDouble())
        val containment = inter / a.size.toDouble()
        return (0.5 * jaccard + 0.5 * containment).coerceIn(0.0, 1.0)
    }

    private fun artistScore(artist: String, candidate: MatchCandidate): Double {
        if (artist.isBlank()) return 0.5
        val artistTokens = TextNormalizer.tokens(artist)
        if (artistTokens.isEmpty()) return 0.5

        val uploaderNorm = TextNormalizer.normalize(candidate.uploader)
        val uploaderCoverage =
            artistTokens.count { uploaderNorm.contains(it) }.toDouble() / artistTokens.size
        val titleNorm = TextNormalizer.normalize(candidate.title)
        val titleCoverage =
            artistTokens.count { titleNorm.contains(it) }.toDouble() / artistTokens.size
        val channelBonus =
            if (uploaderNorm.contains("topic") || uploaderNorm.contains("vevo")) 0.05 else 0.0

        // The channel being the artist is the strongest signal there is. The artist name
        // appearing only in the title is weak: that is exactly what a cover looks like.
        return when {
            uploaderCoverage >= 0.999 -> (1.0 + channelBonus).coerceAtMost(1.0)
            uploaderCoverage >= 0.5 -> 0.7 * uploaderCoverage + channelBonus
            titleCoverage >= 0.999 -> 0.45
            else -> 0.3 * titleCoverage
        }
    }

    private fun stripArtist(title: String, artist: String): String {
        if (artist.isBlank()) return title
        var s = title
        for (token in TextNormalizer.tokens(artist)) {
            s = s.replace(Regex("(?i)\\b" + Regex.escape(token) + "\\b"), " ")
        }
        return s
    }
}
