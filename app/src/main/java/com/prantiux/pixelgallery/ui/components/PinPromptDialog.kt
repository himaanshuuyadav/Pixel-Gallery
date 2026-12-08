package com.prantiux.pixelgallery.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons

@Composable
fun PinPromptDialog(
    isError: Boolean = false,
    errorMessage: String? = null,
    isVerifying: Boolean = false,
    onPinValueChange: () -> Unit = {},
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Secure Folder PIN")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Please enter your Custom PIN to encrypt these items.")
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 8 && it.all(Char::isDigit)) {
                            pin = it
                            onPinValueChange()
                        }
                    },
                    isError = isError,
                    enabled = !isVerifying,
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        icon = {
            FontIcon(unicode = FontIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val entered = pin
                    pin = ""
                    onConfirm(entered)
                },
                enabled = pin.length >= 4 && !isVerifying
            ) {
                Text(if (isVerifying) "Verifying..." else "Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                pin = ""
                onDismiss()
            }) {
                Text("Cancel")
            }
        }
    )
}
