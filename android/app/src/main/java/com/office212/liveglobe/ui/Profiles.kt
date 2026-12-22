package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Profiles

/** Called after the profile changes; the activity rebuilds itself with the new profile's data. Tests leave it empty. */
var onProfileSwitched: (android.content.Context) -> Unit = { ctx -> (ctx as? android.app.Activity)?.recreate() }

/** `.avatar`: a 68dp circle in the profile's colour with its initial in Karantina */
@Composable
fun Avatar(name: String, color: Color?, size: androidx.compose.ui.unit.Dp = 68.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color ?: LG.Raised), contentAlignment = Alignment.Center) {
        Text(name.take(1), style = TextStyle(fontFamily = Karantina, fontSize = (size.value * .59f).sp, lineHeight = (size.value * .6f).sp, color = if (color != null) Color(0xFF141414) else LG.Text))
    }
}

/** "מי מאזין?" (modes.js openProfiles): the main profile and extra ones, each with its own favourites, collections, history, settings and statistics. */
@Composable
fun ProfilesScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    val pr = remember { Profiles(ctx) }
    // the site reloads its page here, so what played stops: the next listener starts with their own sound settings and history
    fun go(id: String) { act.globeOp("stop", null); com.office212.liveglobe.playback.PlayQueue.clear(ctx); pr.switchTo(id); state.home(); onProfileSwitched(ctx) }
    fun switchTo(id: String) {
        if (id == pr.current) { onBack(); return }
        // out of kids mode into a profile that is not a child's: a parent has to agree
        if (state.settings.kids && pr.byId(id)?.kid != true) parentGate(state) { go(id) } else go(id)
    }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("מי מאזין?", "Who's listening?"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter).padding(bottom = 28.dp + LocalFloatPad.current)) {
            Text(tr("לכל פרופיל מועדפים, אוספים, היסטוריה והגדרות משלו.", "Each profile has its own favourites, collections, history and settings."),
                style = T.Small, modifier = Modifier.padding(vertical = 6.dp))
            Spacer(Modifier.height(6.dp))
            val cards = listOf<Profiles.Profile?>(null) + pr.list + (if (state.settings.kids) emptyList() else listOf(Profiles.Profile("+", "", 0, false)))
            cards.chunked(2).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { p ->
                        val m = Modifier.weight(1f).fillMaxHeight()
                        when {
                            p?.id == "+" -> ProfileCard(tr("פרופיל חדש", "New profile"), "", false, m, avatar = {
                                Box(Modifier.size(68.dp).clip(CircleShape).background(LG.Raised), contentAlignment = Alignment.Center) { Ico(Icon.Plus, LG.Text, 32.dp) }
                            }) { newProfile(state, pr, he) { switchTo(it) } }
                            p == null -> ProfileCard(tr("ראשי", "Main"), if (pr.current == "") tr("פעיל עכשיו", "Active now") else "", pr.current == "", m,
                                avatar = { Avatar(if (he) "א" else "M", null) }) { switchTo("") }
                            else -> ProfileCard(p.name, if (p.kid) tr("פרופיל ילדים", "Kids' profile") else if (pr.current == p.id) tr("פעיל עכשיו", "Active now") else "",
                                pr.current == p.id, m, avatar = { Avatar(p.name, Color(p.color)) }) { switchTo(p.id) }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            val cur = pr.byId(pr.current)
            if (cur != null && !state.settings.kids) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(Modifier.padding(top = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("שינוי שם", "Rename"), Icon.Edit, { state.ask(if (he) "שם הפרופיל" else "Profile name", "", cur.name) { pr.rename(cur.id, it); state.profileName = pr.byId(cur.id)?.name ?: "" } })
                    Pill(tr("החלפת צבע", "Change colour"), Icon.Edit, { pr.nextColor(cur.id) })
                    Pill(tr("מחיקת הפרופיל", "Delete the profile"), Icon.Trash, {
                        state.confirm(if (he) "למחוק את הפרופיל \"${cur.name}\" עם כל מה ששמור בו?" else "Delete the profile \"${cur.name}\" and everything saved in it?", if (he) "מחיקה" else "Delete") {
                            act.globeOp("stop", null); com.office212.liveglobe.playback.PlayQueue.clear(ctx); pr.delete(cur.id); state.home(); onProfileSwitched(ctx)
                        }
                    })
                }
            }
            if (!state.settings.kids) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp)).background(LG.Surface).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("לשאול \"מי מאזין?\" בכל פתיחה", "Ask \"Who's listening?\" at every start"), style = T.Name)
                    Text(tr("פעם אחת בכל פעם שהאפליקציה נפתחת", "Once each time the app starts"), style = T.Sub)
                }
                Spacer(Modifier.width(12.dp))
                LgSwitch(pr.askAtOpen, { pr.setAsk(it) }, tr("לשאול בכל פתיחה", "Ask at every start"))
            }
        }
    }
}

/** `.profile`: surface card, a line border (amber when it is the active one), the avatar, the name, a muted line. */
@Composable
private fun ProfileCard(name: String, sub: String, on: Boolean, modifier: Modifier, avatar: @Composable () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)
    Column(modifier.clip(shape).background(LG.Surface).border(1.dp, if (on) LG.Accent else LG.Line, shape).press(onClick, name, shape).padding(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        avatar()
        Text(name, style = T.NameBold.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, style = T.Sub.copy(textAlign = TextAlign.Center), maxLines = 1, minLines = 1)
    }
}

/** "פרופיל חדש": a name (up to 20), then "זה פרופיל לילדים?"; the new profile opens at once, as on the site. */
private fun newProfile(state: AppState, pr: Profiles, he: Boolean, open: (String) -> Unit) {
    state.ask(if (he) "שם הפרופיל" else "Profile name", if (he) "למשל: אבא, נועה, סלון" else "e.g. Dad, Noa, Living room") { name ->
        state.sheet = SheetSpec(if (he) "זה פרופיל לילדים?" else "Is this a kids' profile?", listOf(
            SheetItem(if (he) "כן, רק תוכן לילדים" else "Yes, kids' content only", Icon.Check) { open(pr.create(name, true).id) },
            SheetItem(if (he) "לא" else "No", Icon.User) { open(pr.create(name, false).id) },
        ))
    }
}
