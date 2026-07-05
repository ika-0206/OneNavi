package me.matsumo.onenavi.core.navigation.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 案内セッション中だけ保持する音声案内の出力モード状態。
 */
internal class VoiceAnnouncementOutputModeStore {

    private val _mode = MutableStateFlow(VoiceAnnouncementOutputMode.NORMAL)

    /** 現在の音声案内出力モード。 */
    val mode: StateFlow<VoiceAnnouncementOutputMode> = _mode.asStateFlow()

    /**
     * 次の出力モードへ循環させる。
     *
     * @return 更新後の出力モード
     */
    fun cycle(): VoiceAnnouncementOutputMode {
        val nextMode = _mode.value.next()
        _mode.value = nextMode

        return nextMode
    }

    /**
     * 通常モードへ戻す。
     *
     * @return 実際に値が変わった場合は true
     */
    fun reset(): Boolean = set(VoiceAnnouncementOutputMode.NORMAL)

    /**
     * 出力モードを指定値へ更新する。
     *
     * @param mode 更新後の出力モード
     * @return 実際に値が変わった場合は true
     */
    private fun set(mode: VoiceAnnouncementOutputMode): Boolean {
        val isChanged = _mode.value != mode
        _mode.value = mode

        return isChanged
    }
}
