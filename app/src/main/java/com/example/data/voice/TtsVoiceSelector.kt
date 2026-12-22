package com.example.data.voice

import android.speech.tts.Voice
import com.example.data.model.PreferredLanguage
import com.example.data.model.VoiceGender
import java.util.Locale

data class TtsVoiceDescriptor(
    val name: String,
    val languageTag: String,
    val isOfflineAvailable: Boolean
)

data class TtsSelectionOutcome(
    val matchedVoiceName: String?,
    val fallbackLocaleTag: String,
    val pitchAdjustment: Float,
    val usedFallback: Boolean,
    val notice: String? = null
)

/**
 * Pure selector for choosing the best installed device TTS voice for Urdu/English
 * and Male/Female preference, with reliable fallback when a requested voice is missing.
 */
object TtsVoiceSelector {

    private val FEMALE_HINTS = listOf(
        "female", "woman", "girl", "sara", "amina", "zara", "aoede", "kore", "leda",
        "ur-pk-x-urb", "ur-in-x-ura", "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob", "f0", "wavenet-a", "wavenet-c"
    )
    private val MALE_HINTS = listOf(
        "male", "man", "boy", "ali", "umar", "zain", "puck", "charon", "fenrir", "orus",
        "ur-pk-x-urm", "ur-in-x-urb", "en-us-x-tpd", "en-us-x-iol", "en-us-x-iom", "m0", "wavenet-b", "wavenet-d"
    )

    fun selectBestDescriptor(
        available: List<TtsVoiceDescriptor>,
        language: PreferredLanguage,
        preferredGender: VoiceGender
    ): TtsSelectionOutcome {
        val wantsUrdu = language == PreferredLanguage.URDU || language == PreferredLanguage.ROMAN_URDU
        val targetLangPrefix = if (wantsUrdu) "ur" else "en"
        val fallbackLocale = if (wantsUrdu) "ur-PK" else "en-US"

        val languageMatches = available.filter { desc ->
            val tag = desc.languageTag.lowercase(Locale.ROOT)
            tag == targetLangPrefix || tag.startsWith("$targetLangPrefix-") || tag.startsWith("${targetLangPrefix}_")
        }

        if (languageMatches.isEmpty()) {
            // Fall back to English if Urdu voice pack is not installed on the device
            val englishMatches = available.filter { it.languageTag.lowercase(Locale.ROOT).startsWith("en") }
            val englishBest = pickByGender(englishMatches, preferredGender)
            val pitch = if (englishBest.matchedGender) 1.0f else defaultFallbackPitch(preferredGender)
            return TtsSelectionOutcome(
                matchedVoiceName = englishBest.descriptor?.name,
                fallbackLocaleTag = "en-US",
                pitchAdjustment = pitch,
                usedFallback = true,
                notice = if (wantsUrdu) {
                    "Urdu TTS voice pack is not installed on this device. Live voice call uses cloud Urdu audio; typed fallback uses English voice."
                } else {
                    "Requested ${preferredGender.label.lowercase(Locale.ROOT)} voice not found; using device default."
                }
            )
        }

        // Prefer exact Pakistani Urdu or US English tags first
        val prioritized = languageMatches.sortedByDescending { desc ->
            val tag = desc.languageTag.lowercase(Locale.ROOT)
            when {
                wantsUrdu && tag.contains("pk") -> 3
                !wantsUrdu && tag.contains("us") -> 3
                !wantsUrdu && tag.contains("gb") -> 2
                desc.isOfflineAvailable -> 1
                else -> 0
            }
        }

        val genderResult = pickByGender(prioritized, preferredGender)
        return if (genderResult.matchedGender) {
            TtsSelectionOutcome(
                matchedVoiceName = genderResult.descriptor?.name,
                fallbackLocaleTag = genderResult.descriptor?.languageTag ?: fallbackLocale,
                pitchAdjustment = 1.0f,
                usedFallback = false,
                notice = null
            )
        } else {
            TtsSelectionOutcome(
                matchedVoiceName = genderResult.descriptor?.name,
                fallbackLocaleTag = genderResult.descriptor?.languageTag ?: fallbackLocale,
                pitchAdjustment = defaultFallbackPitch(preferredGender),
                usedFallback = true,
                notice = "Only one ${if (wantsUrdu) "Urdu" else "English"} device voice is installed; tone adjusted for ${preferredGender.label}."
            )
        }
    }

    fun selectBestAndroidVoice(
        voices: Collection<Voice>?,
        language: PreferredLanguage,
        preferredGender: VoiceGender
    ): Pair<Voice?, TtsSelectionOutcome> {
        val voiceList = voices?.toList().orEmpty()
        val descriptors = voiceList.map { voice ->
            TtsVoiceDescriptor(
                name = voice.name.orEmpty(),
                languageTag = voice.locale?.toLanguageTag().orEmpty(),
                isOfflineAvailable = !voice.isNetworkConnectionRequired
            )
        }
        val outcome = selectBestDescriptor(descriptors, language, preferredGender)
        val matched = outcome.matchedVoiceName?.let { target ->
            voiceList.firstOrNull { it.name == target }
        }
        return matched to outcome
    }

    private data class GenderPick(
        val descriptor: TtsVoiceDescriptor?,
        val matchedGender: Boolean
    )

    private fun pickByGender(
        candidates: List<TtsVoiceDescriptor>,
        preferredGender: VoiceGender
    ): GenderPick {
        if (candidates.isEmpty()) return GenderPick(null, matchedGender = false)
        val wantedHints = if (preferredGender == VoiceGender.FEMALE) FEMALE_HINTS else MALE_HINTS
        val oppositeHints = if (preferredGender == VoiceGender.FEMALE) MALE_HINTS else FEMALE_HINTS
        val match = candidates.firstOrNull { desc ->
            val lower = desc.name.lowercase(Locale.ROOT)
            val matchesWanted = wantedHints.any { hint ->
                if (hint == "male") {
                    Regex("""(^|[^a-z])male([^a-z]|$)""").containsMatchIn(lower)
                } else {
                    lower.contains(hint)
                }
            }
            val explicitlyFemale = preferredGender == VoiceGender.MALE && lower.contains("female")
            matchesWanted && !explicitlyFemale && (preferredGender == VoiceGender.FEMALE || oppositeHints.none { it != "male" && lower.contains(it) })
        }
        return if (match != null) {
            GenderPick(match, matchedGender = true)
        } else {
            GenderPick(candidates.first(), matchedGender = false)
        }
    }

    private fun defaultFallbackPitch(preferredGender: VoiceGender): Float =
        if (preferredGender == VoiceGender.MALE) 0.90f else 1.05f
}
