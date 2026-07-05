package me.matsumo.onenavi.core.navigation.voice

import me.matsumo.onenavi.core.navigation.voice.dispatch.VoiceAnnouncementContent

/**
 * 案内セッション中だけ有効な音声案内の出力モード。
 */
enum class VoiceAnnouncementOutputMode {

    /** チャイムと TTS の両方を再生する通常モード。 */
    NORMAL,

    /** ローカル案内チャイムだけを再生し、TTS は合成も再生もしないモード。 */
    CHIME_ONLY,

    /** チャイムと TTS のどちらも再生しないモード。 */
    MUTED,
    ;

    /** MapControls のボタン押下で遷移する次の出力モード。 */
    internal fun next(): VoiceAnnouncementOutputMode = when (this) {
        NORMAL -> CHIME_ONLY
        CHIME_ONLY -> MUTED
        MUTED -> NORMAL
    }

    /** 出力モードに応じて発話内容を再生可能な形へ変換する。 */
    internal fun applyTo(content: VoiceAnnouncementContent): VoiceAnnouncementContent? = when (this) {
        NORMAL -> content
        CHIME_ONLY -> content.copy(ssml = null)
            .takeIf { filteredContent -> filteredContent.hasOutput }
        MUTED -> null
    }
}
