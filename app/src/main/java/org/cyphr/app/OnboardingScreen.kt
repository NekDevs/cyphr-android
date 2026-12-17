package org.cyphr.app

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.EncryptedStoreException
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.theme.CyphrTokens

data class OnboardingPageData(
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int
)

private val pages = listOf(
    OnboardingPageData(
        icon = Icons.Default.Lock,
        titleRes = R.string.onboarding_welcome_title,
        descriptionRes = R.string.onboarding_welcome_desc
    ),
    OnboardingPageData(
        icon = Icons.Default.Person,
        titleRes = R.string.onboarding_identity_title,
        descriptionRes = R.string.onboarding_identity_desc
    ),
    OnboardingPageData(
        icon = Icons.Default.Create,
        titleRes = R.string.onboarding_tools_title,
        descriptionRes = R.string.onboarding_tools_desc
    ),
    OnboardingPageData(
        icon = Icons.Default.Warning,
        titleRes = R.string.onboarding_no_guarantee_title,
        descriptionRes = R.string.onboarding_no_guarantee_desc
    )
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val tokens = CyphrTokens
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var onboardingError by remember { mutableStateOf<String?>(null) }

    suspend fun completeOnboarding(): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                AppSettings.setOnboardingCompleted(context, true)
            }
            withContext(Dispatchers.IO) {
                AppSettings.isOnboardingCompleted(context)
            }
        } catch (_: EncryptedStoreException) {
            false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .statusBarsPadding()
    ) {
        // Top visual area: radial-ring background + layered mini preview cards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val ringColor = tokens.border
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = this.center
                val maxRadius = size.minDimension * 0.48f
                listOf(0.45f, 0.72f, 1.0f).forEach { factor ->
                    drawCircle(
                        color = ringColor,
                        radius = maxRadius * factor,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CyphrStatusPill(
                    text = stringResource(R.string.onboarding_preview_title),
                    tone = PillTone.Neutral
                )
                PreviewStepCard(
                    step = "1",
                    icon = Icons.Default.Create,
                    text = stringResource(R.string.onboarding_preview_write),
                    isHighlighted = pagerState.currentPage == 2
                )
                PreviewStepCard(
                    step = "2",
                    icon = Icons.Default.Lock,
                    text = stringResource(R.string.onboarding_preview_encrypt),
                    isMonospace = true,
                    isHighlighted = pagerState.currentPage == 0 || pagerState.currentPage == 1
                )
                PreviewStepCard(
                    step = "3",
                    icon = Icons.Default.CheckCircle,
                    text = stringResource(R.string.onboarding_preview_decrypt),
                    isHighlighted = pagerState.currentPage == 3
                )
            }
        }

        // Bottom white sheet card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val currentData = pages[pagerState.currentPage]
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.ink),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = currentData.icon,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200)))
                                .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.8f, animationSpec = tween(150)))
                        },
                        label = "onboardingBadgeIcon"
                    ) { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                ) { page ->
                    val data = pages[page]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(data.titleRes),
                            style = MaterialTheme.typography.headlineSmall,
                            color = tokens.ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(data.descriptionRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(pages.size) { index ->
                        val active = index == pagerState.currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "dotWidth"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (active) tokens.ink else tokens.border,
                            animationSpec = tween(200),
                            label = "dotColor"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val isLastPage = pagerState.currentPage == pages.lastIndex
                CyphrPrimaryPillButton(
                    text = stringResource(
                        if (isLastPage) R.string.onboarding_get_started else R.string.onboarding_next
                    ),
                    onClick = {
                        if (isLastPage) {
                            @Suppress("LocalContextGetResourceValueCall")
                            scope.launch {
                                onboardingError = null
                                if (completeOnboarding()) {
                                    onComplete()
                                } else {
                                    onboardingError = context.getString(R.string.onboarding_save_error)
                                }
                            }
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                val error = onboardingError
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (!isLastPage) {
                    TextButton(
                        onClick = {
                            @Suppress("LocalContextGetResourceValueCall")
                            scope.launch {
                                onboardingError = null
                                if (completeOnboarding()) {
                                    onComplete()
                                } else {
                                    onboardingError = context.getString(R.string.onboarding_save_error)
                                }
                            }
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.muted
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun PreviewStepCard(
    step: String,
    icon: ImageVector,
    text: String,
    isMonospace: Boolean = false,
    isHighlighted: Boolean = false
) {
    val tokens = CyphrTokens
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) tokens.ink else tokens.card,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "previewCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) tokens.ink else tokens.border,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "previewCardBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else tokens.ink,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "previewCardFg"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "previewCardScale"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            },
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isHighlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f) else tokens.nested),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
                ),
                fontWeight = FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isHighlighted) contentColor else tokens.muted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
