package com.regain.clone.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.theme.RegainColors

/** Title of a screen with one plain sentence about what it is for. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = RegainColors.palette
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = p.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun RowLabel(
    icon: ImageVector,
    title: String,
    summary: String,
    iconTint: Color?,
    summaryColor: Color?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val p = RegainColors.palette
    Row(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, iconTint ?: p.textSecondary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            if (summary.isNotBlank()) {
                Text(summary, style = MaterialTheme.typography.labelMedium, color = summaryColor ?: p.textMuted)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/** A row that opens something else. */
@Composable
fun NavRow(
    icon: ImageVector,
    title: String,
    summary: String = "",
    iconTint: Color? = null,
    summaryColor: Color? = null,
    onClick: () -> Unit,
) {
    val p = RegainColors.palette
    RowLabel(icon, title, summary, iconTint, summaryColor, Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
    }
}

/** A row that keeps its controls folded away until asked for, so a screen reads as a short menu. */
@Composable
fun ExpandableRow(
    icon: ImageVector,
    title: String,
    summary: String = "",
    iconTint: Color? = null,
    summaryColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = RegainColors.palette
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(Modifier.fillMaxWidth()) {
        RowLabel(icon, title, summary, iconTint, summaryColor, Modifier.clickable(role = Role.Button) { open = !open }) {
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (open) "Hide" else "Show",
                tint = p.textMuted,
                modifier = Modifier.rotate(turn),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    }
}

/** A short heads-up with at most one thing to do about it. */
@Composable
fun NoticeBar(
    title: String,
    message: String,
    accent: Color,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val p = RegainColors.palette
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.10f))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
            }
        }
        if (actionLabel != null) {
            Spacer(Modifier.width(10.dp))
            Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = accent)
        }
    }
}

/** A quiet rounded choice, used wherever a handful of options sit in one line. */
@Composable
fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = RegainColors.palette
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) p.primary else p.textSecondary,
        maxLines = 1,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) p.primaryDim else p.surfaceElevated)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}
