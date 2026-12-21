package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.office212.liveglobe.AppState
import com.office212.liveglobe.playback.Radio

// Placeholders, replaced by the sound work (equaliser and effects, background noise, visualiser).
@Composable fun EqualizerScreen(state: AppState, radio: Radio, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("אקולייזר ואפקטים", "Equaliser and effects"), onBack) } }
fun noiseSheet(state: AppState, he: Boolean): SheetSpec = SheetSpec(if (he) "רעש רקע מרגיע" else "Calming background noise", emptyList())
@Composable fun Visualizer(state: AppState, radio: Radio, modifier: Modifier = Modifier) {}
