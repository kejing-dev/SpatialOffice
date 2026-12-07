package io.embodit.spatialoffice.ui.home

import android.content.Intent
import io.embodit.spatialoffice.ui.noKeyFocus
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import io.embodit.spatialoffice.ui.tr
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SideNavigation
import com.pico.spatial.ui.design.SideNavigationItem
import com.pico.spatial.ui.design.TitleBar
import io.embodit.spatialoffice.R
import io.embodit.spatialoffice.core.files.FileKind
import io.embodit.spatialoffice.platform.Graph
import io.embodit.spatialoffice.platform.HomePage
import io.embodit.spatialoffice.platform.PickerActivity
import io.embodit.spatialoffice.platform.TAG
import io.embodit.spatialoffice.platform.Win
import io.embodit.spatialoffice.ui.SecondaryButton
import io.embodit.spatialoffice.ui.Txt
import io.embodit.spatialoffice.ui.WindowFrame
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** W0 home (Planar 1120 × 800 dp): side navigation with five destinations and the page of the selected one. */
@Composable
fun HomeWindow() {
    WindowFrame(Win.HOME) { graph ->
        Row(Modifier.fillMaxSize()) {
            SideNavigation(
                modifier = Modifier.width(316.dp).fillMaxHeight(),
                header = {
                    Box(Modifier.fillMaxWidth().height(96.dp).padding(start = 8.dp, top = 31.dp, bottom = 31.dp), contentAlignment = Alignment.CenterStart) {
                        Txt(tr(R.string.app_name), "home/nav-title", style = PicoTheme.typography.titleLarge, weight = FontWeight.Bold)
                    }
                },
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NavItem(graph, HomePage.RECENT, R.drawable.ic_history, R.string.nav_recent)
                    NavItem(graph, HomePage.BROWSE, R.drawable.ic_folder, R.string.nav_browse)
                    NavItem(graph, HomePage.NEW, R.drawable.ic_plus, R.string.nav_new)
                    // v0.2.5: only when this build can connect to a service at all (a client id was put in)
                    if (graph.accounts.shown.isNotEmpty()) NavItem(graph, HomePage.ACCOUNT, R.drawable.ic_cloud, R.string.nav_account)
                    NavItem(graph, HomePage.SETTINGS, R.drawable.ic_pico_settings_fill, R.string.nav_settings)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                // v0.7.3 (QA #19 q19-2): the settings page is one fixed screen with [Quit app] at its foot; the line
                // about the file just shown is not drawn there (it pushed About and the legal line out of the window).
                // It is back on the other pages, which scroll, until it is dismissed or its 30 s are up.
                BackHintTimer(graph)
                if (graph.homePage != HomePage.SETTINGS) BackHintBar(graph)
                when (graph.homePage) {
                    HomePage.RECENT -> RecentPage(graph)
                    HomePage.BROWSE -> BrowsePage(graph)
                    HomePage.NEW -> NewPage(graph)
                    HomePage.ACCOUNT -> if (graph.accounts.shown.isNotEmpty()) AccountPage(graph) else RecentPage(graph)
                    HomePage.SETTINGS -> SettingsPage(graph)
                }
            }
        }
        HomeOverlays(graph)
    }
}

@Composable
private fun NavItem(graph: Graph, page: HomePage, icon: Int, label: Int) {
    SideNavigationItem(
        selected = graph.homePage == page,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        modifier = Modifier.heightIn(min = 56.dp).noKeyFocus().clickable { graph.homePage = page; Log.i(TAG, "PAGE $page") },
        leading = { Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp)) },
    ) {
        Txt(tr(label), "home/nav", style = PicoTheme.typography.titleMedium)
    }
}

/** Title bar of a home page: bold title, optional one-line subtitle under it, optional trailing action. */
@Composable
internal fun PageHeader(title: String, subtitle: String? = null, tag: String, trailing: (@Composable () -> Unit)? = null) {
    TitleBar(
        modifier = Modifier.fillMaxWidth(),
        title = {
            Column(Modifier.padding(end = 8.dp)) {
                Txt(title, "$tag/title", style = PicoTheme.typography.titleLarge, weight = FontWeight.Bold)
                if (subtitle != null) Txt(subtitle, "$tag/subtitle", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 2)
            }
        },
        trailingActions = { trailing?.invoke() },
    )
}

@Composable
internal fun PageBody(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, bottom = 24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
internal fun GroupLabel(text: String, tag: String) {
    Txt(text, "$tag/group", style = PicoTheme.typography.labelLarge, color = PicoTheme.colorScheme.labelSecondary, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

/** 48 dp tile for a file kind: the app's own shapes (lines / grid / frame), never a letter on a colour. */
@Composable
internal fun FileTile(kind: FileKind, folder: Boolean = false) {
    val drawable = when {
        folder -> null
        kind == FileKind.DOC -> R.drawable.file_doc
        kind.editor == FileKind.SHEET -> R.drawable.file_sheet
        kind == FileKind.SLIDES -> R.drawable.file_slides
        else -> null
    }
    if (drawable != null) Image(painter = painterResource(drawable), contentDescription = null, modifier = Modifier.size(48.dp))
    else Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(PicoTheme.colorScheme.fillSecondary), contentAlignment = Alignment.Center) {
        Icon(painter = painterResource(if (folder) R.drawable.ic_folder else R.drawable.ic_article), contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun kindLabel(kind: FileKind): String = tr(
    when (kind) {
        FileKind.DOC -> R.string.meta_doc
        FileKind.SHEET, FileKind.CSV -> R.string.meta_sheet
        FileKind.SLIDES -> R.string.meta_slides
        FileKind.PDF -> R.string.meta_pdf
        FileKind.IMAGE -> R.string.meta_image
        FileKind.HTML -> R.string.meta_html
        else -> R.string.meta_text
    },
)

@Composable
internal fun timeLabel(time: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = time }
    val hm = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(time))
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    now.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> tr(R.string.today) + " " + hm
        yesterday -> tr(R.string.yesterday) + " " + hm
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(time))
    }
}

/** One file or folder row. File names may be long: they wrap to two lines and are logged if still cut. */
@Composable
internal fun FileRow(name: String, meta: String, kind: FileKind, folder: Boolean = false, tag: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Txt(name, "$tag/name", style = PicoTheme.typography.titleMedium, maxLines = 2) },
        supportingContent = { Txt(meta, "$tag/meta", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 2) },
        leadingContent = { FileTile(kind, folder) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).noKeyFocus().clickable(onClick = onClick),
    )
}

@Composable
private fun RecentPage(graph: Graph) {
    val context = LocalContext.current
    LaunchedEffect(graph.filesVersion) { graph.recents.prune() }
    PageHeader(tr(R.string.nav_recent), tr(R.string.recent_sub), "recent") {
        SecondaryButton(tr(R.string.open_file), "recent/open", icon = R.drawable.ic_folder, onClick = {
            runCatching { context.startActivity(Intent(context, PickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { graph.say(Win.HOME, graph.str(R.string.picker_none)) }
        })
    }
    PageBody {
        val all = graph.recents.items
        // v0.2.5: files that are open right now say so; clicking one brings its window to the front
        val openKeys = graph.sessions.map { it.ref.key }.toSet()
        val openMark = " · " + tr(R.string.open_now)
        val items = all.filter { it.cloud == null }
        // a cloud file is listed only while its service is offered: in a build without that drive its row could not open it (v0.2.7)
        val offeredNow = graph.accounts.shown
        val cloudItems = all.filter { r -> r.cloud != null && (r.ref() as? io.embodit.spatialoffice.platform.FileRef.Cloud)?.let { io.embodit.spatialoffice.core.cloud.CloudCatalog.listsRecent(offeredNow, it.provider) } == true }
        GroupLabel(tr(R.string.group_device), "recent")
        if (items.isEmpty()) {
            InfoRow(R.drawable.ic_info_circle, tr(R.string.recent_empty), tr(R.string.first_hint), "recent/empty")
        } else {
            items.take(6).forEach { r ->
                FileRow(r.name, kindLabel(r.kind) + " · " + r.display.substringBeforeLast('/', "").ifEmpty { r.display } + " · " + timeLabel(r.time) + (if (r.ref().key in openKeys) openMark else ""), r.kind, tag = "recent/row") { graph.open(r.ref()) }
            }
        }
        // few files (or none): the three new-file cards right here, so the page is a start page and not a mostly empty one (q1-6)
        if (items.size <= 3) {
            GroupLabel(tr(R.string.group_quick_new), "recent")
            // without the cloud group under it (this build offers no drive) the cards are taller, so the page is not half empty
            // v0.7.0: the home window is 60 dp higher (Settings › My name); the cards take that height, so the page stays as full as it was
            QuickNewRow(graph, cover = if (graph.accounts.shown.isEmpty()) 208.dp else 156.dp)
        }
        if (!graph.settings.value.hintSeen && items.isNotEmpty()) LaunchedEffect(Unit) { graph.settings.update { it.copy(hintSeen = true) } }
        // cloud files only where a drive can be connected in this build; otherwise the page does not mention them
        val offered = graph.accounts.shown.isNotEmpty()
        if (offered || cloudItems.isNotEmpty()) GroupLabel(tr(R.string.group_cloud), "recent")
        if (cloudItems.isNotEmpty()) cloudItems.take(4).forEach { r ->
            FileRow(r.name, kindLabel(r.kind) + " · " + r.display.substringBefore(" › ") + " · " + timeLabel(r.time), r.kind, tag = "recent/cloud-row") { graph.open(r.ref()) }
        } else if (offered) InfoRow(R.drawable.ic_cloud, tr(if (graph.accounts.anyConnected) R.string.cloud_recent_none else R.string.cloud_none), null, "recent/cloud")
        Spacer(Modifier.height(4.dp))
        InfoRow(R.drawable.ic_info_circle, tr(R.string.entry_head), tr(R.string.entry_sub), "recent/entry")
    }
}

/** A non-clickable note row: icon, one bold line, optional explanation. */
@Composable
internal fun InfoRow(icon: Int, head: String, sub: String?, tag: String, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp), tint = PicoTheme.colorScheme.labelSecondary)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 12.dp)) {
            Txt(head, "$tag/head", style = PicoTheme.typography.bodyLarge, maxLines = 3)
            if (sub != null) Txt(sub, "$tag/sub", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 4)
        }
        trailing?.invoke()
    }
}

/**
 * K1 (QA #15): after a rehearsal / spread the home window is in front and the file just shown stands beside it on the
 * circle around the user; this line says which side, until the user goes to that window, closes it, or 30 s pass.
 */
/** The 30 s of [BackHintBar], kept while a page without the line (Settings) is shown, so going there does not restart them. */
@Composable
private fun BackHintTimer(graph: Graph) {
    val h = graph.backHint ?: return
    LaunchedEffect(h.at) { kotlinx.coroutines.delay(30_000); if (graph.backHint?.at == h.at) graph.backHint = null }
}

@Composable
private fun BackHintBar(graph: Graph) {
    val h = graph.backHint ?: return
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp).clip(RoundedCornerShape(16.dp)).background(PicoTheme.colorScheme.fillSecondary)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painter = painterResource(if (h.right) R.drawable.ic_arrow_right else R.drawable.ic_arrow_left), contentDescription = null, modifier = Modifier.size(28.dp))
        Txt(tr(if (h.right) R.string.back_hint_right else R.string.back_hint_left, h.name), "home/back-hint", Modifier.weight(1f).padding(horizontal = 12.dp), style = PicoTheme.typography.bodyLarge, maxLines = 2)
        SecondaryButton(tr(R.string.back_hint_ok), "home/back-hint-ok", onClick = { graph.backHint = null })
    }
}

@Composable
private fun NewPage(graph: Graph) {
    PageHeader(tr(R.string.nav_new), tr(R.string.new_sub), "new")
    val context = LocalContext.current
    PageBody {
        QuickNewRow(graph, cover = 192.dp, top = 8.dp) // v0.7.0: +60 dp with the window
        // v0.6.0 (d26 / p27): a row of templates under the document and presentation cards
        GroupLabel(tr(R.string.tpl_group), "new/tpl")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(224.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(
                    io.embodit.spatialoffice.core.templates.DocTemplate.MEETING to R.string.tpl_meeting, io.embodit.spatialoffice.core.templates.DocTemplate.WEEKLY to R.string.tpl_weekly,
                    io.embodit.spatialoffice.core.templates.DocTemplate.PROPOSAL to R.string.tpl_proposal, io.embodit.spatialoffice.core.templates.DocTemplate.RESUME to R.string.tpl_resume,
                ).forEach { (t, label) -> TemplateButton(tr(label), R.drawable.file_doc, "new/tpl-${t.name.lowercase()}") { graph.newFile(FileKind.DOC, t) } }
            }
            Spacer(Modifier.width(224.dp))
            Column(Modifier.width(224.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(
                    io.embodit.spatialoffice.core.templates.DeckTemplate.REPORT to R.string.tpl_report, io.embodit.spatialoffice.core.templates.DeckTemplate.PITCH to R.string.tpl_pitch,
                    io.embodit.spatialoffice.core.templates.DeckTemplate.DARK to R.string.tpl_dark,
                ).forEach { (t, label) -> TemplateButton(tr(label), R.drawable.file_slides, "new/tpl-${t.name.lowercase()}") { graph.newFile(FileKind.SLIDES, t) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        Txt(tr(R.string.new_note), "new/note", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 3)
        Spacer(Modifier.height(4.dp))
        // the other way to start: a file that already exists
        InfoRow(R.drawable.ic_folder, tr(R.string.new_open_head), tr(R.string.new_open_sub), "new/open") {
            SecondaryButton(tr(R.string.open_file), "new/open", icon = R.drawable.ic_folder, onClick = {
                runCatching { context.startActivity(Intent(context, PickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { graph.say(Win.HOME, graph.str(R.string.picker_none)) }
            })
        }
    }
}

/** The three new-file cards (document, sheet, slides) side by side; [cover] is the preview height. */
@Composable
internal fun QuickNewRow(graph: Graph, cover: androidx.compose.ui.unit.Dp, top: androidx.compose.ui.unit.Dp = 0.dp) {
    Row(Modifier.fillMaxWidth().padding(top = top), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        NewCard(R.drawable.cover_doc, tr(R.string.new_doc), ".docx", "new/doc", cover) { graph.newFile(FileKind.DOC) }
        NewCard(R.drawable.cover_sheet, tr(R.string.new_sheet), ".xlsx", "new/sheet", cover) { graph.newFile(FileKind.SHEET) }
        NewCard(R.drawable.cover_slides, tr(R.string.new_slides), ".pptx", "new/slides", cover) { graph.newFile(FileKind.SLIDES) }
    }
}

/** d26 / p27: one template under its card: the kind's tile and the template's name. */
@Composable
internal fun TemplateButton(label: String, tile: Int, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(PicoTheme.colorScheme.fillSecondary)
            .noKeyFocus().clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painter = painterResource(tile), contentDescription = null, modifier = Modifier.size(28.dp))
        Txt(label, tag, Modifier.padding(start = 10.dp), style = PicoTheme.typography.titleSmall, maxLines = 2)
    }
}

@Composable
private fun NewCard(cover: Int, label: String, ext: String, tag: String, coverHeight: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Column(
        Modifier.width(224.dp).clip(RoundedCornerShape(20.dp)).background(PicoTheme.colorScheme.fillSecondary).noKeyFocus().clickable(onClick = onClick).padding(12.dp),
    ) {
        Image(painter = painterResource(cover), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(coverHeight).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.height(10.dp))
        Txt(label, "$tag/label", style = PicoTheme.typography.titleMedium, weight = FontWeight.Bold)
        Txt(ext, "$tag/ext", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
    }
}

@Composable
private fun AccountPage(graph: Graph) {
    PageHeader(tr(R.string.nav_account), tr(R.string.account_sub), "account")
    PageBody {
        val shown = graph.accounts.shown
        shown.forEach { p -> AccountRow(graph, p) }
        Spacer(Modifier.height(4.dp))
        // what [Connect] does and what comes of it (also keeps a page with one or two services from being half empty)
        InfoRow(R.drawable.ic_globe, tr(R.string.acct_how_head), tr(R.string.acct_how_sub), "account/how")
        InfoRow(R.drawable.ic_folder, tr(R.string.br_after_head), tr(if (shown.singleOrNull() == io.embodit.spatialoffice.core.cloud.Provider.FEISHU) R.string.br_after_feishu else R.string.br_after_other), "account/after")
        InfoRow(R.drawable.ic_lock, tr(R.string.scope_head), tr(R.string.scope_sub), "account/scope")
        InfoRow(R.drawable.ic_check_circle, tr(R.string.br_local_head), tr(R.string.br_local_sub), "account/local")
    }
}

/** One service: what state it is in, in words, and the one button that moves it on (PRD §9.2–9.3). */
@Composable
internal fun AccountRow(graph: Graph, p: io.embodit.spatialoffice.core.cloud.Provider) {
    val a = graph.accounts
    val info = a.info[p] ?: return
    val name = tr(io.embodit.spatialoffice.platform.Accounts.nameRes(p))
    val state = when (info.state) {
        // a service without a client id is never listed (Accounts.shown)
        io.embodit.spatialoffice.platform.AcctState.UNREGISTERED -> return
        io.embodit.spatialoffice.platform.AcctState.OFF -> info.note ?: tr(R.string.acct_off_now)
        io.embodit.spatialoffice.platform.AcctState.WAITING -> tr(R.string.acct_waiting)
        io.embodit.spatialoffice.platform.AcctState.ON -> tr(R.string.acct_on, info.name.ifEmpty { name })
        io.embodit.spatialoffice.platform.AcctState.EXPIRED -> tr(R.string.acct_expired)
        io.embodit.spatialoffice.platform.AcctState.REVOKED -> tr(R.string.acct_revoked)
    }
    ListItem(
        headlineContent = { Txt(name, "account/name", style = PicoTheme.typography.titleMedium) },
        supportingContent = { Txt(state, "account/state", style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 3) },
        leadingContent = {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(PicoTheme.colorScheme.fillSecondary), contentAlignment = Alignment.Center) {
                Icon(painter = painterResource(R.drawable.ic_cloud), contentDescription = null, modifier = Modifier.size(24.dp))
            }
        },
        trailingContent = {
            when (info.state) {
                io.embodit.spatialoffice.platform.AcctState.UNREGISTERED -> {}
                io.embodit.spatialoffice.platform.AcctState.OFF -> io.embodit.spatialoffice.ui.PrimaryButton(tr(R.string.acct_connect), "account/${p.id}/connect", onClick = { a.connect(p) })
                io.embodit.spatialoffice.platform.AcctState.WAITING -> SecondaryButton(tr(R.string.cancel), "account/${p.id}/cancel", onClick = { a.cancel(p) })
                io.embodit.spatialoffice.platform.AcctState.ON -> SecondaryButton(tr(R.string.acct_signout), "account/${p.id}/signout", onClick = { graph.overlay = io.embodit.spatialoffice.platform.Overlay.SignOut(p) })
                else -> io.embodit.spatialoffice.ui.PrimaryButton(tr(R.string.acct_relogin), "account/${p.id}/relogin", onClick = { a.connect(p) })
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp),
    )
}
