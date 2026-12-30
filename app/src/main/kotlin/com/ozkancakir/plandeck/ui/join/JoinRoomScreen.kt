package com.ozkancakir.plandeck.ui.join

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.RoomCode
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.ui.components.FormField
import com.ozkancakir.plandeck.ui.components.FormSubmitBar
import com.ozkancakir.plandeck.ui.components.NameField
import com.ozkancakir.plandeck.ui.components.PasscodeField
import com.ozkancakir.plandeck.ui.components.ScreenTopBar
import com.ozkancakir.plandeck.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun JoinRoomScreen(
    form: JoinRoomForm,
    isBusy: Boolean,
    failure: RoomFailure?,
    onEdit: (JoinRoomForm.() -> JoinRoomForm) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun submit() {
        onSubmit()
        if (!form.isComplete) scope.launch { scrollState.animateScrollTo(0) }
    }

    Scaffold(
        topBar = { ScreenTopBar(stringResource(R.string.join_title), onBack) },
        bottomBar = { FormSubmitBar(stringResource(R.string.join_submit), isBusy, failure, ::submit) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(scrollState).padding(Spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.widthIn(max = Spacing.maxContentWidth),
                verticalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                CodeField(form, onEdit)
                NameField(form.name, { onEdit { copy(name = it) } }, form.isNameMissing)
                PasscodeField(
                    value = form.passcode,
                    onValueChange = { onEdit { copy(passcode = it) } },
                    hint = stringResource(R.string.field_passcode_join_hint),
                    imeAction = ImeAction.Done
                )
            }
        }
    }
}

/** Large and spaced like the code on the host's screen, so both are easy to compare. */
@Composable
private fun CodeField(form: JoinRoomForm, onEdit: (JoinRoomForm.() -> JoinRoomForm) -> Unit) = FormField(
    value = form.code,
    onValueChange = { onEdit { copy(code = it) } },
    label = stringResource(R.string.field_code),
    hint = stringResource(R.string.field_code_hint),
    error = stringResource(R.string.error_code).takeIf { form.isCodeInvalid },
    keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.Characters,
        autoCorrectEnabled = false,
        imeAction = ImeAction.Next
    ),
    textStyle = MaterialTheme.typography.displaySmall.copy(letterSpacing = 4.sp),
    visualTransformation = CodeGap
)

/** Shows a gap in the middle of the code without adding it to the text. */
private val CodeGap = VisualTransformation { code ->
    val half = RoomCode.LENGTH / 2
    val shown = if (code.length > half) RoomCode.format(code.text) else code.text
    TransformedText(
        AnnotatedString(shown),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = if (offset > half) offset + 1 else offset
            override fun transformedToOriginal(offset: Int) = if (offset > half) offset - 1 else offset
        }
    )
}
