package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Country

// Placeholders, replaced by the country information work (clock, weather, Wikipedia, neighbours, world clock, hero photo).
@Composable fun CountryInfo(state: AppState, act: Actions, c: Country, modifier: Modifier = Modifier) {}
@Composable fun WorldClockScreen(state: AppState, act: Actions, onBack: () -> Unit) { androidx.compose.foundation.layout.Column { OverlayHead(tr("שעון עולמי", "World clock"), onBack) } }
@Composable fun HeroPhoto(state: AppState, c: Country, modifier: Modifier = Modifier) {}
