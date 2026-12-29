package com.nova.browser

import androidx.compose.animation.core.snap
import android.content.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.provider.Settings
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role

/** دخول متتابع لأقسام الصفحة: كل قسم يظهر متأخراً قليلاً عن سابقه (على طبقة الرسم فقط، بلا إعادة تخطيط). */
@Composable
private fun Modifier.stagger(index: Int, shown: Boolean): Modifier {
    val a by animateFloatAsState(
        if (shown) 1f else 0f,
        if (Adaptive.busy) snap() else Motion.timed(Motion.LONG, delayMillis = index * 55, easing = Motion.emphasized), label = "stagger"
    )
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 24.dp.toPx() }
}

private class Site(val name: String, val host: String, val url: String, val glyph: String, val color: Long, val icon: ImageVector?, val tint: Color? = null)

const val AI_MODE_URL = "https://www.google.com/search?udm=50"

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteItem(st: Site, modifier: Modifier, onRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    val ios = LocalIos.current
    val src = remember { MutableInteractionSource() }
    var menu by remember { mutableStateOf(false) }
    val ver = Favicons.watch(st.host)
    val fav = if (st.tint != null) remember(ver, st.host) { Favicons.get(st.host) } else null
    val favImage = remember(fav) { fav?.asImageBitmap() }
    val haptic = rememberHaptics()
    Column(
        modifier.pressScale(src, 0.92f).tapCombinedClickable(interactionSource = src, indication = null, role = Role.Button, onLongClick = if (onRemove != null) ({ menu = true }) else null, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(70.dp).clip(RoundedCornerShape(18.dp)).background(if (fav != null) Color.White else (st.tint ?: Color(st.color))), contentAlignment = Alignment.Center) {
            if (favImage != null) Image(favImage, null, Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)))
            else if (st.icon != null) Icon(st.icon, null, Modifier.size(28.dp), tint = Color.White)
            else Text(st.glyph, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Text(st.name, style = MaterialTheme.typography.labelMedium, color = ios.label, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (onRemove != null) IosMenu(expanded = menu, onDismissRequest = { menu = false }, shape = IosShape.menu, tonalElevation = 0.dp) {
            DropdownMenuItem(text = { Text(L("حذف")) }, onClick = tapped { menu = false; onRemove() })
        }
    }
}

@Composable
private fun StartHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineSmall, color = LocalIos.current.label, modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
}

@Composable
fun StartPage(
    tabsCount: Int, activeDl: Int, onSearchClick: () -> Unit, onAi: () -> Unit, onOpen: (String) -> Unit,
    onTabs: () -> Unit, onDownloads: () -> Unit, onSettings: () -> Unit = {}, onLibrary: () -> Unit = {}, closed: List<Pair<String, String>> = emptyList(), onClearClosed: () -> Unit = {}
) {
    val ios = LocalIos.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(SplashGate.revealed) {
        if (!SplashGate.revealed) kotlinx.coroutines.delay(800)
        shown = true
    }
    val defaultSites = remember {
        listOf(
            Site(L("الخرائط"), "maps.google.com", "https://maps.google.com", "", 0xFF34C759, Icons.Default.Place),
            Site(L("ترجمة جوجل"), "translate.google.com", "https://translate.google.com", "文A", 0xFF007AFF, null),
            Site("YouTube", "youtube.com", "https://m.youtube.com", "", 0xFFFF3B30, Icons.Default.PlayArrow),
            Site("Gmail", "mail.google.com", "https://mail.google.com", "", 0xFFEA4335, Icons.Default.Email),
            Site("Wikipedia", "wikipedia.org", "https://www.wikipedia.org", "W", 0xFF8E8E93, null),
            Site("GitHub", "github.com", "https://github.com", "</>", 0xFF3A3A3C, null)
        )
    }
    val rows by remember(defaultSites) {
        derivedStateOf {
            val userFavs = Library.favorites.map { b ->
                val h = hostOf(b.url)
                Site(b.title, h, b.url, h.take(1).uppercase(), 0L, null, Color.hsv((h.hashCode().toLong().let { if (it < 0) -it else it } % 360).toFloat(), 0.55f, 0.72f))
            }
            (defaultSites.filter { it.host !in Prefs.hiddenFavs } + userFavs).chunked(4)
        }
    }
    val latestName by remember { derivedStateOf { Downloader.tasks.firstOrNull()?.name } }
    val ln = latestName
    val dlSub = when {
        activeDl > 0 -> ("" + activeDl + L(" قيد التنزيل"))
        ln != null -> ln
        else -> L("لا توجد تنزيلات بعد")
    }

    val scroll = rememberScrollState()
    LaunchedEffect(scroll) {
        androidx.compose.runtime.snapshotFlow { scroll.isScrollInProgress }.collect { if (it) FrameLog.start("start_page_scroll") else FrameLog.stop() }
    }
    val wallpaper = rememberBackdrop()
    val dark = LocalAppIos.current.dark
    val onWall = Color.White
    val card = if (dark) Color(0xB31C1C1E) else Color(0xB8FFFFFF)
    var allClosed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().backdropSource(wallpaper).drawBehind {
                drawRect(Brush.verticalGradient(listOf(WallpaperTop, Color(0xFF3D63A8), WallpaperBottom)))
                drawPath(Path().apply {
                    moveTo(0f, size.height * 0.12f); lineTo(size.width, size.height * 0.42f)
                    lineTo(size.width, size.height * 0.62f); lineTo(0f, size.height * 0.36f); close()
                }, Color(0x66E8E4DC))
                drawPath(Path().apply {
                    moveTo(size.width, size.height * 0.55f); lineTo(size.width, size.height); lineTo(size.width * 0.35f, size.height); close()
                }, WallpaperBottom)
            }
        )
        Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding().padding(bottom = UiLayout.PILL + 16.dp)) {
            Spacer(Modifier.height(8.dp))
            CompositionLocalProvider(LocalPageBackdrop provides wallpaper) {
                Row(Modifier.stagger(0, shown).padding(horizontal = 16.dp).fillMaxWidth().height(48.dp).liquidBar().padding(4.dp)) {
                    listOf(
                        Triple(SafariGlyph.Grid, R.string.start_home, -1), Triple(SafariGlyph.Book, R.string.start_bookmarks, 0),
                        Triple(SafariGlyph.Glasses, R.string.start_reading, 2), Triple(SafariGlyph.Clock, R.string.start_history, 1)
                    ).forEach { (glyph, name, index) ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(IosShape.pill).background(if (index < 0) Color(0x2E787880) else Color.Transparent)
                                .tapClickable { if (index >= 0) { Library.initialTab = index; onLibrary() } }.iosButton(S(name)),
                            contentAlignment = Alignment.Center
                        ) { SafariIcon(glyph, ios.label) }
                    }
                }
            }
            SafariHeader(S(R.string.start_privacy), Modifier.stagger(1, shown))
            Row(
                Modifier.stagger(1, shown).padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIcon(IosGlyph.ShieldFill, ios.label, 22.dp, accent = card)
                Spacer(Modifier.width(6.dp))
                Text(Shield.total.toString(), style = MaterialTheme.typography.titleLarge, color = ios.label)
                Spacer(Modifier.width(16.dp))
                Text(S(R.string.start_prevented).format(Shield.total), style = MaterialTheme.typography.bodyMedium, color = ios.label)
            }
            SafariHeader(L("المفضلة"), Modifier.stagger(2, shown), S(R.string.start_show_all)) { Library.initialTab = 0; onLibrary() }
            if (!Library.ready) SkeletonTiles() else Column(Modifier.stagger(2, shown).padding(horizontal = 8.dp)) {
                rows.take(2).forEach { row ->
                    CompositionLocalProvider(LocalIos provides IosDark.accented()) {
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { st -> FavoriteItem(st, Modifier.weight(1f), if (st.tint != null) ({ Library.favorites.firstOrNull { it.url == st.url }?.let { Library.toggleFavorite(it.url, it.title) }; Unit }) else ({ Prefs.hideFav(st.host) })) { onOpen(st.url) } }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (Prefs.hiddenFavs.isNotEmpty()) Text(
                L("استعادة المواقع الافتراضية"), style = MaterialTheme.typography.bodySmall, color = onWall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).tapClickable { Prefs.restoreFavs() }
            )
            if (closed.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    SafariHeader(S(R.string.start_recently_closed), Modifier.weight(1f))
                    Text(S(R.string.start_clear_all), color = onWall, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.tapClickable { onClearClosed() }.padding(10.dp))
                    if (closed.size > 3) Text(S(R.string.start_show_all), color = onWall, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.tapClickable { allClosed = !allClosed }.padding(start = 6.dp, end = 20.dp, top = 10.dp, bottom = 10.dp))
                }
                (if (allClosed) closed else closed.take(3)).forEach { (url, title) ->
                    Text(
                        title.ifBlank { hostOf(url) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge, color = ios.label,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()
                            .clip(IosShape.pill).background(card).tapClickable { onOpen(url) }.padding(horizontal = 20.dp, vertical = 13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SafariHeader(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1f, fill = action != null))
        if (action != null) Text(action + "  ›", style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.tapClickable(onClick = onAction))
    }
}
