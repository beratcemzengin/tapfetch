package app.tapfetch.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tapfetch.R
import app.tapfetch.data.DownloadItem
import app.tapfetch.data.LinkParser
import app.tapfetch.data.ParsedLink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    input: String,
    state: DownloadState,
    downloads: List<DownloadItem>?,
    showConnectHint: Boolean,
    onInputChange: (String) -> Unit,
    onPasteAndDownload: () -> Unit,
    onDownload: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit,
    onRemove: (DownloadItem) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Logo()
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "link") {
                LinkCard(input, state, onInputChange, onPasteAndDownload, onDownload, onOpenSettings)
            }
            if (showConnectHint) {
                item(key = "connect") { ConnectHint(onOpenSettings) }
            }
            item(key = "title") {
                Text(
                    stringResource(R.string.downloads),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 4.dp),
                )
            }
            if (downloads?.isEmpty() == true) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.downloads_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            items(downloads.orEmpty(), key = DownloadItem::id) { item ->
                DownloadRow(
                    item = item,
                    onOpen = { onOpen(item) },
                    onShare = { onShare(item) },
                    onRetry = { onRetry(item) },
                    onRemove = { onRemove(item) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun Logo() {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Brand.Cobalt),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(62.dp),
        )
    }
}

@Composable
private fun LinkCard(
    input: String,
    state: DownloadState,
    onInputChange: (String) -> Unit,
    onPasteAndDownload: () -> Unit,
    onDownload: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val resolving = state == DownloadState.Resolving
    val submit = {
        focus.clearFocus()
        if (input.isBlank()) onPasteAndDownload() else onDownload()
    }
    Surface(
        color = Brand.Cobalt,
        contentColor = Color.White,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.hero_title),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            TextField(
                value = input,
                onValueChange = onInputChange,
                placeholder = { Text(stringResource(R.string.link_placeholder)) },
                trailingIcon = if (input.isEmpty()) {
                    null
                } else {
                    {
                        IconButton(onClick = { onInputChange("") }, enabled = !resolving) {
                            Icon(
                                painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.clear),
                            )
                        }
                    }
                },
                readOnly = resolving,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedTextColor = Brand.Ink,
                    unfocusedTextColor = Brand.Ink,
                    focusedPlaceholderColor = PlaceholderColor,
                    unfocusedPlaceholderColor = PlaceholderColor,
                    focusedTrailingIconColor = Brand.Ink,
                    unfocusedTrailingIconColor = Brand.Ink,
                    cursorColor = Brand.Cobalt,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            linkKind(input)?.let { kind ->
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        kind,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Button(
                onClick = submit,
                enabled = !resolving,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand.Mint,
                    contentColor = Brand.Ink,
                    disabledContainerColor = Brand.Mint.copy(alpha = 0.7f),
                    disabledContentColor = Brand.Ink,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            ) {
                if (resolving) {
                    CircularProgressIndicator(
                        Modifier.size(22.dp),
                        color = Brand.Ink,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Icon(
                        painterResource(
                            if (input.isBlank()) R.drawable.ic_paste else R.drawable.ic_download,
                        ),
                        contentDescription = null,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(
                        when {
                            resolving -> R.string.resolving
                            input.isBlank() -> R.string.paste_and_download
                            else -> R.string.download
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            AnimatedVisibility(visible = state is DownloadState.Failed || state is DownloadState.Queued) {
                ResultMessage(state, onOpenSettings)
            }
        }
    }
}

@Composable
private fun ResultMessage(state: DownloadState, onOpenSettings: () -> Unit) {
    val message = when (state) {
        is DownloadState.Failed -> stringResource(state.message)
        is DownloadState.Queued -> stringResource(R.string.download_queued, state.fileName)
        else -> return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (state is DownloadState.Failed && state.needsService) {
            TextButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.textButtonColors(contentColor = Brand.Mint),
            ) {
                Text(stringResource(R.string.connect_action), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConnectHint(onOpenSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.connect_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.connect_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.connect_action)) }
        }
    }
}

/** Yazılan linkin türünü, düğmeye basılmadan önce gösterir. */
@Composable
private fun linkKind(input: String): String? = when (val link = remember(input) { LinkParser.parse(input) }) {
    is ParsedLink.Social -> link.platform.label
    is ParsedLink.Direct -> stringResource(R.string.kind_file)
    is ParsedLink.Unknown -> stringResource(R.string.kind_other)
    is ParsedLink.Invalid -> null
}

private val PlaceholderColor = Color(0xFF666D82)
