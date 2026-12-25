package io.github.tomiroba.kalitka.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.data.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(pkg: String, size: Dp = 36.dp) {
    val apps = LocalContext.current.app.apps
    val icon by produceState<ImageBitmap?>(null, pkg) { value = withContext(Dispatchers.IO) { apps.icon(pkg) } }
    val shape = Modifier.size(size).clip(RoundedCornerShape(size / 4))
    icon?.let { Image(it, null, shape) } ?: Box(shape.background(Palette.line))
}

/** Overlapping icons of the first few apps. */
@Composable
fun IconRow(pkgs: Set<String>, size: Dp = 28.dp) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    pkgs.take(5).forEach { key(it) { AppIcon(it, size) } }
    if (pkgs.size > 5) Text("+${pkgs.size - 5}", style = Type.small, color = Palette.muted)
}

@Composable
fun Field(value: String, hint: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) = BasicTextField(
    value, onChange, modifier, singleLine = true, textStyle = Type.body.copy(color = Palette.cream), cursorBrush = SolidColor(Palette.gold),
    decorationBox = { inner ->
        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Palette.raised).padding(16.dp, 14.dp)) {
            if (value.isEmpty()) Text(hint, color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            inner()
        }
    },
)

@Composable
fun TopBar(title: String, onBack: () -> Unit) = Row(Modifier.fillMaxWidth().padding(8.dp, 8.dp, 20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
    Text(title, style = Type.heading, modifier = Modifier.padding(start = 4.dp))
}

@Composable
fun AppPicker(initial: Set<String>, onDone: (Set<String>) -> Unit) {
    val source = LocalContext.current.app.apps
    val all by produceState<List<AppInfo>?>(null) { value = withContext(Dispatchers.IO) { source.installed() } }
    var picked by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    // Chosen apps come first, but the order must not jump while tapping.
    val shown = remember(all, query) {
        all.orEmpty().filter { query.isBlank() || it.label.contains(query.trim(), true) }.sortedBy { it.pkg !in initial }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(stringResource(R.string.pick_apps)) { onDone(initial) }
        Field(query, stringResource(R.string.search), Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { query = it }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 10.dp)) {
            items(shown, key = { it.pkg }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { picked = if (a.pkg in picked) picked - a.pkg else picked + a.pkg }
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    AppIcon(a.pkg, 40.dp)
                    Text(a.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Checkbox(a.pkg in picked, null, colors = CheckboxDefaults.colors(checkedColor = Palette.sage, checkmarkColor = Palette.ground, uncheckedColor = Palette.muted))
                }
            }
        }
        MainButton(stringResource(R.string.done_n, picked.size), Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp)) { onDone(picked) }
    }
}
