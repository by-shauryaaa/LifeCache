package com.lifecache.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifecache.app.R
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.LcIcons
import com.lifecache.app.designsystem.components.Stamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One-tap questions that have an answer in the current data. Read again when [version] changes. */
@Composable
internal fun suggestions(version: Any? = Unit): List<String> {
    val container = appContainer()
    val demo by container.settings.demoMode.collectAsStateWithLifecycle()
    var questions by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(demo, version) { questions = withContext(Dispatchers.IO) { container.askRepository.suggestions() } }
    return questions
}

private fun iconFor(q: String): ImageVector = when {
    "presentation" in q -> LcIcons.CoPresent
    "lab" in q -> LcIcons.Science
    "laundry" in q -> LcIcons.LocalLaundryService
    "ticket" in q -> LcIcons.Ticket
    "food" in q -> LcIcons.Restaurant
    "ride" in q -> LcIcons.DirectionsCar
    "class" in q -> LcIcons.School
    "dinner" in q -> LcIcons.Restaurant
    "shopping" in q -> LcIcons.ShoppingBag
    else -> LcIcons.History
}

@DrawableRes
private fun pictureFor(q: String, index: Int): Int = when {
    "presentation" in q -> R.drawable.demo_slides
    "food" in q -> R.drawable.demo_food
    "class" in q || "lab" in q -> R.drawable.demo_campus
    "yesterday" in q -> R.drawable.demo_sunset
    "ticket" in q -> R.drawable.demo_ticket
    "dinner" in q -> R.drawable.demo_cake
    "Saturday" in q -> R.drawable.demo_cinema
    else -> listOf(R.drawable.demo_window, R.drawable.demo_coffee, R.drawable.demo_shelf, R.drawable.demo_night)[index % 4]
}

/** The suggestions as a row of chips, on Home. */
@Composable
internal fun SuggestionChips(questions: List<String>, onAsk: (String) -> Unit) {
    val c = LcTheme.colors
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(questions, key = { it }) { q ->
            Row(
                Modifier.height(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.outline, CircleShape).clickable { onAsk(q) }
                    .padding(start = 13.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(iconFor(q), contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                Text(q, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
            }
        }
    }
}

/** Ask before a question is typed (`AskTab.dc.html`): the suggestions as stamps. */
@Composable
internal fun AskStart(questions: List<String>, onAsk: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "What do you want to remember?",
            style = LcTheme.type.display.copy(fontSize = 36.sp, lineHeight = 41.sp, letterSpacing = (-1.2).sp),
            color = LcTheme.colors.text,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        questions.withIndex().chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (i, q) ->
                    Stamp(Modifier.weight(1f).height(168.dp).clickable { onAsk(q) }, edge = 7.dp, hole = 2.6.dp, step = 9.dp) {
                        Box(Modifier.fillMaxSize()) {
                            Image(painterResource(pictureFor(q, i)), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            Box(
                                Modifier.fillMaxSize()
                                    .background(Brush.verticalGradient(0.2f to Color.Transparent, 0.68f to Color.Black.copy(alpha = 0.78f)))
                                    .padding(12.dp),
                                contentAlignment = Alignment.BottomStart,
                            ) { Text(q, style = LcTheme.type.title.copy(fontWeight = FontWeight.ExtraBold), color = Color.White) }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
