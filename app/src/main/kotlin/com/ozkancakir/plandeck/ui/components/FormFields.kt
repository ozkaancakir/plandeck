package com.ozkancakir.plandeck.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.RoomLimits

/** A single-line field that reports [error] below the input and to screen readers. */
@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textStyle: TextStyle = LocalTextStyle.current,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val supporting = error ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = supporting?.let {
            { Text(it, Modifier.semantics { if (error != null) liveRegion = LiveRegionMode.Polite }) }
        },
        isError = error != null,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        textStyle = textStyle,
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.medium
    )
}

@Composable
fun NameField(value: String, onValueChange: (String) -> Unit, isMissing: Boolean) = FormField(
    value = value,
    onValueChange = { onValueChange(it.take(RoomLimits.NAME_LENGTH)) },
    label = stringResource(R.string.field_name),
    error = stringResource(R.string.error_name).takeIf { isMissing },
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
)

/** The passcode is shared with the team, so it is readable. The password keyboard keeps it out of suggestions. */
@Composable
fun PasscodeField(value: String, onValueChange: (String) -> Unit, hint: String, imeAction: ImeAction) = FormField(
    value = value,
    onValueChange = { onValueChange(it.take(RoomLimits.PASSCODE_LENGTH)) },
    label = stringResource(R.string.field_passcode),
    hint = hint,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction)
)
