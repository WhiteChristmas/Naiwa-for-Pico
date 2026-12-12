package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.SpeakerRole
import com.example.picospatialdemo.pa7f3c912.domain.model.ToolActivity
import com.example.picospatialdemo.pa7f3c912.domain.model.TranscriptMessage
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.VerticalDivider

@Composable
fun TranscriptPanel(
    transcripts: List<TranscriptMessage>,
    toolActivities: List<ToolActivity>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1.6f)
                .fillMaxHeight()
                .background(PicoTheme.colorScheme.fillTertiary, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Voice & Transcript",
                style = PicoTheme.typography.titleSmall,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            if (transcripts.isEmpty()) {
                Text(
                    text = "Start bridge/server.py on your PC, then click Connect and speak.",
                    style = PicoTheme.typography.bodyMediumMultiline,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            } else {
                val listState = rememberLazyListState()
                val lastMessageLength = transcripts.lastOrNull()?.text?.length ?: 0
                LaunchedEffect(transcripts.size, lastMessageLength) {
                    if (transcripts.isNotEmpty()) {
                        listState.animateScrollToItem(transcripts.lastIndex)
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(transcripts, key = { it.id }) { item ->
                        TranscriptBubble(item)
                    }
                }
            }
        }

        VerticalDivider()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(PicoTheme.colorScheme.fillTertiary, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "PC Agent Tools",
                style = PicoTheme.typography.titleSmall,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            if (toolActivities.isEmpty()) {
                Text(
                    text = "Tool calls on your PC workspace will appear here.",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            } else {
                val toolsListState = rememberLazyListState()
                LaunchedEffect(toolActivities.size) {
                    if (toolActivities.isNotEmpty()) {
                        toolsListState.animateScrollToItem(0)
                    }
                }
                LazyColumn(
                    state = toolsListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(toolActivities.asReversed(), key = { it.id }) { tool ->
                        ToolCard(tool)
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptBubble(message: TranscriptMessage) {
    val label = when (message.role) {
        SpeakerRole.USER -> "You"
        SpeakerRole.AGENT -> "Gemini Agent"
        SpeakerRole.SYSTEM -> "System"
    }
    val labelColor = when (message.role) {
        SpeakerRole.USER -> PicoTheme.colorScheme.interaction
        SpeakerRole.AGENT -> PicoTheme.colorScheme.passable
        SpeakerRole.SYSTEM -> PicoTheme.colorScheme.alert
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PicoTheme.colorScheme.fillSecondary, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = PicoTheme.typography.labelSmall,
            color = labelColor,
        )
        Text(
            text = message.text,
            style = PicoTheme.typography.bodyMediumMultiline,
            color = PicoTheme.colorScheme.labelPrimary,
        )
    }
}

@Composable
private fun ToolCard(tool: ToolActivity) {
    val badgeColor = when (tool.status) {
        "running" -> PicoTheme.colorScheme.alert
        "error" -> PicoTheme.colorScheme.error
        else -> PicoTheme.colorScheme.passable
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PicoTheme.colorScheme.fillSecondary, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = tool.name,
                style = PicoTheme.typography.labelMedium,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            Text(
                text = tool.status,
                style = PicoTheme.typography.labelSmall,
                color = badgeColor,
            )
        }
        if (tool.summary.isNotBlank()) {
            Text(
                text = tool.summary,
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }
    }
}
