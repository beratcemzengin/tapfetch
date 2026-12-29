package app.tapfetch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.tapfetch.BuildConfig
import app.tapfetch.R
import app.tapfetch.data.ResolverSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    form: ResolverSettings?,
    status: SettingsStatus,
    onEdit: (ResolverSettings) -> Unit,
    onSave: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val settings = form ?: return@Scaffold
        val endpointInvalid = status == SettingsStatus.INVALID_ENDPOINT
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.settings_api_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                stringResource(R.string.settings_api_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = settings.endpoint,
                onValueChange = { onEdit(settings.copy(endpoint = it)) },
                label = { Text(stringResource(R.string.settings_endpoint)) },
                placeholder = { Text(stringResource(R.string.settings_endpoint_hint)) },
                supportingText = {
                    Text(
                        stringResource(
                            if (endpointInvalid) {
                                R.string.settings_endpoint_error
                            } else {
                                R.string.settings_endpoint_support
                            },
                        ),
                    )
                },
                isError = endpointInvalid,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = settings.apiKey,
                onValueChange = { onEdit(settings.copy(apiKey = it)) },
                label = { Text(stringResource(R.string.settings_key)) },
                supportingText = { Text(stringResource(R.string.settings_key_support)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onSave,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.settings_save))
            }
            OutlinedButton(
                onClick = onTest,
                enabled = status != SettingsStatus.TESTING && settings.endpoint.isNotBlank(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.settings_test))
            }
            StatusText(status)

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                stringResource(R.string.settings_privacy_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                stringResource(R.string.settings_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusText(status: SettingsStatus) {
    val message = when (status) {
        // Adres hatası kendi alanının altında gösterilir.
        SettingsStatus.NONE, SettingsStatus.INVALID_ENDPOINT -> return
        SettingsStatus.SAVED -> R.string.settings_saved
        SettingsStatus.SAVE_FAILED -> R.string.settings_save_failed
        SettingsStatus.TESTING -> R.string.settings_testing
        SettingsStatus.TEST_OK -> R.string.test_ok
        SettingsStatus.TEST_DENIED -> R.string.test_denied
        SettingsStatus.TEST_NOT_FOUND -> R.string.test_not_found
        SettingsStatus.TEST_SERVER_ERROR -> R.string.test_server_error
        SettingsStatus.TEST_UNREACHABLE -> R.string.test_unreachable
    }
    val color = when (status) {
        SettingsStatus.SAVED, SettingsStatus.TEST_OK -> MaterialTheme.colorScheme.tertiary
        SettingsStatus.TESTING -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }
    Text(
        stringResource(message),
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
