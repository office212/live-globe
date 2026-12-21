package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio

// Placeholders, replaced by the library work (tabs, collections, own stations, import, export, transfer).
@Composable fun LibraryScreen(state: AppState, radio: Radio, act: Actions, tab: Int, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("הספרייה שלי", "My library"), onBack) } }
@Composable fun CollectionScreen(state: AppState, radio: Radio, act: Actions, id: String, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("אוסף", "Collection"), onBack) } }
@Composable fun AddStationScreen(state: AppState, radio: Radio, act: Actions, edit: Station?, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("הוספת תחנה או ערוץ", "Add a station or channel"), onBack) } }
@Composable fun TransferScreen(state: AppState, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("העברה למכשיר אחר", "Move to another device"), onBack) } }
