
package com.smartzone.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.LoginUiState

@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onServerUrlChange: (String) -> Unit,
    onSecurityKeyChange: (String) -> Unit,
    onRememberDeviceChange: (Boolean) -> Unit,
    onLogin: () -> Unit
) {

    var passwordVisible by remember {
        mutableStateOf(false)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SmartZoneBackground
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Spacer(Modifier.height(40.dp))

            // Brand logo
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(
                        SmartZonePrimaryContainer,
                        RoundedCornerShape(26.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "SmartZone AI logo",
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(54.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "SmartZone",
                    color = SmartZoneTextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.width(7.dp))

                Text(
                    text = "AI",
                    color = SmartZonePrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "SECURE ACCESS PORTAL",
                color = SmartZoneTextSecondary,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(38.dp))

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    text = "Welcome back",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SmartZoneTextPrimary
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Connect to your intelligent security monitoring system.",
                    color = SmartZoneTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(28.dp))

                // Server address
                Text(
                    text = "SERVER ADDRESS",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = uiState.serverUrl,
                    onValueChange = onServerUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isLoading,
                    singleLine = true,
                    placeholder = {
                        Text("http://10.0.2.2:8000")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = SmartZoneTextSecondary
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = smartZoneTextFieldColors()
                )

                Spacer(Modifier.height(22.dp))

                // Security key
                Text(
                    text = "SECURITY KEY",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = uiState.securityKey,
                    onValueChange = onSecurityKeyChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isLoading,
                    singleLine = true,
                    placeholder = {
                        Text("Enter your security key")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = SmartZoneTextSecondary
                        )
                    },
                    trailingIcon = {

                        IconButton(
                            onClick = {
                                passwordVisible = !passwordVisible
                            }
                        ) {

                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (passwordVisible) {
                                    "Hide security key"
                                } else {
                                    "Show security key"
                                },
                                tint = SmartZoneTextSecondary
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = smartZoneTextFieldColors()
                )

                Spacer(Modifier.height(8.dp))

                // Remember device
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Checkbox(
                        checked = uiState.rememberDevice,
                        onCheckedChange = onRememberDeviceChange,
                        enabled = !uiState.isLoading,
                        colors = CheckboxDefaults.colors(
                            checkedColor = SmartZonePrimary,
                            checkmarkColor = SmartZoneBackground,
                            uncheckedColor = SmartZoneTextMuted
                        )
                    )

                    Text(
                        text = "Remember this device",
                        color = SmartZoneTextSecondary,
                        fontSize = 13.sp
                    )
                }

                // Authentication error
                uiState.errorMessage?.let { message ->

                    Spacer(Modifier.height(8.dp))

                    Surface(
                        color = SmartZoneDanger.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = SmartZoneDanger,
                                modifier = Modifier.size(20.dp)
                            )

                            Spacer(Modifier.width(10.dp))

                            Text(
                                text = message,
                                color = SmartZoneDanger,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Authenticate button
                Button(
                    onClick = onLogin,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SmartZonePrimary,
                        contentColor = SmartZoneBackground,
                        disabledContainerColor =
                            SmartZonePrimary.copy(alpha = 0.5f),
                        disabledContentColor = SmartZoneBackground
                    )
                ) {

                    if (uiState.isLoading) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = SmartZoneBackground,
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(12.dp))

                        Text(
                            text = "Authenticating...",
                            fontWeight = FontWeight.SemiBold
                        )

                    } else {

                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            text = "Authenticate",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = SmartZoneSuccess,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Authorized personnel only",
                    color = SmartZoneTextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "SmartZone AI v1.0.0",
                color = SmartZoneTextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun smartZoneTextFieldColors(): TextFieldColors {

    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = SmartZoneTextPrimary,
        unfocusedTextColor = SmartZoneTextPrimary,

        focusedContainerColor = SmartZoneSurface,
        unfocusedContainerColor = SmartZoneSurface,

        focusedBorderColor = SmartZonePrimary,
        unfocusedBorderColor = SmartZoneBorder,

        focusedPlaceholderColor = SmartZoneTextMuted,
        unfocusedPlaceholderColor = SmartZoneTextMuted,

        cursorColor = SmartZonePrimary,

        disabledTextColor = SmartZoneTextSecondary,
        disabledContainerColor = SmartZoneSurface,
        disabledBorderColor = SmartZoneBorder
    )
}
