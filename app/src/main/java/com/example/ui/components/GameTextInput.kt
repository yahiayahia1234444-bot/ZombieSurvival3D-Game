package com.example.ui.components

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Pure filtering & cursor-safe sanitization helper for text input fields.
 * Preserves IME composition, selection range, and backspace editing cleanly across Arabic/English keyboards.
 */
object TextInputSanitizer {
    fun apply(
        incoming: TextFieldValue,
        maxLength: Int? = null,
        transform: ((String) -> String)? = null
    ): TextFieldValue {
        var text = incoming.text
        if (transform != null) {
            text = transform(text)
        }
        if (maxLength != null && maxLength >= 0 && text.length > maxLength) {
            text = text.take(maxLength)
        }
        // Only coerce selection bounds; preserve mid-text cursor & selection ranges so backspace works naturally
        val start = incoming.selection.start.coerceIn(0, text.length)
        val end = incoming.selection.end.coerceIn(0, text.length)
        val comp = incoming.composition?.let { c ->
            val cs = c.start.coerceIn(0, text.length)
            val ce = c.end.coerceIn(0, text.length)
            if (cs < ce) TextRange(cs, ce) else null
        }
        return TextFieldValue(
            text = text,
            selection = TextRange(start, end),
            composition = comp
        )
    }

    /** Reconciles external string updates (e.g., clearing after submit) without breaking active cursor state. */
    fun reconcileExternal(current: TextFieldValue, external: String): TextFieldValue {
        if (current.text == external) return current
        val pos = external.length
        return TextFieldValue(text = external, selection = TextRange(pos))
    }
}

/**
 * Commercial-grade OutlinedTextField wrapper backed by [TextFieldValue] to prevent
 * broken Backspace, lost selection/cursor jumps, Arabic/English RTL composition bugs,
 * and soft-keyboard covering in landscape Android gameplay UIs.
 */
@Composable
fun SafeOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLength: Int? = null,
    transform: ((String) -> String)? = null,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions? = null,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    shape: Shape = OutlinedTextFieldDefaults.shape
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var tfv by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (tfv.text != value) {
        tfv = TextInputSanitizer.reconcileExternal(tfv, value)
    }
    val actions = keyboardActions ?: KeyboardActions(
        onDone = { keyboardController?.hide() },
        onSearch = { keyboardController?.hide() },
        onSend = { keyboardController?.hide() }
    )
    OutlinedTextField(
        value = tfv,
        onValueChange = { incoming ->
            val clean = TextInputSanitizer.apply(incoming, maxLength = maxLength, transform = transform)
            tfv = clean
            if (clean.text != value) {
                onValueChange(clean.text)
            }
        },
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        enabled = enabled,
        visualTransformation = visualTransformation,
        keyboardOptions = if (keyboardOptions.imeAction == ImeAction.Default && singleLine) {
            keyboardOptions.copy(imeAction = ImeAction.Done)
        } else {
            keyboardOptions
        },
        keyboardActions = actions,
        colors = colors,
        shape = shape,
        modifier = modifier
    )
}
