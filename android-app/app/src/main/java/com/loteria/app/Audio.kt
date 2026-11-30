package com.loteria.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class Sfx { DEAL, PEBBLE, COIN, CARD, WRONG, LOTERIA, PODIUM }

/**
 * Musica de fondo (MediaPlayer), efectos (SoundPool) y la voz del gritón (TextToSpeech en español).
 * Vive en la Activity; las pantallas la usan via LocalAudio.
 */
class GameAudio(context: Context) {

    private val app = context.applicationContext

    private val music: MediaPlayer? = MediaPlayer.create(app, R.raw.musica_loteria)?.apply { isLooping = true }
    private var musicWanted = true
    private var foreground = false
    private var musicVolume = 0.55f

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids: Map<Sfx, Int> = mapOf(
        Sfx.DEAL to pool.load(app, R.raw.sfx_deal, 1),
        Sfx.PEBBLE to pool.load(app, R.raw.sfx_pebble, 1),
        Sfx.COIN to pool.load(app, R.raw.sfx_coin, 1),
        Sfx.CARD to pool.load(app, R.raw.sfx_card, 1),
        Sfx.WRONG to pool.load(app, R.raw.sfx_wrong, 1),
        Sfx.LOTERIA to pool.load(app, R.raw.sfx_loteria, 1),
        Sfx.PODIUM to pool.load(app, R.raw.sfx_podium, 1),
    )

    private var ttsReady = false
    var voiceOn = true
    private val tts: TextToSpeech = TextToSpeech(app) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            configureVoice()
        }
    }

    private fun configureVoice() {
        val mx = Locale("es", "MX")
        val r = tts.setLanguage(mx)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale("es"))
        tts.setSpeechRate(1.05f)
        tts.setPitch(0.9f)
    }

    fun play(s: Sfx, volume: Float = 0.9f) {
        val id = ids[s] ?: return
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    fun speak(text: String) {
        if (!voiceOn || !ttsReady || !foreground) return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gritón")
    }

    fun stopVoice() { if (ttsReady) tts.stop() }

    fun setMusic(on: Boolean) { musicWanted = on; syncMusic() }

    /** Durante el juego la musica baja para que se escuche al gritón. */
    fun setMusicVolume(v: Float) { musicVolume = v; music?.setVolume(v, v) }

    fun onForeground(fg: Boolean) {
        foreground = fg
        if (!fg) stopVoice()
        syncMusic()
    }

    private fun syncMusic() {
        val p = music ?: return
        p.setVolume(musicVolume, musicVolume)
        if (musicWanted && foreground) { if (!p.isPlaying) p.start() } else if (p.isPlaying) p.pause()
    }

    fun release() {
        music?.release()
        pool.release()
        tts.stop()
        tts.shutdown()
    }
}

val LocalAudio = staticCompositionLocalOf<GameAudio?> { null }
