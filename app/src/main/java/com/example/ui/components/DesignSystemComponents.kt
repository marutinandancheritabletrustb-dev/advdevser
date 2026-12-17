package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared design system shapes & field defaults so inputs, cards, and CTAs stay
 * visually cohesive across every flow in both Light & Dark themes.
 */
object AppDesignTokens {
    val InputShape: Shape = RoundedCornerShape(AppRadius.md)
    val CardShape: Shape = RoundedCornerShape(AppRadius.lg)
    val HeroShape: Shape = RoundedCornerShape(AppRadius.xl)
    val PillShape: Shape = RoundedCornerShape(AppRadius.pill)
    val ButtonHeight: Dp = 50.dp
    val MaxContentWidth: Dp = 820.dp

    @Composable
    fun outlinedTextFieldColors(): TextFieldColors {
        val c = MaterialTheme.appColors
        val cs = MaterialTheme.colorScheme
        val focusAccent = if (c.isDark) c.goldBright else cs.primary
        return OutlinedTextFieldDefaults.colors(
            focusedTextColor = cs.onSurface,
            unfocusedTextColor = cs.onSurface,
            disabledTextColor = cs.onSurface.copy(alpha = 0.55f),
            focusedBorderColor = focusAccent,
            unfocusedBorderColor = cs.outline.copy(alpha = if (c.isDark) 0.78f else 0.85f),
            disabledBorderColor = c.cardBorder.copy(alpha = 0.55f),
            errorBorderColor = c.error,
            focusedLabelColor = focusAccent,
            unfocusedLabelColor = cs.onSurfaceVariant,
            errorLabelColor = c.error,
            focusedPlaceholderColor = cs.onSurfaceVariant.copy(alpha = 0.75f),
            unfocusedPlaceholderColor = cs.onSurfaceVariant.copy(alpha = 0.65f),
            focusedLeadingIconColor = focusAccent,
            unfocusedLeadingIconColor = cs.onSurfaceVariant,
            focusedTrailingIconColor = focusAccent,
            unfocusedTrailingIconColor = cs.onSurfaceVariant,
            focusedContainerColor = if (c.isDark) Color(0xFF15253E) else Color.White,
            unfocusedContainerColor = if (c.isDark) Color(0xFF101E34) else Color(0xFFFCF9F2),
            disabledContainerColor = c.cardElevated.copy(alpha = 0.7f),
            errorContainerColor = if (c.isDark) Color(0xFF1E1722) else Color(0xFFFFF8F7),
            cursorColor = focusAccent
        )
    }
}

/**
 * Ensures focused input fields smoothly scroll into clear view above the soft keyboard
 * with extra breathing room below so the field, helper text, and CTA remain visible.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(extraBottomPx: Float = 140f): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords -> fieldSize = coords.size }
        .onFocusEvent { state ->
            if (state.isFocused) {
                scope.launch {
                    delay(180)
                    val w = fieldSize.width.toFloat().coerceAtLeast(1f)
                    val h = fieldSize.height.toFloat().coerceAtLeast(1f)
                    requester.bringIntoView(Rect(0f, 0f, w, h + extraBottomPx))
                }
            }
        }
}

/**
 * Centers content cleanly on tablets & foldables while filling width on phones.
 */
@Composable
fun PremiumResponsiveContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = AppDesignTokens.MaxContentWidth,
    content: @Composable BoxScopeWrapper.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(modifier = Modifier.fillMaxWidth().widthIn(max = maxWidth)) {
            BoxScopeWrapper.content()
        }
    }
}

object BoxScopeWrapper

/**
 * Unified Sovereign Navy editorial top bar for sub-screens with crisp back action,
 * optional eyebrow/subtitle, and subtle burnished-gold bottom rule.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumSubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTestTag: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val semantic = MaterialTheme.appColors
    Column {
        TopAppBar(
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onHero,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.goldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = semantic.onHero
                        )
                    }
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = semantic.heroMid,
                titleContentColor = semantic.onHero,
                navigationIconContentColor = semantic.onHero,
                actionIconContentColor = semantic.onHero
            )
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = semantic.gold.copy(alpha = 0.35f)
        )
    }
}

/**
 * Flagship dark-navy gradient hero container with delicate gold hairline border.
 */
@Composable
fun PremiumHeroCard(
    modifier: Modifier = Modifier,
    goldBorderAlpha: Float = 0.48f,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppDesignTokens.HeroShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, semantic.gold.copy(alpha = goldBorderAlpha)),
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd),
                        start = Offset(0f, 0f),
                        end = Offset(1000f, 900f)
                    )
                )
                .padding(contentPadding)
        ) {
            Column(content = content)
        }
    }
}

/**
 * Clean adaptive surface card used consistently for list cards, summaries, and panels.
 */
@Composable
fun PremiumSurfaceCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentBorder: Color? = null,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppDesignTokens.CardShape,
        color = if (elevated) semantic.cardElevated else semantic.cardSurface,
        border = BorderStroke(1.dp, accentBorder ?: semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Editorial section header with title, optional subtitle, and optional trailing slot.
 */
@Composable
fun PremiumSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(AppSpacing.xs))
            trailing()
        }
    }
}

/**
 * Dark-mode-safe semantic badge pill with crisp foreground/background contrast.
 */
@Composable
fun PremiumStatusPill(
    label: String,
    foreground: Color,
    background: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.PillShape,
        color = background,
        border = BorderStroke(0.8.dp, foreground.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Uniform compact KPI tile for Client, Advocate, Agent, and Admin dashboards.
 */
@Composable
fun PremiumKpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    tintBg: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.CardShape,
        color = semantic.cardSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PremiumPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(AppDesignTokens.ButtonHeight),
        shape = AppDesignTokens.InputShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PremiumSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val semantic = MaterialTheme.appColors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(AppDesignTokens.ButtonHeight),
        shape = AppDesignTokens.InputShape,
        border = BorderStroke(1.dp, semantic.goldBorder),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Animated shimmer skeleton loading placeholder replacing bare spinners.
 */
@Composable
fun PremiumShimmerLoadingList(
    modifier: Modifier = Modifier,
    itemCount: Int = 3
) {
    val semantic = MaterialTheme.appColors
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(semantic.shimmerBase, semantic.shimmerHighlight, semantic.shimmerBase),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 300f)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        repeat(itemCount) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.CardShape,
                color = semantic.cardSurface,
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shimmerBrush)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.38f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shimmerBrush)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                }
            }
        }
    }
}
