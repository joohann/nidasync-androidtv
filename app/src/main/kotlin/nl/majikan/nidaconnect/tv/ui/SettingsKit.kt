package nl.majikan.nidaconnect.tv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import nl.majikan.nidaconnect.tv.domain.CardPermission
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** The look of setup and settings, shared with the Mac and Windows apps: grouped rows with a coloured icon tile. */
object SettingsColors {
    val blue = Color(0xFF2F7CF6)
    val green = Color(0xFF34B35A)
    val orange = Color(0xFFF08C2B)
    val teal = Color(0xFF1FA6A6)
    val purple = Color(0xFF7A5AF0)
    val gold = Color(0xFFC99A3B)
    val gray = Color(0xFF6B7570)
    val red = Color(0xFFE0483E)
    val pink = Color(0xFFD9457A)
    val group = Color(0x0FFFFFFF)
    val groupLine = Color(0x14FFFFFF)
    val focus = Color(0x29D9B25F)
    val faint = Color(0xFF7F7766)
    val detail = Color(0xCC062B22)
}

/** The deep Nida green behind setup and settings, lighter towards the upper left. */
val SetupBackground: Brush = Brush.radialGradient(
    0f to Color(0xFF0F3A2B), 0.5f to Color(0xFF0A2A1F), 1f to Color(0xFF061A13),
    center = androidx.compose.ui.geometry.Offset(380f, 280f), radius = 1500f,
)

/** Line icons on a 24 unit grid, drawn white on their tile. */
enum class SettingsIcon(val path: String) {
    HOUSE("M3 11L12 4l9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"),
    TV("M4 5h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM8 21h8M12 17v4"),
    PIN("M12 21s-6-5.5-6-11a6 6 0 0 1 12 0c0 5.5-6 11-6 11zM9.8 10a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0-4.4 0"),
    SERVER("M5.5 4h13A1.5 1.5 0 0 1 20 5.5v4a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 9.5v-4A1.5 1.5 0 0 1 5.5 4zM5.5 13h13a1.5 1.5 0 0 1 1.5 1.5v4a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5v-4A1.5 1.5 0 0 1 5.5 13zM8 7.5h0.01M8 16.5h0.01"),
    GLOBE("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M3 12h18M12 3c3 3.5 3 14.5 0 18M12 3c-3 3.5-3 14.5 0 18"),
    MOON("M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"),
    CALC("M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM8 7h8M8 12h0.01M12 12h0.01M16 12h0.01M8 16h0.01M12 16h0.01M16 16h0.01"),
    BELL("M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20a2 2 0 0 0 4 0"),
    BELL_DOT("M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20a2 2 0 0 0 4 0M16 6a2 2 0 1 0 4 0a2 2 0 1 0-4 0"),
    LIST("M9 6h11M9 12h11M9 18h11M4 6l1 1 2-2M4 12l1 1 2-2M4 18l1 1 2-2"),
    PAUSE("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M10 9v6M14 9v6"),
    SPEAKER("M4 9h4l5-4v14l-5-4H4zM16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11"),
    SUN("M8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M5 19l1.5-1.5M17.5 6.5L19 5"),
    MUSIC("M9 18V5l11-2v13M3 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0M14 16a3 3 0 1 0 6 0a3 3 0 1 0-6 0"),
    VOLUME("M4 9h4l5-4v14l-5-4H4zM16 12h5"),
    WAND("M4 20L16 8M14 4v3M18 8h3M17 5l2-2M12 6l-1-1"),
    LINK("M9 15l6-6M10 6l1-1a4 4 0 0 1 6 6l-1 1M14 18l-1 1a4 4 0 0 1-6-6l1-1"),
    HEART("M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.5-7 10-7 10z"),
    SHIELD("M12 3l8 3v6c0 5-3.5 8-8 9c-4.5-1-8-4-8-9V6z"),
    SEARCH("M5 11a6 6 0 1 0 12 0a6 6 0 1 0-12 0M20 20l-4.5-4.5"),
    CHECK("M5 12l5 5 9-10"),
    MAIL("M4 6h16v12H4zM4 7l8 6 8-6"),
    PICTURE("M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15 9.5a1.5 1.5 0 1 0 0.01 0"),
    ;

    val vector: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(path), fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ).build()
    }
}

/** What the panel on the right explains about the row in focus. Value object. */
data class RowDetail(
    val icon: SettingsIcon,
    val tint: Color,
    val title: String,
    val value: String,
    val body: String,
    /** A link to show as a QR code (a TV cannot open links), for example the donation page. */
    val qr: String? = null,
    /** Small pictures with a caption, for example the chosen backgrounds. */
    val previews: List<Preview> = emptyList(),
    /** A notification to show as it looks on screen: title and line below. */
    val card: Pair<String, String>? = null,
    /** The choices under the preview, the chosen one marked, for example the kinds of notification. */
    val choices: List<Pair<String, Boolean>> = emptyList(),
    /** A command to type on a computer, shown as it is. */
    val command: String? = null,
)

/** A small picture in the detail panel: a file on the TV, or the built-in [fallback] when there is none. */
data class Preview(val caption: String, val file: java.io.File?, val fallback: Int? = null)

@Composable
fun IconTile(icon: SettingsIcon, tint: Color, size: Dp = 36.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(tint), contentAlignment = Alignment.Center) {
        Image(rememberVectorPainter(icon.vector), contentDescription = null, modifier = Modifier.size(size * 0.58f))
    }
}

/** A titled group of rows on one rounded panel, as in the Mac and Windows settings. */
@Composable
fun SettingsGroup(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.padding(bottom = 12.dp)) {
        if (title != null) {
            Text(title, color = NidaColors.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 5.dp))
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SettingsColors.group)
                .border(1.dp, SettingsColors.groupLine, RoundedCornerShape(16.dp)),
            content = content,
        )
    }
}

/**
 * One setting. The whole row takes the remote's focus (gold ring) and tells [onDetail] what it is about.
 * [onClick] runs on OK; [onStep] makes left and right change the value (-1 or +1) instead of moving the focus.
 */
@Composable
fun SettingsRow(
    icon: SettingsIcon,
    tint: Color,
    title: String,
    detail: RowDetail?,
    onDetail: (RowDetail) -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onStep: ((Int) -> Unit)? = null,
    dimmed: Boolean = false,
    trailing: @Composable RowScope.(focused: Boolean) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, detail) { if (focused && detail != null) onDetail(detail) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(if (focused) SettingsColors.focus else Color.Transparent)
            .border(2.dp, if (focused) NidaColors.gold else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent {
                if (onStep == null || it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> { onStep(-1); true }
                    Key.DirectionRight -> { onStep(1); true }
                    else -> false
                }
            }
            // clickable is the focus target itself; a second focusable would swallow the first focus.
            .clickable(interactionSource = null, indication = null) { onClick?.invoke() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon, if (dimmed) SettingsColors.gray else tint, 30.dp)
        Text(title, color = if (dimmed) NidaColors.muted else NidaColors.text, fontSize = 15.sp, modifier = Modifier.weight(1f),
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { trailing(focused) }
    }
}

/** The cream colour of a block that asks for something first, such as the permission in the setup. */
val AttentionCream = Color(0xFFF2E6C7)
private val AttentionInk = Color(0xFF2A2416)
private val AttentionMuted = Color(0xFF5E5440)

/**
 * A block that stands out from the green rows: something the viewer has to do first. Cream with dark text, an
 * icon, an explanation and one button; the whole block is the focus target and OK presses the button.
 */
@Composable
fun AttentionBlock(icon: SettingsIcon, title: String, body: String, button: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AttentionCream)
            .border(2.dp, if (focused) NidaColors.gold else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon, SettingsColors.orange, 38.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = AttentionInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(branded(body), color = AttentionMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Text(button, color = NidaColors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(if (focused) NidaColors.green else Color(0xFF1F5C3F))
                .padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/** Something the viewer should know but cannot settle with the remote: like [AttentionBlock], without focus or button. */
@Composable
fun NoticeBlock(icon: SettingsIcon, title: String, body: String, command: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AttentionCream).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon, SettingsColors.orange, 38.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = AttentionInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(branded(body), color = AttentionMuted, fontSize = 13.sp, lineHeight = 18.sp)
            CommandText(command)
        }
    }
}

/** A command to type over on a computer; left to right in every language. */
@Composable
fun CommandText(command: String) {
    Text(command, color = NidaColors.text, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace,
        style = TextStyle(textDirection = TextDirection.Ltr),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF062B22)).padding(horizontal = 10.dp, vertical = 6.dp))
}

/** The text key that explains a TV without the screen to give the permission. */
fun CardPermission.noScreenText(): String =
    if (showsCards) "tv.setup.permission.noScreen.fallback" else "tv.setup.permission.noScreen.adb"

/** A thin line between two rows of a group. */
@Composable
fun SettingsDivider() {
    Box(Modifier.padding(start = 54.dp).fillMaxWidth().height(1.dp).background(SettingsColors.groupLine))
}

@Composable
fun ValueText(text: String, modifier: Modifier = Modifier) {
    Text(text, color = NidaColors.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier.widthIn(max = 260.dp))
}

/** A small label after a value that comes from Nida in Home Assistant and is changed there. */
@Composable
fun NidaTag(text: String) {
    Text(text, color = SettingsColors.faint, fontSize = 12.sp,
        modifier = Modifier.border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
}

/** A value changed with left and right; the arrows show while the row has the focus. */
@Composable
fun StepValue(text: String, focused: Boolean) {
    val arrow = if (focused) NidaColors.gold else Color.Transparent
    Text("‹", color = arrow, fontSize = 18.sp)
    ValueText(text)
    Text("›", color = arrow, fontSize = 18.sp)
}

@Composable
fun Toggle(on: Boolean) {
    Box(
        Modifier.size(42.dp, 24.dp).clip(CircleShape).background(if (on) NidaColors.green else Color(0x2AFFFFFF)).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White)) }
}

/** The look of a small button inside a row; the row itself takes the press. */
@Composable
fun Pill(label: String, danger: Boolean = false) {
    Text(label, color = if (danger) Color(0xFFFF8A80) else NidaColors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x1AFFFFFF)).padding(horizontal = 12.dp, vertical = 4.dp))
}

@Composable
fun StatusDot(color: Color) {
    Box(Modifier.size(9.dp).clip(CircleShape).background(color))
}

/** The panel on the right: what the row in focus is, its value and an explanation, with a QR code when it links out. */
@Composable
fun DetailPanel(detail: RowDetail?, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(SettingsColors.detail)
            .border(1.dp, Color(0x55C9A85C), RoundedCornerShape(20.dp)).padding(26.dp),
    ) {
        if (detail == null) return@Column
        IconTile(detail.icon, detail.tint, 46.dp)
        Spacer(Modifier.height(16.dp))
        Text(detail.title, color = NidaColors.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        if (detail.value.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(detail.value, color = NidaColors.gold, fontSize = 14.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(branded(detail.body), color = Color(0xFFC9BFA9), fontSize = 13.sp, lineHeight = 19.sp)
        detail.command?.let {
            Spacer(Modifier.height(12.dp))
            CommandText(it)
        }
        if (detail.previews.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                detail.previews.forEach { p -> Thumbnail(p.file, p.caption, Modifier.weight(1f).height(84.dp), p.fallback) }
            }
        }
        detail.card?.let { (title, body) ->
            Spacer(Modifier.height(16.dp))
            AlertCardPreview(title, body)
        }
        if (detail.choices.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = NidaColors.gold, fontSize = 14.sp)
                detail.choices.forEach { (label, chosen) ->
                    Text(label, color = if (chosen) NidaColors.gold else SettingsColors.faint, fontSize = 12.sp,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                }
                Text("›", color = NidaColors.gold, fontSize = 14.sp)
            }
        }
        detail.qr?.let { url ->
            Spacer(Modifier.height(18.dp))
            val qr = remember(url) { qrBitmap(url, 360) }
            Box(Modifier.size(160.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(148.dp))
            }
        }
    }
}

/** The notification card as it shows over other apps (alert_card.xml), drawn here in the settings. */
@Composable
fun AlertCardPreview(title: String, body: String) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF062B22)).border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(12.dp))
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(androidx.compose.ui.res.painterResource(nl.majikan.nidaconnect.tv.R.drawable.nida_logo), contentDescription = null, modifier = Modifier.height(34.dp))
        Column {
            Text(title, color = Color(0xFFF3EAD7), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(body, color = Color(0xFFA89C84), fontSize = 11.sp)
        }
    }
}

/** A picture from the TV's files with a caption at the bottom; the standard scene when there is no file. */
@Composable
fun Thumbnail(file: java.io.File?, caption: String, modifier: Modifier = Modifier, fallback: Int? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap = remember(file?.path, file?.lastModified(), fallback) {
        runCatching {
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = if (file == null) 4 else 1 }
            when {
                file != null -> android.graphics.BitmapFactory.decodeFile(file.path, options)
                fallback != null -> android.graphics.BitmapFactory.decodeResource(context.resources, fallback, options)
                else -> null
            }?.asImageBitmap()
        }.getOrNull()
    }
    Box(modifier.clip(RoundedCornerShape(9.dp)).background(Brush.verticalGradient(listOf(Color(0xFF04100A), Color(0xFF0D2A1D))))) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
        } else {
            Text(branded(stringResourceAppName()), color = NidaColors.gold, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
        }
        if (caption.isNotEmpty()) {
            Text(caption, color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))).fillMaxWidth().padding(horizontal = 7.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun stringResourceAppName(): String = androidx.compose.ui.res.stringResource(nl.majikan.nidaconnect.tv.R.string.app_name)

fun qrBitmap(text: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1))
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
