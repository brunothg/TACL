/*
 * Copyright (c) 2026. brunothg
 *
 * This program is licensed under the GNU General Public License version 3
 * or (at your option) any later version. See the LICENSE file for details.
 *
 * See the LICENSE file for the full license text.
 *
 */

package alt.foss.brunothg.tacl.ui.components.filter

import alt.foss.brunothg.tacl.R
import alt.foss.brunothg.tacl.TaclApplication
import alt.foss.brunothg.tacl.bl.Call
import alt.foss.brunothg.tacl.service.CallUtils.getDefaultCallRegion
import alt.foss.brunothg.tacl.ui.components.filter.CallEditorUiState.Companion.toUiState
import alt.foss.brunothg.tacl.ui.components.misc.SimpleDialog
import alt.foss.brunothg.tacl.ui.components.misc.SimpleDialogButtons
import alt.foss.brunothg.tacl.ui.components.settings.CallRegionEditor
import alt.foss.brunothg.tacl.ui.components.settings.CallRegionEditorUiState
import alt.foss.brunothg.tacl.ui.theme.TaclPreview
import android.content.Context
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.net.URI
import java.util.Locale

/**
 * UI state for the call editor.
 *
 * @property phoneNumber The phone number (used as the identifier).
 * @property region The region used for normalizing the phone number.
 * @property isRegionEditorVisible True if the region editor is visible.
 * @property regionEditorState The region editors state.
 */
@Immutable
data class CallEditorUiState(
    val phoneNumber: String = "",
    val region: String? = null,
    val isRegionEditorVisible: Boolean = false,
    val regionEditorState: CallRegionEditorUiState = CallRegionEditorUiState(),
) {

    val identifier: URI? = runCatching {
        URI("tel:${phoneNumber.replace(Regex("\\s+"), "")}")
    }.getOrNull()

    val locale: Locale? = runCatching {
        region?.let {
            Locale.Builder()
                .setRegion(it)
                .build()
        }
    }.getOrNull()

    /**
     * True if the name is valid.
     */
    val isPhoneNumberValid: Boolean = identifier != null
            && phoneNumber.isNotBlank()
            && phoneNumber.matches(Regex("^[+\\d\\s().-]+$"))

    /**
     * True if the region is valid.
     */
    val isRegionValid: Boolean = region == null || (
            locale != null
                    && region.isNotBlank()
                    && !isRegionEditorVisible
            )

    /**
     * True if the entire state is valid.
     */
    val isValid: Boolean = runCatching {
        isPhoneNumberValid
                && isRegionValid
    }.getOrNull() ?: false

    /**
     * Map this UI state to the domain model [Call].
     *
     * @param context The [Context] of the application (fallback to applications context).
     * @return The [Call] or null if not a valid convertible state.
     */
    fun toDomain(
        context: Context? = null,
    ): Call? {
        val context = context ?: TaclApplication.context

        return if (
            identifier != null
        ) Call(
            identifier = identifier,
            region = region ?: getDefaultCallRegion(context = context),
        ) else null
    }

    companion object {

        /**
         * Map [Call] to [CallEditorUiState].
         *
         * @return The UI state.
         */
        fun Call.toUiState(): CallEditorUiState {
            return CallEditorUiState(
                phoneNumber = rawPhoneNumber,
                region = region,
            )
        }
    }

}

/**
 * Editor for a [Call].
 *
 * @param state The current UI state.
 * @param onChange Callback when the UI state changes.
 * @param modifier The modifier.
 */
@Composable
fun CallEditor(
    state: CallEditorUiState,
    onChange: (CallEditorUiState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalLocale.current.platformLocale

    Column(
        modifier = modifier
            .focusable(),
    ) {

        OutlinedTextField(
            value = state.phoneNumber,
            label = {
                Text(
                    text = stringResource(R.string.call_editor_phone_number_label)
                )
            },
            singleLine = true,
            maxLines = 1,
            isError = !state.isPhoneNumberValid,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
            ),
            onValueChange = { newPhoneNumber ->
                onChange(state.copy(phoneNumber = newPhoneNumber))
            },
            modifier = Modifier
                .fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.locale?.getDisplayCountry(locale)
                ?: stringResource(R.string.screen_settings_call_region_auto_detect_label),
            label = {
                Text(
                    text = stringResource(R.string.call_editor_region_label)
                )
            },
            readOnly = true,
            singleLine = true,
            maxLines = 1,
            isError = !state.isRegionValid,
            onValueChange = {},
            trailingIcon = {
                IconButton(
                    onClick = {
                        onChange(
                            state.copy(
                                isRegionEditorVisible = true,
                                regionEditorState = CallRegionEditorUiState(
                                    callRegion = state.region,
                                )
                            )
                        )
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_m3_more_vert),
                        contentDescription = stringResource(R.string.call_editor_region_label),
                        modifier = Modifier
                            .padding(end = 8.dp),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth(),
        )

    }

    if (state.isRegionEditorVisible) {
        CallRegionSettingsEditorDialog(
            state = state.regionEditorState,
            onChange = { newState ->
                onChange(state.copy(regionEditorState = newState))
            },
            onCancel = {
                onChange(state.copy(isRegionEditorVisible = false))
            },
            onOk = {
                onChange(
                    state.copy(
                        isRegionEditorVisible = false,
                        region = state.regionEditorState.callRegion,
                    )
                )
            },
        )
    }
}

@Composable
private fun CallRegionSettingsEditorDialog(
    state: CallRegionEditorUiState,
    onChange: (CallRegionEditorUiState) -> Unit,
    onCancel: () -> Unit,
    onOk: () -> Unit,
) {
    val buttons: SimpleDialogButtons = listOf(
        {
            TextButton(
                onClick = onCancel,
            ) {
                Text(stringResource(R.string.misc_action_cancel))
            }
        },
        {
            TextButton(
                onClick = onOk,
            ) {
                Text(stringResource(R.string.misc_action_ok))
            }
        },
    )

    SimpleDialog(
        onDismiss = { },
        header = {
            Text(
                text = stringResource(R.string.call_editor_region_label),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        buttons = buttons,
    ) {
        CallRegionEditor(
            state = state,
            onChange = onChange,
        )
    }
}

@Composable
fun buildPreviewCallEditorState(): CallEditorUiState {
    return Call(
        identifier = URI("tel:+123456789"),
    ).toUiState()
}

@PreviewLightDark
@Composable
fun PreviewCallEditor() {
    TaclPreview {
        CallEditor(
            state = buildPreviewCallEditorState(),
            onChange = {},
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        )
    }
}