package com.ian.bodytrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ian.bodytrack.jiujitsu.Newaza
import com.ian.bodytrack.jiujitsu.NewazaCategory
import com.ian.bodytrack.jiujitsu.Technique
import java.util.Locale

/** 柔術寢技：壓制技、絞技、關節技；日文、英文點一下用男聲發音。 */
@Composable
fun JiujitsuScreen(modifier: Modifier = Modifier) {
    val speaker = rememberSpeaker()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val cat = NewazaCategory.entries[tab]

    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            NewazaCategory.entries.forEachIndexed { i, c ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(c.zh) })
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header-${cat.name}") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(cat.zh, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    LangRow("日", cat.ja, "${cat.kana}・${cat.romaji}") { speaker.speak(cat.kana, Locale.JAPAN) }
                    LangRow("英", cat.en, null) { speaker.speak(cat.en) }
                    Text(
                        "共 ${Newaza.of(cat).size} 個動作。點日文或英文可以聽發音。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(Newaza.of(cat), key = { "${it.category}-${it.zh}" }) { t -> TechniqueCard(t, speaker) }
        }
    }
}

@Composable
private fun TechniqueCard(t: Technique, speaker: Speaker) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(t.zh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val jaSub = listOfNotNull(t.kana.takeIf { it != t.ja }, t.romaji.ifBlank { null }).joinToString("・").ifBlank { null }
            LangRow("日", t.ja, jaSub) { speaker.speak(t.kana, Locale.JAPAN) }
            LangRow("英", t.en, null) { speaker.speak(t.en) }
            Text(t.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val uri = LocalUriHandler.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { uri.openUri(t.youtubeEn) },
                    label = { Text("YouTube 英文教學") },
                    leadingIcon = { Icon(Icons.Filled.PlayCircle, null, Modifier.size(18.dp), tint = Color(0xFFFF0033)) },
                )
                AssistChip(
                    onClick = { uri.openUri(t.youtubeJa) },
                    label = { Text("日文教學") },
                    leadingIcon = { Icon(Icons.Filled.PlayCircle, null, Modifier.size(18.dp), tint = Color(0xFFFF0033)) },
                )
            }
        }
    }
}

/** 一行語言：小標籤＋文字（可附讀音）＋喇叭，整列可點。 */
@Composable
private fun LangRow(tag: String, text: String, sub: String?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.VolumeUp, "發音", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}
