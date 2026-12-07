package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VocabWordEntity
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenDark
import com.example.ui.theme.NotoSansBangla
import com.example.ui.theme.NotoSansJp
import com.example.ui.theme.OnAmberGoldContainer
import com.example.ui.theme.SakuraCoral
import com.example.ui.theme.SakuraCoralDark

@Composable
fun DuoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = DuoGreen,
    lipColor: Color = DuoGreenDark,
    contentColor: Color = Color.White,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val activeContainer = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceVariant
    val activeLip = if (enabled) lipColor else MaterialTheme.colorScheme.outline
    val activeContent = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = 52.dp)
            .drawBehind {
                drawRoundRect(
                    color = activeLip,
                    topLeft = Offset(0f, 4.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )
            }
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = activeContainer,
                contentColor = activeContent,
                disabledContainerColor = activeContainer,
                disabledContentColor = activeContent
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class ChoiceVisualState {
    DEFAULT,
    CORRECT,
    INCORRECT,
    DIMMED
}

@Composable
fun DuoChoiceCard(
    primaryText: String,
    secondaryText: String?,
    tertiaryText: String?,
    isJapanesePrimary: Boolean,
    visualState: ChoiceVisualState,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val targetBg = when (visualState) {
        ChoiceVisualState.DEFAULT -> MaterialTheme.colorScheme.surface
        ChoiceVisualState.CORRECT -> MaterialTheme.colorScheme.primaryContainer
        ChoiceVisualState.INCORRECT -> MaterialTheme.colorScheme.errorContainer
        ChoiceVisualState.DIMMED -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    }
    val targetBorder = when (visualState) {
        ChoiceVisualState.DEFAULT -> MaterialTheme.colorScheme.outline
        ChoiceVisualState.CORRECT -> DuoGreen
        ChoiceVisualState.INCORRECT -> SakuraCoral
        ChoiceVisualState.DIMMED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val targetLip = when (visualState) {
        ChoiceVisualState.DEFAULT -> MaterialTheme.colorScheme.outline
        ChoiceVisualState.CORRECT -> DuoGreenDark
        ChoiceVisualState.INCORRECT -> SakuraCoralDark
        ChoiceVisualState.DIMMED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    val bgColor by animateColorAsState(targetValue = targetBg, label = "choiceBg")
    val borderColor by animateColorAsState(targetValue = targetBorder, label = "choiceBorder")
    val lipColor by animateColorAsState(targetValue = targetLip, label = "choiceLip")

    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = lipColor,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                )
            }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (visualState == ChoiceVisualState.CORRECT || visualState == ChoiceVisualState.INCORRECT) 2.dp else 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryText,
                    fontFamily = if (isJapanesePrimary) NotoSansJp else NotoSansBangla,
                    fontSize = if (isJapanesePrimary) 22.sp else 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (visualState) {
                        ChoiceVisualState.CORRECT -> MaterialTheme.colorScheme.onPrimaryContainer
                        ChoiceVisualState.INCORRECT -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!secondaryText.isNullOrBlank() || !tertiaryText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    val sub = listOfNotNull(
                        secondaryText?.takeIf { it.isNotBlank() },
                        tertiaryText?.takeIf { it.isNotBlank() }
                    ).joinToString("  •  ")
                    Text(
                        text = sub,
                        fontFamily = NotoSansJp,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (visualState == ChoiceVisualState.CORRECT) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Correct option",
                    tint = DuoGreen,
                    modifier = Modifier.size(24.dp)
                )
            } else if (visualState == ChoiceVisualState.INCORRECT) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Incorrect option",
                    tint = SakuraCoral,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun DuoListenPill(
    isLoading: Boolean,
    isPlaying: Boolean,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isPlaying) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = label,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (isLoading) "Loading audio…" else label,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun DuoStreakBadge(streak: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = AmberGoldContainer,
        contentColor = OnAmberGoldContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = "Streak",
                tint = AmberGold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = streak.toString(),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun DuoXpBadge(xp: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Score",
                tint = DuoGreen,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "$xp XP",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun WordEditorDialog(
    initialWord: VocabWordEntity?,
    onDismiss: () -> Unit,
    onSave: (japanese: String, kana: String, romaji: String, bangla: String) -> Unit
) {
    var japanese by remember(initialWord) { mutableStateOf(initialWord?.japanese.orEmpty()) }
    var kana by remember(initialWord) { mutableStateOf(initialWord?.kana.orEmpty()) }
    var romaji by remember(initialWord) { mutableStateOf(initialWord?.romaji.orEmpty()) }
    var bangla by remember(initialWord) { mutableStateOf(initialWord?.bangla.orEmpty()) }

    val canSave = japanese.isNotBlank() && bangla.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialWord == null) "Add Vocabulary Word" else "Edit Vocabulary Word",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = japanese,
                    onValueChange = { japanese = it },
                    label = { Text("Japanese (Kanji / Kana) *") },
                    placeholder = { Text("e.g. 食べる or ありがとう") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_word_japanese")
                )
                OutlinedTextField(
                    value = kana,
                    onValueChange = { kana = it },
                    label = { Text("Kana Reading (Hiragana / Katakana)") },
                    placeholder = { Text("e.g. たべる") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_word_kana")
                )
                OutlinedTextField(
                    value = romaji,
                    onValueChange = { romaji = it },
                    label = { Text("Romaji") },
                    placeholder = { Text("e.g. taberu") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_word_romaji")
                )
                OutlinedTextField(
                    value = bangla,
                    onValueChange = { bangla = it },
                    label = { Text("Bangla Meaning (বাংলা অর্থ) *") },
                    placeholder = { Text("e.g. খাওয়া") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_word_bangla")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(japanese, kana, romaji, bangla) },
                enabled = canSave,
                modifier = Modifier.testTag("save_word_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RenameDeckDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Deck", style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Deck Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_deck_title")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(title) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_rename_deck_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
