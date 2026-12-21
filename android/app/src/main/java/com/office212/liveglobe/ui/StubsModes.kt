package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import com.office212.liveglobe.AppState
import com.office212.liveglobe.playback.Radio

// Placeholders, replaced by the modes work (statistics, passport, games, car mode, night clock, alarms, profiles).
@Composable fun StatsScreen(state: AppState, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("הסטטיסטיקות שלי", "My statistics"), onBack) } }
@Composable fun PassportScreen(state: AppState, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("הדרכון שלי", "My passport"), onBack) } }
@Composable fun GameScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("משחק ניחושים", "Guessing game"), onBack) } }
@Composable fun CarScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("מצב נהיגה", "Car mode"), onBack) } }
@Composable fun NightClockScreen(state: AppState, radio: Radio, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("שעון לילה", "Night clock"), onBack) } }
@Composable fun AlarmsScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("שעון מעורר ותזכורות", "Alarms and reminders"), onBack) } }
@Composable fun ProfilesScreen(state: AppState, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("מי מאזין?", "Who's listening?"), onBack) } }
