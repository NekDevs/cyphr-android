package org.cyphr.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.ContactKeyStore
import org.cyphr.app.crypto.MessageLogStore
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrCircleIconButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun HomeScreen(
    forceDarkTheme: Boolean? = null,
    onNavigateToTransformText: () -> Unit = {},
    onNavigateToInspectPayload: () -> Unit = {},
    onNavigateToMyIdentity: () -> Unit = {},
    onNavigateToContactList: () -> Unit = {},
    onNavigateToScanQr: () -> Unit = {},
    onNavigateToProfiles: () -> Unit = {},
    onNavigateToMessageLog: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onToggleDarkMode: () -> Unit = {}
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val activeUuid = CryptoState.activeProfileUuid
    val activeName = CryptoState.activeProfileName
    val shortFp = remember(activeUuid) { CryptoState.getMyShortFingerprint() }
    val keyEpoch = CryptoState.profileKeyEpoch

    var contactsCount by remember { mutableIntStateOf(CryptoState.cachedContactsCount) }
    var messagesCount by remember { mutableIntStateOf(CryptoState.cachedMessagesCount) }
    var profilesCount by remember { mutableIntStateOf(CryptoState.cachedProfilesCount) }

    LaunchedEffect(activeUuid) {
        val (cCount, mCount, pCount) = withContext(Dispatchers.IO) {
            val c = try { ContactKeyStore.listContactKeys(context, activeUuid).size } catch (_: Exception) { 0 }
            val m = try { MessageLogStore.loadMessages(context, activeUuid).size } catch (_: Exception) { 0 }
            val p = try { CryptoState.listProfiles().size } catch (_: Exception) { 1 }
            Triple(c, m, p)
        }
        CryptoState.cachedContactsCount = cCount
        CryptoState.cachedMessagesCount = mCount
        CryptoState.cachedProfilesCount = pCount
        contactsCount = cCount
        messagesCount = mCount
        profilesCount = pCount
    }

    val themeLabel = when (forceDarkTheme) {
        null -> stringResource(R.string.home_theme_system)
        true -> stringResource(R.string.home_theme_dark)
        false -> stringResource(R.string.home_theme_light)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
    ) {
        MaxWidthBox {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Personal Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(onClick = onNavigateToProfiles)
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(tokens.ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeName.trim().firstOrNull()?.uppercase() ?: "C",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.home_active_profile, activeName),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${shortFp ?: "---- ----"} · Epoch $keyEpoch",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.muted,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .semantics {
                                    contentDescription = themeLabel
                                    role = Role.Button
                                },
                            onClick = onToggleDarkMode,
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val inkColor = tokens.ink
                                Canvas(modifier = Modifier.size(18.dp)) {
                                    drawCircle(
                                        color = inkColor,
                                        style = Stroke(width = 1.8.dp.toPx())
                                    )
                                    drawArc(
                                        color = inkColor,
                                        startAngle = -90f,
                                        sweepAngle = 180f,
                                        useCenter = true
                                    )
                                }
                            }
                        }
                        CyphrCircleIconButton(
                            icon = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.home_settings),
                            onClick = onNavigateToSettings
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Dark Ink Hero Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = tokens.heroBg,
                    border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.home_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.heroMuted
                                )
                                Text(
                                    text = stringResource(R.string.home_active_identity),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.heroFg
                                )
                            }
                            Surface(
                                onClick = onNavigateToMyIdentity,
                                shape = CircleShape,
                                color = tokens.heroFg
                            ) {
                                Text(
                                    text = stringResource(R.string.home_my_identity),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF111114),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = shortFp ?: "---- ----",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.sp
                            ),
                            color = tokens.heroFg
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.home_hero_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.heroMuted
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroActionPill(
                                icon = Icons.Default.Add,
                                label = stringResource(R.string.home_add_contact),
                                onClick = onNavigateToContactList,
                                modifier = Modifier.weight(1f),
                                pillColor = tokens.heroFg.copy(alpha = 0.14f),
                                contentColor = tokens.heroFg,
                                border = BorderStroke(1.dp, tokens.heroFg.copy(alpha = 0.24f))
                            )
                            HeroActionPill(
                                icon = Icons.Default.Search,
                                label = stringResource(R.string.contacts_scan_qr),
                                onClick = onNavigateToScanQr,
                                modifier = Modifier.weight(1f),
                                pillColor = tokens.heroFg.copy(alpha = 0.14f),
                                contentColor = tokens.heroFg,
                                border = BorderStroke(1.dp, tokens.heroFg.copy(alpha = 0.24f))
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroActionPill(
                                icon = Icons.Default.Lock,
                                label = stringResource(R.string.home_transform),
                                onClick = onNavigateToTransformText,
                                modifier = Modifier.weight(1f),
                                pillColor = tokens.heroFg,
                                contentColor = Color(0xFF111114)
                            )
                            HeroActionPill(
                                icon = Icons.Default.Search,
                                label = stringResource(R.string.home_inspect),
                                onClick = onNavigateToInspectPayload,
                                modifier = Modifier.weight(1f),
                                pillColor = tokens.heroFg,
                                contentColor = Color(0xFF111114)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.home_section_identity),
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    HomeSectionCard(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.home_contacts),
                        description = stringResource(R.string.home_contacts_desc),
                        badge = if (contactsCount > 0) contactsCount.toString() else null,
                        onClick = onNavigateToContactList
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HomeSectionCard(
                        icon = Icons.AutoMirrored.Filled.List,
                        title = stringResource(R.string.home_message_log),
                        description = stringResource(R.string.home_message_log_desc),
                        badge = if (messagesCount > 0) messagesCount.toString() else null,
                        onClick = onNavigateToMessageLog
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HomeSectionCard(
                        icon = Icons.Default.AccountCircle,
                        title = stringResource(R.string.home_profiles),
                        description = stringResource(R.string.home_profiles_desc),
                        badge = if (profilesCount > 1) profilesCount.toString() else null,
                        onClick = onNavigateToProfiles
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyphrStatusPill(
                        text = stringResource(R.string.home_local_only),
                        tone = PillTone.Neutral
                    )
                    CyphrStatusPill(
                        text = stringResource(R.string.home_no_accounts),
                        tone = PillTone.Neutral
                    )
                }

                // Space for floating bottom nav dock
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}

@Composable
private fun HeroActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    pillColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = CircleShape,
        color = pillColor,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeSectionCard(
    icon: ImageVector,
    title: String,
    description: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val tokens = CyphrTokens
    CyphrCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tokens.nested),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.ink
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
            }
            if (badge != null) {
                CyphrStatusPill(
                    text = badge,
                    tone = PillTone.Neutral
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    CyphrTheme { HomeScreen() }
}
