package app.medya.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.medya.R
import app.medya.data.ResolverSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    form: ResolverSettings?,
    status: SaveStatus,
    onEdit: (ResolverSettings) -> Unit,
    onSave: () -> Unit,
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
        val endpointInvalid = status == SaveStatus.INVALID_ENDPOINT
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
                style = MaterialTheme.typography.titleMedium,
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
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_save))
            }
            when (status) {
                SaveStatus.SAVED -> Text(stringResource(R.string.settings_saved))
                SaveStatus.FAILED -> Text(
                    stringResource(R.string.settings_save_failed),
                    color = MaterialTheme.colorScheme.error,
                )
                SaveStatus.NONE, SaveStatus.INVALID_ENDPOINT -> Unit
            }
        }
    }
}
