package com.xx.wishyouwere.game

import android.media.AudioManager
import android.media.ToneGenerator

object AudioEffects {
    private var toneGen: ToneGenerator? = null
    var isSoundEnabled: Boolean = true

    private fun getToneGen(): ToneGenerator? {
        if (!isSoundEnabled) return null
        if (toneGen == null) {
            runCatching {
                toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
            }
        }
        return toneGen
    }

    fun playPinDropSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_PROP_BEEP, 30)
    }

    fun playCardFlipSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_PROP_PROMPT, 40)
    }

    fun playPostmarkStampSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 60)
    }

    fun playAchievementSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_PROP_ACK, 80)
    }

    fun playHintRevealSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_PROP_BEEP2, 55)
    }

    fun playFuelWarningSfx() {
        if (!isSoundEnabled) return
        getToneGen()?.startTone(ToneGenerator.TONE_SUP_PIP, 75)
    }
}
