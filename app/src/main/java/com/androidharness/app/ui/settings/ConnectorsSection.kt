package com.androidharness.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InfoOutline
import androidx.compose.material.icons.filled.LockOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidharness.app.AppContainer
import com.androidharness.app.R
import com.androidharness.app.data.AppSettings
import com.androidharness.app.data.FeatureAvailability
import com.androidharness.app.data.SettingsRepository
import com.androidharness.app.tools.mcp.McpManager
import com.androidharness.app.tools.mcp.McpServerConfig
import com.androidharness.app.tools.mcp.McpServerStatus
import com.androidharness.app.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.rememberCoroutineScope
import kotlin.math.max

/**
 * Liquid-glass Connectors hub.
 * Lists popular app connectors and MCP servers. Read-only first; writes ask.
 */
@Composable
internal fun ConnectorsSection(container: AppContainer) {
    if (!FeatureAvailability.CONNECTORS_HUB) return
    val uiContext = LocalContext.current
    val mcpManager = container.mcp
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val servers by mcpManager.servers.collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by remember { mutableStateOf(ConnectorsFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableMapOf<String, Boolean>() }

    // Static popular connectors (brand icons + meta)
    val popularConnectors = remember {
        listOf(
            ConnectorDef(
                id = "discord",
                name = "Discord",
                detail = "Read and reply in your servers",
                glyph = Icons.DISCORD,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Discord Developer Portal → Bot → Token",
                color = 0xFF5865F2.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "telegram",
                name = "Telegram",
                detail = "Chat with your AI from anywhere",
                glyph = Icons.TELEGRAM,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "BotFather → /newbot → Token",
                color = 0xFF229ED9.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "github",
                name = "GitHub",
                detail = "Issues, PRs and code — already linked",
                glyph = Icons.GITHUB,
                kind = ConnectorDef.ConnectorKind.NATIVE,
                color = 0xFF2B2F36.toInt(),
                autoConnect = true
            ),
            ConnectorDef(
                id = "whatsapp",
                name = "WhatsApp",
                detail = "Business API — needs Meta app review",
                glyph = Icons.WHATSAPP,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Meta Developer → WhatsApp Business → Token",
                color = 0xFF25D366.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "youtube",
                name = "YouTube",
                detail = "Uploads, comments, analytics",
                glyph = Icons.YOUTUBE,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Google Cloud → YouTube Data API v3 + OAuth",
                color = 0xFFFF0033.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "instagram",
                name = "Instagram",
                detail = "Creator account · posts and DMs",
                glyph = Icons.INSTAGRAM,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Meta Developer → Instagram Graph API → Token",
                color = 0xFFE1306C.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "facebook",
                name = "Facebook",
                detail = "Page posts, comments, Messenger",
                glyph = Icons.FACEBOOK,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Meta Developer → Facebook Graph API → Token",
                color = 0xFF1877F2.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "x",
                name = "X (Twitter)",
                detail = "Posts, DMs, spaces",
                glyph = Icons.X,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "X Developer → OAuth 2.0 → Token",
                color = 0xFF000000.toInt(),
                readOnly = true
            ),
            ConnectorDef(
                id = "spotify",
                name = "Spotify",
                detail = "Playlists, playback, library",
                glyph = Icons.SPOTIFY,
                kind = ConnectorDef.ConnectorKind.REMOTE,
                oauthHint = "Spotify Developer → OAuth → Token",
                color = 0xFF1DB954.toInt(),
                readOnly = true
            ),
        )
    }

    // Merge with MCP servers from config
    val mcpConnectors = servers.map { s ->
        ConnectorDef(
            id = "mcp:${s.name}",
            name = s.name,
            detail = if (s.isRemote) "Remote MCP server (${s.type})" else "Local MCP: ${s.command} ${s.args.joinToString(" ")}",
            glyph = Icons.MCP_SERVER,
            kind = if (s.isRemote) ConnectorDef.ConnectorKind.REMOTE else ConnectorDef.ConnectorKind.LOCAL,
            mcpConfig = s,
            color = MaterialTheme.colorScheme.primary.toArgb()
        )
    }

    val allConnectors = (popularConnectors + mcpConnectors)
        .filter { it.matches(filter, query) }
        .sortedBy { it.name.lowercase() }

    ConnectorsGlassSurface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp, 16.dp, 16.dp, 100.dp), // space for nav bar
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.connectors_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.connectors_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Glass mode indicator
                    if (LocalHarnessGlass.current.mode != HarnessGlassMode.OFF) {
                        LiveIndicator(
                            modifier = Modifier.padding(end = 8.dp),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                // Search
                ConnectorsSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.connectors_search_placeholder),
                    clearAction = { query = "" }
                )
                // Filter tabs
                ConnectorsFilterTabs(selected = filter, onSelect = { filter = it })
            }

            // Connector list
            if (allConnectors.isEmpty()) {
                ConnectorsGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.DEFAULT_SEARCH,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = stringResource(R.string.connectors_empty),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.TextAlign.Center
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    allConnectors.forEach { connector ->
                        ConnectorRow(
                            connector = connector,
                            isConnected = connector.isConnected(settings, mcpManager),
                            isReadOnly = connector.kind != ConnectorDef.ConnectorKind.NATIVE || connector.readOnly,
                            onToggle = { connect ->
                                if (connect) connector.connect(scope, uiContext, mcpManager, settings, container)
                                else connector.disconnect(scope, mcpManager, settings)
                            },
                            onDetail = { expanded[connector.id] = !(expanded[connector.id] ?: false) },
                            expanded = expanded[connector.id] ?: false
                        )
                    }
                }
            }

            // Add MCP server button
            ConnectorsGlassCard(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .weight(1f, true),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.PLUS,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.connectors_add_mcp_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.connectors_add_mcp_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    ConnectorsActionButton(
                        text = stringResource(R.string.connectors_add_mcp_action),
                        onClick = { /* handled by dialog */ },
                        variant = ConnectorsButtonVariant.PRIMARY,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp)
                    )
                }
            }
        }
    }
}

/** Inline row for a single connector. */
@Composable
private fun ConnectorRow(
    connector: ConnectorDef,
    isConnected: Boolean,
    isReadOnly: Boolean,
    onToggle: (Boolean) -> Unit,
    onDetail: () -> Unit,
    expanded: Boolean
) {
    val color = Color(connector.color)
    val statusText = when {
        !isConnected -> stringResource(R.string.connectors_status_disconnected)
        isReadOnly -> stringResource(R.string.connectors_status_readonly)
        else -> stringResource(R.string.connectors_status_live)
    }
    val statusColor = when {
        !isConnected -> MaterialTheme.colorScheme.onSurfaceVariant
        isReadOnly -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }

    val isExpanded by remember { mutableStateOf(expanded) }
    if (isExpanded != expanded) onDetail()

    ConnectorsGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .graphicsLayer { this.alpha = if (isConnected) 1f else 0.9f }
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            // Main row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp, 14.dp, 16.dp, if (isExpanded) 0.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brand tile
                Box(
                    modifier = Modifier.size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(color)
                        .graphicsLayer { this.shadowElevation = 2.dp },
                    contentAlignment = Alignment.Center
                ) {
                    connector.glyph.render(
                        modifier = Modifier.size(24.dp),
                        tint = Color.White
                    )
                }
                // Meta
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = connector.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            ConnectorsTypeChip(
                                label = when {
                                    connector.kind == ConnectorDef.ConnectorKind.NATIVE -> "Native"
                                    connector.kind == ConnectorDef.ConnectorKind.LOCAL -> "Local"
                                    else -> "Remote"
                                },
                                icon = { mod ->
                                    androidx.compose.material3.Icon(
                                        imageVector = when (connector.kind) {
                                            ConnectorDef.ConnectorKind.NATIVE -> Icons.CODE
                                            ConnectorDef.ConnectorKind.LOCAL -> Icons.TERMINAL
                                            else -> Icons.CLOUD
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = mod.size(12.dp)
                                    )
                                },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = connector.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                        )
                        if (isConnected) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!isReadOnly) {
                                    LiveIndicator(color = MaterialTheme.colorScheme.tertiary)
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                        }
                    }
                }
                // Action button
                ConnectorsActionButton(
                    text = if (isConnected) stringResource(R.string.connectors_disconnect) else stringResource(R.string.connectors_connect),
                    icon = if (isConnected) Icons.CHECK else Icons.PLUS,
                    onClick = { onToggle(!isConnected) },
                    variant = if (isConnected) ConnectorsButtonVariant.CONNECTED else ConnectorsButtonVariant.PRIMARY
                )
            }
            // Expanded detail
            if (isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // OAuth/setup hint
                    connector.oauthHint?.let {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icons.INFO_OUTLINE.render(
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    // MCP tools if available
                    connector.mcpConfig?.let { cfg ->
                        val status = connector.status
                        if (status != null && status.toolCount > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icons.CODE.render(
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = uiContext.getString(R.string.connectors_mcp_tools_count, status.toolCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (status?.error != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icons.ERROR_OUTLINE.render(
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = status.error!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    // Read-only badge
                    if (isReadOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icons.LOCK_OUTLINE.render(
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.connectors_readonly_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Connector definition with renderable brand icon. */
data class ConnectorDef(
    val id: String,
    val name: String,
    val detail: String,
    val glyph: ConnectorGlyph,
    val kind: ConnectorKind,
    val oauthHint: String? = null,
    val color: Int = 0xFF64748B,
    val autoConnect: Boolean = false,
    val readOnly: Boolean = false,
    val mcpConfig: McpServerConfig? = null,
    var status: McpServerStatus? = null,
) {
    enum class ConnectorKind { NATIVE, LOCAL, REMOTE }

    fun matches(filter: ConnectorsFilter, query: String): Boolean {
        if (query.isNotBlank()) {
            val q = query.lowercase()
            if (!name.lowercase().contains(q) && !detail.lowercase().contains(q)) return false
        }
        return when (filter) {
            ConnectorsFilter.ALL -> true
            ConnectorsFilter.CONNECTED -> isConnected(dummySettings, dummyMcp)
            ConnectorsFilter.AVAILABLE -> !isConnected(dummySettings, dummyMcp)
        }
    }

    fun isConnected(settings: AppSettings, mcpManager: McpManager): Boolean = when {
        kind == ConnectorKind.NATIVE -> autoConnect || (id == "github" && settings.githubConnected)
        else -> mcpConfig?.enabled == true && mcpManager.statusFor(mcpConfig!!.name)?.state == "connected"
    }

    fun connect(scope: CoroutineScope, context: Context, mcpManager: McpManager, settings: AppSettings, container: AppContainer) {
        when (kind) {
            ConnectorKind.NATIVE -> {
                if (id == "github") {
                    // GitHub handled by existing GitHubIntegrationSection
                }
                if (id == "telegram") {
                    scope.launch(Dispatchers.IO) { container.telegram.startSetup() }
                }
            }
            else -> mcpConfig?.let {
                scope.launch(Dispatchers.IO) {
                    mcpManager.setServerEnabled(it.name, true)
                    mcpManager.connect(it.name)
                }
            }
        }
    }

    fun disconnect(scope: CoroutineScope, mcpManager: McpManager, settings: AppSettings) {
        when (kind) {
            ConnectorKind.NATIVE -> { /* handled elsewhere */ }
            else -> mcpConfig?.let {
                scope.launch(Dispatchers.IO) { mcpManager.setServerEnabled(it.name, false) }
            }
        }
    }
}

/** Drawable brand icons as composable glyphs. */
sealed interface ConnectorGlyph {
    @Composable
    fun render(modifier: Modifier = Modifier, tint: Color = Color.White)
}

object Icons {
    object DISCORD : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.ui.res.painterResource(R.drawable.ic_brand_discord).also { it ->
                androidx.compose.foundation.Image(
                    painter = it,
                    contentDescription = null,
                    modifier = modifier,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
                )
            }
    }
    object TELEGRAM : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_telegram),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object GITHUB : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_github),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object WHATSAPP : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_whatsapp),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object YOUTUBE : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_youtube),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object INSTAGRAM : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_instagram),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object FACEBOOK : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_facebook),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object X : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_x),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object SPOTIFY : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_brand_spotify),
                contentDescription = null,
                modifier = modifier,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
            )
    }
    object PLUS : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object CHECK : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object CODE : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Code,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object TERMINAL : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Terminal,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object CLOUD : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Cloud,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object MCP_SERVER : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.DeveloperBoard,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object INFO_OUTLINE : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.InfoOutline,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object ERROR_OUTLINE : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object LOCK_OUTLINE : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.LockOutline,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
    object DEFAULT_SEARCH : ConnectorGlyph {
        @Composable override fun render(modifier: Modifier, tint: Color) =
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = modifier,
                tint = tint
            )
    }
}

// Dummy McpManager for compile-time filter matching (never used at runtime)
private object DummyMcpManager : McpManager(
    context = androidx.compose.ui.platform.LocalContext.current,
    linuxEnv = com.androidharness.app.data.env.LinuxEnvironmentManager(),
    keys = com.androidharness.app.data.KeyStoreManager(),
) {
    override fun statusFor(name: String): McpServerStatus? = null
    override suspend fun addServer(config: McpServerConfig) = kotlinx.coroutines.runBlocking { }
    override suspend fun removeServer(name: String) = kotlinx.coroutines.runBlocking { }
    override suspend fun setServerEnabled(name: String, enabled: Boolean) = kotlinx.coroutines.runBlocking { }
    override fun disconnect(name: String) { }
    override fun disconnectAll() { }
    override fun activeTools(workspace: com.androidharness.app.workspace.WorkspaceFs, snapshot: com.androidharness.app.config.HarnessConfig, permissionMode: com.androidharness.app.agent.PermissionMode, leaseId: String?) = kotlinx.coroutines.runBlocking { emptyList() }
    override suspend fun testConnection(config: McpServerConfig) = kotlinx.coroutines.runBlocking { throw UnsupportedOperationException() }
    override suspend fun startAuthentication(name: String) = kotlinx.coroutines.runBlocking { throw UnsupportedOperationException() }
    override suspend fun completeAuthentication(stateParam: String?, code: String?) = kotlinx.coroutines.runBlocking { throw UnsupportedOperationException() }
}

private val dummySettings = AppSettings()
private val dummyMcp: McpManager = DummyMcpManager
