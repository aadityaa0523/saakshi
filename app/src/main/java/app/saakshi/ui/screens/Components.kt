package app.saakshi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saakshi.core.AppLanguage
import app.saakshi.ui.theme.*

@Composable
fun PhonePage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(SaakshiBlack).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 540.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SaakshiSurface,
        border = BorderStroke(1.dp, SaakshiRule)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Kicker(label: String, color: Color = SaakshiYellow) {
    Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        letterSpacing = 1.1.sp, lineHeight = 17.sp)
}

@Composable
fun Note(label: String, color: Color = SaakshiMutedText) {
    Text(label, color = color, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
fun Action(
    label: String, modifier: Modifier = Modifier, primary: Boolean = false,
    enabled: Boolean = true, onClick: () -> Unit,
) {
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = if (primary) 56.dp else 50.dp),
        enabled = enabled, shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(12.dp, 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) SaakshiYellow else SaakshiSurfaceElevated,
            contentColor = if (primary) SaakshiBlack else SaakshiWhite,
            disabledContainerColor = SaakshiSurfaceElevated, disabledContentColor = SaakshiMutedText,
        ),
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = if (primary) 18.sp else 16.sp,
            lineHeight = 23.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Languages(selected: AppLanguage, pick: (AppLanguage) -> Unit) {
    Row(Modifier.fillMaxWidth().background(SaakshiSurface, RoundedCornerShape(13.dp)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        AppLanguage.entries.forEach { language ->
            val active = language == selected
            Surface(
                onClick = { pick(language) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { this.selected = active },
                shape = RoundedCornerShape(10.dp),
                color = if (active) SaakshiSurfaceElevated else SaakshiSurface,
                border = if (active) BorderStroke(1.dp, SaakshiYellow) else null,
            ) {
                Box(Modifier.padding(5.dp), contentAlignment = Alignment.Center) {
                    Text(language.displayName.substringBefore(" ("), fontSize = 16.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        color = if (active) SaakshiYellow else SaakshiMutedText)
                }
            }
        }
    }
}
