package com.office212.liveglobe.ui

import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Country

/** The country's "more" menu. */
fun countrySheet(state: AppState, act: Actions, c: Country, he: Boolean): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    return SheetSpec(state.countryName(c), listOf(
        SheetItem(l("שיתוף המדינה", "Share this country"), Icon.Share) { act.shareCountry(c) },
    ))
}
