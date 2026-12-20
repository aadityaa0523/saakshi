package app.saakshi.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saakshi.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun RacingMark(tint: Color = SaakshiYellow) {
    Canvas(Modifier.size(21.dp, 12.dp)) {
        val w = size.width / 5
        repeat(3) { i ->
            val x = i * w * 1.4f
            drawPath(Path().apply {
                moveTo(x, size.height); lineTo(x + w, 0f); lineTo(x + w * 1.78f, 0f)
                lineTo(x + w * .78f, size.height); close()
            }, tint.copy(alpha = 1f - .22f * i))
        }
    }
}

internal enum class RoadIcon { BRAND, TALK, SIGN, ROUTE, PLAY, NEXT, WITNESS, PULSE, DOWN, UP }

@Composable
internal fun RoadGlyph(kind: RoadIcon, modifier: Modifier = Modifier, tint: Color = SaakshiYellow) {
    Canvas(modifier.size(24.dp)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            val line = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun trace(vararg p: Int, color: Color = tint) {
                drawPath(Path().apply {
                    moveTo(p[0].toFloat(), p[1].toFloat())
                    for (i in 2 until p.size step 2) lineTo(p[i].toFloat(), p[i+1].toFloat())
                }, color, style = line)
            }
            when (kind) {
                RoadIcon.BRAND -> {
                    drawPath(Path().apply {
                        moveTo(12f, 1f); lineTo(22f, 5f); lineTo(22f, 11f)
                        quadraticTo(22f, 18f, 12f, 23f); quadraticTo(2f, 18f, 2f, 11f)
                        lineTo(2f, 5f); close()
                    }, tint)
                    trace(5,12,8,12,10,8,13,16,15,12,19,12,color = SaakshiBlack)
                }
                RoadIcon.TALK -> {
                    trace(8,14,3,18,3,4,16,4,16,8)
                    trace(10,10,21,10,21,21,17,18,10,18,10,10)
                    trace(14,14,17,14)
                }
                RoadIcon.SIGN -> {
                    trace(3,8,3,3,8,3); trace(16,3,21,3,21,8)
                    trace(3,16,3,21,8,21); trace(16,21,21,21,21,16)
                    trace(6,12,18,12); trace(9,8,15,8); trace(9,16,15,16)
                }
                RoadIcon.ROUTE -> {
                    trace(12,21,12,15,5,8,5,4); trace(2,7,5,4,8,7)
                    trace(12,15,19,8,19,4); trace(16,7,19,4,22,7)
                }
                RoadIcon.WITNESS -> {
                    drawCircle(tint, 9f, Offset(12f,12f), style = line)
                    trace(12,7,12,13); drawCircle(tint,1.2f,Offset(12f,17f))
                }
                RoadIcon.PULSE -> trace(2,12,7,12,10,4,14,20,17,12,22,12)
                RoadIcon.NEXT -> trace(9,5,16,12,9,19)
                RoadIcon.DOWN -> trace(5,9,12,16,19,9)
                RoadIcon.UP -> trace(5,15,12,8,19,15)
                RoadIcon.PLAY -> drawPath(Path().apply {
                    moveTo(6f,3f); lineTo(21f,12f); lineTo(6f,21f); close()
                }, tint)
            }
        }
    }
}

@Composable
internal fun SaakshiHeader(trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoadGlyph(RoadIcon.BRAND, Modifier.size(31.dp))
        Text("Saakshi", fontWeight = FontWeight.Black, letterSpacing = (-.9).sp,
            color = SaakshiWhite, fontSize = 24.sp, lineHeight = 29.sp)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { trailing() }
    }
}

/** Locally decoded at half resolution, off the UI thread. Text and controls work independently. */
@Composable
internal fun NightRide(title: String, subtitle: String) {
    val assets = LocalContext.current.assets
    val poster by produceState<ImageBitmap?>(null, assets) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                assets.open("art/saakshi_night.png").use { input ->
                    BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                        ?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().background(Color.Black)) {
        val expanded = LocalDensity.current.fontScale > 1.25f || maxWidth < 285.dp
        val artHeight = (maxWidth * .46f).coerceIn(124.dp, 226.dp)
        val image = poster
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxWidth().height(artHeight),
                contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
        } else Spacer(Modifier.height(artHeight))
        val backdrop = if (expanded) Brush.verticalGradient(listOf(Color.Transparent, Color.Black),
            endY = with(LocalDensity.current) { artHeight.toPx() })
        else Brush.horizontalGradient(0f to Color.Black, .38f to Color.Black.copy(alpha = .86f),
            .56f to Color.Black.copy(alpha = .43f), .65f to Color.Transparent)
        Box(Modifier.matchParentSize().background(backdrop))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(if (expanded) 1f else .575f)
            .padding(start = 16.dp, end = 6.dp, top = if (expanded) artHeight * .78f else 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            RacingMark()
            Text(title, Modifier.semantics { heading() }, color = SaakshiWhite,
                fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-.65).sp)
            Text(subtitle, color = Color(0xFFDBDCE1), fontSize = 14.sp, lineHeight = 19.sp,
                fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun RoadOption(icon: RoadIcon, label: String, detail: String? = null, click: () -> Unit) {
    Surface(onClick = click, shape = RoundedCornerShape(14.dp), color = SaakshiSurface,
        border = BorderStroke(1.dp, SaakshiRule), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF352E18)),
                contentAlignment = Alignment.Center) { RoadGlyph(icon) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, color = SaakshiWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp)
                if (detail != null) Text(detail, color = SaakshiMutedText, fontSize = 14.sp, lineHeight = 19.sp)
            }
            RoadGlyph(RoadIcon.NEXT, Modifier.size(18.dp), SaakshiMutedText)
        }
    }
}
