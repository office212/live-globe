package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import com.office212.liveglobe.AppState
import com.office212.liveglobe.playback.Radio

// Placeholders for screens being written in this pass.
@Composable fun HomeFeed(state: AppState, radio: Radio, act: Actions) {}
fun moreSheet(state: AppState, act: Actions, he: Boolean): SheetSpec = SheetSpec(if (he) "עוד" else "More", emptyList())
fun globeSheet(state: AppState, act: Actions, he: Boolean): SheetSpec = SheetSpec(if (he) "הגלובוס" else "The globe", emptyList())
@Composable fun MultiView(state: AppState, radio: Radio, act: Actions) {}
@Composable fun QrOverlay(state: AppState, s: com.office212.liveglobe.data.Station, act: Actions) {}
@Composable fun AboutScreen(state: AppState, onBack: () -> Unit) { OverlayHead(tr("אודות", "About"), onBack) }
@Composable fun WhatsNewScreen(state: AppState, onBack: () -> Unit) { OverlayHead(tr("מה חדש", "What's new"), onBack) }
@Composable fun ShortcutsScreen(state: AppState, onBack: () -> Unit) { OverlayHead(tr("קיצורי מקלדת", "Keyboard shortcuts"), onBack) }
@Composable fun HomeEditorScreen(state: AppState, onBack: () -> Unit) { OverlayHead(tr("עריכת דף הבית", "Edit the home page"), onBack) }
@Composable fun NearMeScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) { OverlayHead(tr("קרוב אליי", "Near me"), onBack) }
@Composable fun ExploreScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) { OverlayHead(tr("מצב חקירה", "Explore mode"), onBack) }
@Composable fun OnboardingScreen(state: AppState, act: Actions, onBack: () -> Unit) { OverlayHead(tr("ברוכים הבאים", "Welcome"), onBack) }
