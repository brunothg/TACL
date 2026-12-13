/*
 * Copyright (c) 2026. brunothg
 *
 * This program is licensed under the GNU General Public License version 3
 * or (at your option) any later version. See the LICENSE file for details.
 *
 * See the LICENSE file for the full license text.
 *
 */

package alt.foss.brunothg.tacl.ui.screens.main

import alt.foss.brunothg.tacl.R
import alt.foss.brunothg.tacl.bl.filter.CallFilter
import alt.foss.brunothg.tacl.bl.filter.CallFilter.Companion.filterCallWithIntermediate
import alt.foss.brunothg.tacl.bl.filter.FilterAction
import alt.foss.brunothg.tacl.bl.filter.FilterTrace
import alt.foss.brunothg.tacl.bl.filter.FilterTraceEntry
import alt.foss.brunothg.tacl.bl.filter.matchers.RegexCallMatcher
import alt.foss.brunothg.tacl.bl.repository.CallFilterRepository
import alt.foss.brunothg.tacl.misc.LoadState
import alt.foss.brunothg.tacl.ui.components.filter.CallEditor
import alt.foss.brunothg.tacl.ui.components.filter.CallEditorUiState
import alt.foss.brunothg.tacl.ui.components.filter.CallFilterListItem
import alt.foss.brunothg.tacl.ui.components.filter.FilterActionIndicator
import alt.foss.brunothg.tacl.ui.components.misc.BackButton
import alt.foss.brunothg.tacl.ui.components.misc.LoadingIndicator
import alt.foss.brunothg.tacl.ui.components.misc.SimpleDialog
import alt.foss.brunothg.tacl.ui.components.misc.SimpleDialogButtons
import alt.foss.brunothg.tacl.ui.misc.Delayed
import alt.foss.brunothg.tacl.ui.misc.PreviewUtils.withPreviewFallback
import alt.foss.brunothg.tacl.ui.theme.TaclPreview
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * UI state for the debug screen.
 */
@Immutable
data class DebugUiState(
    val isEditorVisible: Boolean = false,
    val editorState: CallEditorUiState = CallEditorUiState(),
    val filterTrace: LoadState<FilterTrace?> = LoadState.Loading,
)

/**
 * ViewModel for the debug screen.
 */
interface DebugViewModel {
    /**
     * The current UI state.
     */
    val uiState: StateFlow<DebugUiState>

    /**
     * Set the editor state.
     */
    fun onEditorStateChange(state: CallEditorUiState)

    /**
     * Set the editor visibility.
     *
     * @param visible The new editor visibility.
     */
    fun onEditorVisibilityChange(visible: Boolean)
}

@HiltViewModel
class HiltDebugViewModel @Inject constructor(
    callFilterRepository: CallFilterRepository,
) : ViewModel(), DebugViewModel {

    private val _editorState: MutableStateFlow<CallEditorUiState> = MutableStateFlow(
        CallEditorUiState()
    )

    private val _isEditorVisible: MutableStateFlow<Boolean> = MutableStateFlow(
        false
    )

    private val _callFilters = callFilterRepository.callFilters
        .map { LoadState.Loaded(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LoadState.Loading,
        )

    override val uiState: StateFlow<DebugUiState> = combine(
        _editorState,
        _isEditorVisible,
        _callFilters,
    ) { editorState, isEditorVisible, callFilters ->

        val call = if (editorState.isValid) editorState.toDomain() else null
        val filterTrace = callFilters.let {
            when (it) {
                is LoadState.Loading -> it
                is LoadState.Loaded -> LoadState.Loaded(
                    if (call != null) it.value.filterCallWithIntermediate(call)
                    else null
                )
            }
        }

        DebugUiState(
            editorState = editorState,
            isEditorVisible = isEditorVisible,
            filterTrace = filterTrace,
        ).also {
            Log.d("DebugViewModel", "uiState: $it")
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DebugUiState(),
    )

    override fun onEditorStateChange(state: CallEditorUiState) {
        _editorState.value = state
    }

    override fun onEditorVisibilityChange(visible: Boolean) {
        _isEditorVisible.value = visible
    }

}

/**
 * Screen displaying the debug simulator.
 *
 * @param navigation The screen navigation.
 */
@Composable
fun DebugScreen(
    navigation: ScreenNavigation,
    viewModel: DebugViewModel = withPreviewFallback(
        { hiltViewModel<HiltDebugViewModel>() },
        { buildPreviewDebugViewModel() }
    )
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            DebugTopBar(
                onBack = navigation.onBack,
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding),
        ) {
            DebugCallEditorPane(
                editorState = uiState.editorState,
                editorVisibility = uiState.isEditorVisible,
                onEditorChange = { newState ->
                    viewModel.onEditorStateChange(newState)
                },
                onEditorVisibility = { newVisibility ->
                    viewModel.onEditorVisibilityChange(newVisibility)
                }
            )
            when (val filterTraceState = uiState.filterTrace) {
                is LoadState.Loading -> {
                    Delayed(200.milliseconds) {
                        LoadingIndicator()
                    }
                }

                is LoadState.Loaded -> {
                    DebugFilterTracePane(
                        filterTrace = filterTraceState.value
                    )
                }
            }
        }
    }
}

@Composable
private fun DebugCallEditorPane(
    editorState: CallEditorUiState,
    editorVisibility: Boolean,
    onEditorChange: (CallEditorUiState) -> Unit,
    onEditorVisibility: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
) {
    val focusManager = LocalFocusManager.current
    val isPreview = LocalInspectionMode.current

    Row(
        modifier = modifier
            .clip(
                RoundedCornerShape(
                    bottomStart = 5.dp,
                    bottomEnd = 5.dp,
                )
            )
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(contentPadding),
    ) {
        OutlinedTextField(
            singleLine = true,
            value = editorState.phoneNumber,
            isError = !editorState.isValid,
            readOnly = isPreview,
            onValueChange = { newValue ->
                onEditorChange(editorState.copy(phoneNumber = newValue))
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_m3_call),
                    contentDescription = stringResource(R.string.screen_debug_phone_number_label),
                )
            },
            placeholder = {
                Text(stringResource(R.string.screen_debug_phone_number_label))
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        onEditorVisibility(!editorVisibility)
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_m3_more_vert),
                        contentDescription = stringResource(R.string.screen_debug_phone_number_label),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
            }),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth(),
        )
    }

    if (editorVisibility) {
        CallEditorDialog(
            editorState = editorState,
            onEditorChange = onEditorChange,
            onOk = {
                onEditorVisibility(false)
            },
        )
    }
}

@Composable
private fun CallEditorDialog(
    editorState: CallEditorUiState,
    onEditorChange: (CallEditorUiState) -> Unit,
    onOk: () -> Unit,
) {
    val buttons: SimpleDialogButtons = listOf(
        {
            TextButton(
                onClick = onOk,
            ) {
                Text(stringResource(R.string.misc_action_ok))
            }
        },
    )

    SimpleDialog(
        onDismiss = onOk,
        header = {
            Text(
                text = stringResource(R.string.screen_debug_call_label),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        buttons = buttons,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState()),
        ) {
            CallEditor(
                state = editorState,
                onChange = onEditorChange,
            )
        }
    }
}

@Composable
private fun DebugFilterTracePane(
    filterTrace: FilterTrace?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val trace = filterTrace?.first
    val result = filterTrace?.second ?: FilterAction.NOTHING

    Column(
        modifier = modifier
            .fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f),
            contentPadding = contentPadding,
        ) {
            if (trace.isNullOrEmpty()) {
                item {
                    DebugTraceNoItem(
                        modifier = Modifier
                            .fillParentMaxSize(),
                    )
                }
            } else {
                items(
                    items = trace,
                    key = { it.first.id.value },
                ) { item ->
                    DebugTraceItem(
                        item = item,
                    )
                    HorizontalDivider(
                        thickness = DividerDefaults.Thickness * 2,
                        modifier = Modifier
                            .padding(vertical = 5.dp),
                    )
                }
            }
        }

        DebugFilterResult(
            filterResult = result,
        )
    }
}

@Composable
private fun DebugTraceItem(
    item: FilterTraceEntry,
    modifier: Modifier = Modifier,
) {
    val indentPadding = PaddingValues(
        horizontal = 16.dp,
        vertical = 12.dp,
    )

    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = stringResource(R.string.screen_debug_input_label),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        CallFilterListItem(
            callFilter = item.first,
            padding = indentPadding,
        )

        HorizontalDivider(
            modifier = Modifier
                .padding(vertical = 5.dp),
        )

        Text(
            text = stringResource(R.string.screen_debug_output_label),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FilterActionIndicator(
            action = item.second,
            modifier = Modifier
                .padding(indentPadding)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun DebugTraceNoItem(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.screen_debug_no_trace_message),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DebugFilterResult(
    filterResult: FilterAction,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(
                RoundedCornerShape(
                    topStart = 5.dp,
                    topEnd = 5.dp,
                )
            )
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.screen_debug_result_label),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(
                modifier = Modifier
                    .width(16.dp),
            )
            FilterActionIndicator(
                action = filterResult,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DebugTopBar(
    onBack: (() -> Unit)? = null,
) {
    TopAppBar(
        title = {
            Text(stringResource(R.string.screen_debug_label))
        },
        navigationIcon = {
            if (onBack != null) {
                BackButton(
                    onBack = onBack,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
fun buildPreviewDebugViewModel(): DebugViewModel {
    return object : DebugViewModel {
        override val uiState: StateFlow<DebugUiState> = MutableStateFlow(
            DebugUiState(
                filterTrace = LoadState.Loaded(
                    (1..10).map { index ->
                        CallFilter(
                            orderIndex = index,
                            name = "Index $index",
                            description = "Description $index",
                            matcher = RegexCallMatcher(
                                regex = ".*".toRegex()
                            ),
                            action = FilterAction(),
                        ) to FilterAction()
                    } to FilterAction()
                ),
            )
        )

        override fun onEditorStateChange(state: CallEditorUiState) {
            error("Preview only")
        }

        override fun onEditorVisibilityChange(visible: Boolean) {
            error("Preview only")
        }

    }
}

@PreviewLightDark
@Composable
fun PreviewDebugScreen() {
    TaclPreview {
        DebugScreen(
            navigation = buildPreviewScreenNavigation(),
        )
    }
}
