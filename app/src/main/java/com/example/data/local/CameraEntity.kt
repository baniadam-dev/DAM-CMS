package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CameraProtocol
import com.example.data.model.StreamQuality

data class ResolvedStream(
    val uri: String,
    val fallbackUri: String? = null,
    val isAutoDerived: Boolean = false
)

@Entity(tableName = "cameras")
data class CameraEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val zone: String,
    val protocol: CameraProtocol,
    val streamUrl: String,
    val username: String = "",
    val password: String = "",
    val useTcp: Boolean = true,
    val ptzEndpointUrl: String = "",
    val isMuted: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val streamUrlSd: String = "",
    val streamQuality: StreamQuality = StreamQuality.HD
) {
    fun resolvedStreamUri(): String = resolveCredentialsForUrl(streamUrl)

    fun resolveStreamForQuality(quality: StreamQuality = streamQuality): ResolvedStream {
        val primaryResolved = resolveCredentialsForUrl(streamUrl)
        if (streamUrlSd.isNotBlank()) {
            return if (quality == StreamQuality.SD) {
                ResolvedStream(
                    uri = resolveCredentialsForUrl(streamUrlSd),
                    fallbackUri = primaryResolved,
                    isAutoDerived = false
                )
            } else {
                ResolvedStream(uri = primaryResolved)
            }
        }

        if (protocol != CameraProtocol.RTSP &&
            !streamUrl.trim().startsWith("rtsp", ignoreCase = true)
        ) {
            return ResolvedStream(uri = primaryResolved)
        }

        val derivedRaw = when (quality) {
            StreamQuality.SD -> deriveQualityPathUrl(streamUrl, targetSd = true)
            StreamQuality.HD -> deriveQualityPathUrl(streamUrl, targetSd = false)
        }

        return if (derivedRaw != null && !derivedRaw.equals(streamUrl.trim(), ignoreCase = true)) {
            ResolvedStream(
                uri = resolveCredentialsForUrl(derivedRaw),
                fallbackUri = primaryResolved,
                isAutoDerived = true
            )
        } else {
            ResolvedStream(uri = primaryResolved)
        }
    }

    private fun resolveCredentialsForUrl(sourceUrl: String): String {
        val raw = sourceUrl.trim().replace(" ", "%20")
        val schemeEnd = raw.indexOf("://")
        if (schemeEnd < 0) return raw

        val scheme = raw.substring(0, schemeEnd).lowercase() + "://"
        val afterScheme = raw.substring(schemeEnd + 3)

        val firstSlash = afterScheme.indexOf('/')
        val candidateAt = if (firstSlash >= 0) {
            afterScheme.lastIndexOf('@', startIndex = firstSlash)
        } else {
            afterScheme.lastIndexOf('@')
        }

        if (candidateAt >= 0) {
            val rawUserInfo = afterScheme.substring(0, candidateAt)
            val afterAt = afterScheme.substring(candidateAt + 1)
            val pathStart = afterAt.indexOfAny(charArrayOf('/', '?', '#'))
            val hostPort = if (pathStart >= 0) afterAt.substring(0, pathStart) else afterAt
            val pathSuffix = if (pathStart >= 0) afterAt.substring(pathStart) else ""
            val colonIdx = rawUserInfo.indexOf(':')
            val userPart = if (colonIdx >= 0) rawUserInfo.substring(0, colonIdx) else rawUserInfo
            val passPart = if (colonIdx >= 0) rawUserInfo.substring(colonIdx + 1) else ""
            // Media3 RtspMessageUtil.parseUserInfo requires ':' inside userInfo even if password is empty
            return "$scheme${percentEncodeUserInfo(userPart)}:${percentEncodeUserInfo(passPart)}@$hostPort$pathSuffix"
        }

        // No embedded credentials: separate authority from path/query
        val pathStart = afterScheme.indexOfAny(charArrayOf('/', '?', '#'))
        val authority = if (pathStart >= 0) afterScheme.substring(0, pathStart) else afterScheme
        val pathSuffix = if (pathStart >= 0) afterScheme.substring(pathStart) else ""

        if (username.isBlank()) {
            return "$scheme$authority$pathSuffix"
        }

        val userEnc = percentEncodeUserInfo(username.trim())
        val passEnc = percentEncodeUserInfo(password)
        return "$scheme$userEnc:$passEnc@$authority$pathSuffix"
    }

    fun maskedDisplayUrl(): String {
        val raw = streamUrl.trim()
        val schemeEnd = raw.indexOf("://")
        if (schemeEnd < 0) return raw
        val afterScheme = raw.substring(schemeEnd + 3)
        val pathStart = afterScheme.indexOfAny(charArrayOf('/', '?', '#'))
        val authority = if (pathStart >= 0) afterScheme.substring(0, pathStart) else afterScheme
        val pathSuffix = if (pathStart >= 0) afterScheme.substring(pathStart) else ""
        val lastAt = authority.lastIndexOf('@')
        return if (lastAt >= 0) {
            raw.substring(0, schemeEnd + 3) + "•••@" + authority.substring(lastAt + 1) + pathSuffix
        } else {
            raw
        }
    }

    private fun percentEncodeUserInfo(value: String): String {
        // Avoid double-encoding if user already provided %XX escapes
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length &&
                value[i + 1].isHexDigit() && value[i + 2].isHexDigit()
            ) {
                sb.append(value, i, i + 3)
                i += 3
            } else if (ch.isUnreservedUriChar()) {
                sb.append(ch)
                i++
            } else {
                val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                for (b in bytes) {
                    sb.append('%')
                    sb.append(String.format(java.util.Locale.US, "%02X", b.toInt() and 0xFF))
                }
                i++
            }
        }
        return sb.toString()
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun Char.isUnreservedUriChar(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' ||
            this == '-' || this == '.' || this == '_' || this == '~'

    companion object {
        private val V380_HD_REGEX = Regex("(/live/ch\\d+_)1(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val V380_SD_REGEX = Regex("(/live/ch\\d+_)0(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val STREAM1_REGEX = Regex("(/stream)1(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val STREAM2_REGEX = Regex("(/stream)2(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val SUBTYPE_HD_REGEX = Regex("([?&]subtype=)0(?=$|[&#])", RegexOption.IGNORE_CASE)
        private val SUBTYPE_SD_REGEX = Regex("([?&]subtype=)1(?=$|[&#])", RegexOption.IGNORE_CASE)
        private val HIK_HD_REGEX = Regex("(/Streaming/Channels/\\d+)01(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val HIK_SD_REGEX = Regex("(/Streaming/Channels/\\d+)02(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val HIK_LEGACY_HD_REGEX = Regex("(/h264/ch\\d+/)main(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val HIK_LEGACY_SD_REGEX = Regex("(/h264/ch\\d+/)sub(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val GENERIC_MAIN_REGEX = Regex("(/main)(?=$|[/?#])", RegexOption.IGNORE_CASE)
        private val GENERIC_SUB_REGEX = Regex("(/sub)(?=$|[/?#])", RegexOption.IGNORE_CASE)

        fun deriveQualityPathUrl(rawUrl: String, targetSd: Boolean): String? {
            val trimmed = rawUrl.trim()
            val schemeEnd = trimmed.indexOf("://")
            if (schemeEnd < 0) return null
            val afterScheme = trimmed.substring(schemeEnd + 3)
            val pathStart = afterScheme.indexOfAny(charArrayOf('/', '?'))
            if (pathStart < 0) return null

            val prefix = trimmed.substring(0, schemeEnd + 3 + pathStart)
            val pathAndQuery = trimmed.substring(schemeEnd + 3 + pathStart)

            val replacements = if (targetSd) {
                listOf(
                    V380_HD_REGEX to { m: MatchResult -> "${m.groupValues[1]}0" },
                    HIK_HD_REGEX to { m: MatchResult -> "${m.groupValues[1]}02" },
                    HIK_LEGACY_HD_REGEX to { m: MatchResult -> "${m.groupValues[1]}sub" },
                    SUBTYPE_HD_REGEX to { m: MatchResult -> "${m.groupValues[1]}1" },
                    STREAM1_REGEX to { m: MatchResult -> "${m.groupValues[1]}2" },
                    GENERIC_MAIN_REGEX to { _: MatchResult -> "/sub" }
                )
            } else {
                listOf(
                    V380_SD_REGEX to { m: MatchResult -> "${m.groupValues[1]}1" },
                    HIK_SD_REGEX to { m: MatchResult -> "${m.groupValues[1]}01" },
                    HIK_LEGACY_SD_REGEX to { m: MatchResult -> "${m.groupValues[1]}main" },
                    SUBTYPE_SD_REGEX to { m: MatchResult -> "${m.groupValues[1]}0" },
                    STREAM2_REGEX to { m: MatchResult -> "${m.groupValues[1]}1" },
                    GENERIC_SUB_REGEX to { _: MatchResult -> "/main" }
                )
            }

            for ((regex, transform) in replacements) {
                val match = regex.find(pathAndQuery)
                if (match != null) {
                    return prefix + pathAndQuery.replaceRange(match.range, transform(match))
                }
            }
            return null
        }
    }
}
