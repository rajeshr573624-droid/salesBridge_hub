package com.rbit.apps.salesbridgehub.core

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException

/** A screen: top bar (optional back button and actions), a scrolling list body and an optional footer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SBScreen(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    floating: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        containerColor = SB.Slate50,
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = if (onBack == null) Alignment.Start else Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(end = if (onBack == null) 0.dp else 48.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = SB.Slate500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    actions = { actions() },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White),
                )
                HorizontalDivider(color = SB.Slate200)
            }
        },
        bottomBar = {
            if (footer != null) {
                Surface(color = Color.White, shadowElevation = 6.dp) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) { footer() }
                }
            }
        },
        floatingActionButton = floating,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            content = content,
        )
    }
}

/** White rounded card with a hairline border. */
@Composable
fun SBCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SB.Slate200),
    ) { Box(Modifier.padding(padding)) { content() } }
}

/** A card holding rows separated by hairlines. */
@Composable
fun SBListCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White, border = BorderStroke(1.dp, SB.Slate200), modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
fun ListDivider() = HorizontalDivider(color = SB.Slate100, modifier = Modifier.padding(horizontal = 16.dp))

/**
 * One row of a card-styled list rendered lazily (use inside `itemsIndexed`): rounded corners on the
 * first and last rows, hairlines between rows.
 */
@Composable
fun GroupedRow(index: Int, count: Int, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val r = 18.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White).let { if (onClick != null) it.clickable(onClick = onClick) else it }) {
        if (index > 0) ListDivider()
        content()
    }
}

/** Brand gradient hero card. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(SB.Brand600, SB.Brand800)))
            .padding(20.dp),
    ) { Column { content() } }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = SB.Slate500, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun Badge(label: String, tone: String = "slate") {
    val (bg, fg) = SB.tone(tone)
    Text(
        label,
        color = fg,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** Light status-bar icons while this screen shows (for screens with a dark header). */
@Composable
fun LightStatusBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = true }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, busy: Boolean = false, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SB.Brand600, disabledContainerColor = SB.Brand200, disabledContentColor = Color.White),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        else if (icon != null) Icon(icon, null, Modifier.size(18.dp))
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, busy: Boolean = false, danger: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !busy,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (danger) SB.Rose200 else SB.Slate200),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (danger) SB.Rose50 else Color.White, contentColor = if (danger) SB.Rose700 else SB.Slate800),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else if (icon != null) Icon(icon, null, Modifier.size(18.dp))
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
fun SBTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = SB.Slate400) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SB.Brand500, unfocusedBorderColor = SB.Slate200, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
    )
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, SB.Slate200, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = SB.Slate400, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = SB.Slate400, fontSize = 15.sp)
            BasicTextField(value, onValueChange, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = SB.Slate900), cursorBrush = SolidColor(SB.Brand600), modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Horizontal filter chips. */
@Composable
fun <T> ChipsRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                color = if (on) Color.White else SB.Slate700,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (on) SB.Brand600 else Color.White)
                    .border(1.dp, if (on) SB.Brand600 else SB.Slate200, CircleShape)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** "Add" button that turns into − qty + once added. */
@Composable
fun QtyStepper(value: Int, onChange: (Int) -> Unit, max: Int? = null) {
    if (value <= 0) {
        Text(
            "Add",
            color = SB.Brand700,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, SB.Slate200, RoundedCornerShape(12.dp)).clickable { onChange(1) }.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        return
    }
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(SB.Brand50).border(1.dp, SB.Brand600, RoundedCornerShape(12.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Remove, "Less", tint = SB.Brand700, modifier = Modifier.clickable { onChange(value - 1) }.padding(8.dp).size(18.dp))
        BasicTextField(
            value = value.toString(),
            onValueChange = { t -> val n = t.filter(Char::isDigit).take(5).toIntOrNull() ?: 0; onChange(if (max != null) minOf(n, max) else n) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = SB.Brand800, textAlign = TextAlign.Center),
            modifier = Modifier.widthIn(min = 28.dp, max = 44.dp),
        )
        Icon(Icons.Filled.Add, "More", tint = SB.Brand700, modifier = Modifier.clickable { onChange(if (max != null) minOf(value + 1, max) else value + 1) }.padding(8.dp).size(18.dp))
    }
}

/** Label / value row for totals and summaries. */
@Composable
fun MoneyRow(label: String, value: String, strong: Boolean = false, muted: Boolean = false, valueColor: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        val color = if (muted) SB.Slate500 else SB.Slate900
        Text(label, color = color, fontSize = if (strong) 16.sp else 14.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(value, color = valueColor ?: color, fontSize = if (strong) 16.sp else 14.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(SB.Rose50).border(1.dp, SB.Rose200, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = SB.Rose700, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(message, color = SB.Rose800, fontSize = 14.sp)
            if (onRetry != null) Text("Try again", color = SB.Rose800, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp).clickable(onClick = onRetry))
        }
    }
}

@Composable
fun Loading(label: String = "Loading…") {
    Column(Modifier.fillMaxWidth().padding(vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = SB.Brand600, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        Text(label, color = SB.Slate500, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String? = null, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(SB.Brand50), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = SB.Brand600, modifier = Modifier.size(26.dp))
        }
        Text(title, fontWeight = FontWeight.SemiBold, color = SB.Slate800, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
        if (text != null) Text(text, color = SB.Slate500, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        if (action != null) Box(Modifier.padding(top = 16.dp)) { action() }
    }
}

/** Notice strip (amber by default). */
@Composable
fun Notice(text: String, color: Color = SB.Amber800, background: Color = SB.Amber50) {
    Text(text, color = color, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(12.dp)).background(background).padding(horizontal = 12.dp, vertical = 10.dp))
}

/** Data loaded for a screen, with loading / error state and a reload function. */
class Load<T>(val data: T?, val error: String?, val loading: Boolean, val reload: () -> Unit)

/** Runs [fetch] when [keys] change (or on reload), keeping the last data while reloading. */
@Composable
fun <T> rememberLoad(vararg keys: Any?, fetch: suspend () -> T): Load<T> {
    var tick by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<T?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(*keys, tick) {
        loading = true
        error = null
        try {
            data = fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Something went wrong"
        }
        loading = false
    }
    return Load(data, error, loading) { tick++ }
}

/** Renders loading / error / content for a [Load] inside a lazy list. */
fun <T> LazyListScope.loadState(load: Load<T>, content: LazyListScope.(T) -> Unit) {
    val d = load.data
    when {
        d != null -> content(d)
        load.error != null -> item { ErrorBox(load.error, load.reload) }
        else -> item { Loading() }
    }
}
