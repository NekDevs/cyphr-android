package org.cyphr.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.cyphr.app.R
import org.cyphr.app.Routes
import org.cyphr.app.ui.theme.CyphrTokens

enum class PillTone {
    Verified,
    Neutral,
    Warning,
    Danger
}

@Composable
private fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.97f
): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
}

@Composable
fun CyphrCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = CyphrTokens
    val shape = RoundedCornerShape(22.dp)
    if (onClick != null) {
        Surface(
            modifier = modifier,
            onClick = onClick,
            shape = shape,
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.border),
            shadowElevation = 0.dp
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.border),
            shadowElevation = 0.dp
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun CyphrNestedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = CyphrTokens
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = tokens.nested
    ) {
        Column(content = content)
    }
}

@Composable
fun CyphrPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val tokens = CyphrTokens
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            },
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.ink,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = tokens.ink.copy(alpha = 0.25f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CyphrOutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = CyphrTokens.ink
) {
    val tokens = CyphrTokens
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(50.dp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            },
        shape = CircleShape,
        border = BorderStroke(1.dp, tokens.border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = tokens.card,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CyphrStatusPill(
    text: String,
    tone: PillTone,
    modifier: Modifier = Modifier
) {
    val tokens = CyphrTokens
    val (targetBg, targetFg) = when (tone) {
        PillTone.Verified -> tokens.verifiedBg to tokens.verifiedFg
        PillTone.Warning -> tokens.warningBg to tokens.warningFg
        PillTone.Danger -> tokens.dangerBg to tokens.dangerFg
        PillTone.Neutral -> tokens.nested to tokens.muted
    }
    val bg by animateColorAsState(targetBg, animationSpec = tween(220), label = "pillBg")
    val fg by animateColorAsState(targetFg, animationSpec = tween(220), label = "pillFg")
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun CyphrKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = CyphrTokens.ink
) {
    val tokens = CyphrTokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CyphrSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = CyphrTokens
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = tokens.nested,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (selected) tokens.ink else Color.Transparent,
                    animationSpec = tween(200),
                    label = "segBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else tokens.muted,
                    animationSpec = tween(200),
                    label = "segFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(index) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CyphrCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = CyphrTokens
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, targetScale = 0.92f)
    Surface(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            },
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = tokens.card,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tokens.ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CyphrTopBar(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tokens = CyphrTokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CyphrCircleIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.nav_back),
            onClick = onNavigateBack
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 40.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
    }
}

@Composable
fun cyphrTextFieldColors(): TextFieldColors {
    val tokens = CyphrTokens
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = tokens.card,
        unfocusedContainerColor = tokens.card,
        focusedBorderColor = tokens.ink,
        unfocusedBorderColor = tokens.border,
        focusedTextColor = tokens.ink,
        unfocusedTextColor = tokens.ink,
        focusedLabelColor = tokens.ink,
        unfocusedLabelColor = tokens.muted
    )
}

@Composable
fun CyphrFloatingNavDock(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = CyphrTokens
    val items = listOf(
        Triple(Routes.LANDING, Icons.Default.Home, stringResource(R.string.home_nav_home)),
        Triple(Routes.CONTACTS, Icons.Default.Person, stringResource(R.string.home_contacts)),
        Triple(Routes.MESSAGE_LOG, Icons.AutoMirrored.Filled.List, stringResource(R.string.home_message_log)),
        Triple(Routes.PROFILES, Icons.Default.AccountCircle, stringResource(R.string.home_profiles))
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.border(1.dp, tokens.border, CircleShape),
            shape = CircleShape,
            color = tokens.card,
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (route, icon, label) ->
                    val selected = currentRoute == route
                    val bg by animateColorAsState(
                        targetValue = if (selected) tokens.ink else Color.Transparent,
                        animationSpec = tween(140),
                        label = "dockBg"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else tokens.muted,
                        animationSpec = tween(140),
                        label = "dockTint"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .clickable { onSelectRoute(route) }
                            .padding(
                                horizontal = if (selected) 16.dp else 14.dp,
                                vertical = 10.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            if (selected) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
