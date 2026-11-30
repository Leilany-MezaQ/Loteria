package com.loteria.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()
    private lateinit var audio: GameAudio

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        audio = GameAudio(this)

        // Musica on/off, voz on/off y volumen segun la pantalla.
        lifecycleScope.launch {
            vm.state.map { Triple(it.musicOn, it.voiceOn, it.phase) }.distinctUntilChanged().collect { (music, voice, phase) ->
                audio.setMusic(music)
                audio.voiceOn = voice
                if (!voice) audio.stopVoice()
                audio.setMusicVolume(if (phase == Phase.PLAYING) 0.22f else 0.55f)
            }
        }

        setContent {
            CompositionLocalProvider(LocalAudio provides audio) { App(vm) }
        }
    }

    override fun onStart() { super.onStart(); audio.onForeground(true) }
    override fun onStop() { audio.onForeground(false); super.onStop() }

    override fun onDestroy() {
        audio.release()
        super.onDestroy()
    }
}

@Composable
fun App(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.phase != Phase.CONNECT) { vm.leave() }

    val screen = when (state.phase) {
        Phase.CONNECT -> 0
        Phase.LOBBY -> 1
        Phase.PLAYING, Phase.FINISHED -> 2
    }
    CompositionLocalProvider(LocalPhotos provides state.photos) {
        Crossfade(targetState = screen, animationSpec = tween(450), label = "screens") { s ->
            when (s) {
                0 -> ConnectScreen(state) { ip, name, avatar, photo -> vm.connect(ip, name, avatar, photo) }
                1 -> LobbyScreen(
                    state,
                    onStart = vm::startGame,
                    onLeave = vm::leave,
                    onToggleMusic = vm::toggleMusic,
                    onAvatar = vm::setAvatar,
                    onName = vm::setName,
                    onPhoto = vm::setPhoto,
                )
                else -> GameScreen(
                    state,
                    onTap = vm::tapCard,
                    onLoteria = vm::shoutLoteria,
                    onLeave = vm::leave,
                    onToggleMusic = vm::toggleMusic,
                    onToggleVoice = vm::toggleVoice,
                    onBackToLobby = vm::backToLobby,
                )
            }
        }
    }
}
