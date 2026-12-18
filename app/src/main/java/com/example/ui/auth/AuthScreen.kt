package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.KaunasGoLogo
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InputBorder
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SoftGrey
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TrolleyGreen
import com.example.ui.theme.kaunasOutlinedTextFieldColors

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    attemptSilentAutoSignIn: Boolean = true,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(attemptSilentAutoSignIn) {
        if (attemptSilentAutoSignIn) {
            viewModel.attemptAutoSignIn(context)
        }
    }

    val inputColors = kaunasOutlinedTextFieldColors()
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalText)

    val emailErrorText = when (state.emailError) {
        AuthEmailError.INVALID_EMAIL -> stringResource(R.string.auth_error_invalid_email)
        null -> null
    }
    val passwordErrorText = when (state.passwordError) {
        AuthPasswordError.TOO_SHORT -> stringResource(R.string.auth_error_short_password)
        AuthPasswordError.WEAK_PASSWORD -> stringResource(R.string.auth_error_weak_password)
        null -> null
    }
    val confirmErrorText = when (state.confirmPasswordError) {
        AuthConfirmPasswordError.MISMATCH -> stringResource(R.string.auth_error_password_mismatch)
        null -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Refined purple gradient hero card with custom KaunasGo logo
            Surface(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = DeepPurple.copy(alpha = 0.28f),
                        spotColor = DeepPurple.copy(alpha = 0.28f),
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(PrimaryPurple, DeepPurple)))
                        .padding(24.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SurfaceWhite.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                KaunasGoLogo(size = 44.dp, withPurpleBadge = false)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.auth_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SurfaceWhite,
                                )
                                Text(
                                    text = stringResource(R.string.auth_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SurfaceWhite.copy(alpha = 0.88f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.auth_gate_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SurfaceWhite.copy(alpha = 0.92f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Main authentication white card
            Surface(
                color = SurfaceWhite,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = DeepPurple.copy(alpha = 0.12f),
                        spotColor = DeepPurple.copy(alpha = 0.12f),
                    ),
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    // Google Sign-In via Credential Manager
                    OutlinedButton(
                        onClick = { viewModel.signInWithGoogle(context) },
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.25.dp, InputBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SoftGrey,
                            contentColor = CharcoalText,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(SurfaceWhite),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = PrimaryPurple,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.auth_sign_in_google),
                            style = MaterialTheme.typography.labelLarge,
                            color = CharcoalText,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = HairlineDivider)
                    Spacer(modifier = Modifier.height(18.dp))

                    // Segmented pill switcher for Sign In / Register
                    Surface(
                        color = SoftGrey,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AuthSegmentPill(
                                label = stringResource(R.string.auth_tab_sign_in),
                                selected = state.tab == AuthTab.SIGN_IN,
                                enabled = !state.isBusy,
                                onClick = { viewModel.setTab(AuthTab.SIGN_IN) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_sign_in"),
                            )
                            AuthSegmentPill(
                                label = stringResource(R.string.auth_tab_register),
                                selected = state.tab == AuthTab.REGISTER,
                                enabled = !state.isBusy,
                                onClick = { viewModel.setTab(AuthTab.REGISTER) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_register"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = state.email,
                        onValueChange = viewModel::onEmailChange,
                        enabled = !state.isBusy,
                        isError = emailErrorText != null,
                        supportingText = emailErrorText?.let { msg ->
                            {
                                Text(
                                    text = msg,
                                    color = AlertCoral,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("auth_email_error"),
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.auth_email_label)) },
                        placeholder = { Text("name@example.com") },
                        textStyle = inputTextStyle,
                        colors = inputColors,
                        leadingIcon = {
                            Icon(Icons.Filled.Email, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        enabled = !state.isBusy,
                        isError = passwordErrorText != null,
                        supportingText = passwordErrorText?.let { msg ->
                            {
                                Text(
                                    text = msg,
                                    color = AlertCoral,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("auth_password_error"),
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.auth_password_label)) },
                        placeholder = { Text("••••••••") },
                        textStyle = inputTextStyle,
                        colors = inputColors,
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("password_visibility_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.auth_password_hide_cd else R.string.auth_password_show_cd,
                                    ),
                                    tint = MutedSlate,
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (state.tab == AuthTab.SIGN_IN) ImeAction.Done else ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                    )

                    if (state.tab == AuthTab.REGISTER) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = state.confirmPassword,
                            onValueChange = viewModel::onConfirmPasswordChange,
                            enabled = !state.isBusy,
                            isError = confirmErrorText != null,
                            supportingText = confirmErrorText?.let { msg ->
                                {
                                    Text(
                                        text = msg,
                                        color = AlertCoral,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.testTag("auth_confirm_password_error"),
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.auth_confirm_password_label)) },
                            placeholder = { Text("••••••••") },
                            textStyle = inputTextStyle,
                            colors = inputColors,
                            leadingIcon = {
                                Icon(Icons.Filled.Lock, contentDescription = null)
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_confirm_password_input"),
                        )
                    }

                    // Server / Network Error Banner (always plain human language)
                    val resolvedBannerError = when (state.bannerError) {
                        AuthBannerError.WRONG_CREDENTIALS -> stringResource(R.string.auth_error_wrong_credentials)
                        AuthBannerError.USER_NOT_FOUND -> stringResource(R.string.auth_error_user_not_found)
                        AuthBannerError.USER_DISABLED -> stringResource(R.string.auth_error_user_disabled)
                        AuthBannerError.EMAIL_IN_USE -> stringResource(R.string.auth_error_email_in_use)
                        AuthBannerError.TOO_MANY_REQUESTS -> stringResource(R.string.auth_error_too_many_requests)
                        AuthBannerError.NETWORK_ERROR -> stringResource(R.string.auth_error_network)
                        AuthBannerError.EMAIL_NOT_ENABLED -> stringResource(R.string.auth_error_email_not_enabled)
                        AuthBannerError.CANCELLED -> stringResource(R.string.auth_error_cancelled)
                        AuthBannerError.GENERIC_FAILURE -> stringResource(R.string.auth_error_generic)
                        null -> null
                    }

                    if (resolvedBannerError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = AlertCoral.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = resolvedBannerError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlertCoral,
                                )
                                if (state.bannerError == AuthBannerError.EMAIL_NOT_ENABLED) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = { viewModel.signInWithGoogle(context) },
                                        enabled = !state.isBusy,
                                        modifier = Modifier.testTag("error_banner_google_fallback"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.auth_sign_in_google),
                                            color = PrimaryPurple,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val resolvedInfo = when (state.infoMessageResType) {
                        AuthInfoType.VERIFICATION_SENT -> stringResource(R.string.auth_verification_sent)
                        AuthInfoType.RESET_SENT -> stringResource(R.string.auth_reset_sent, state.infoEmailArg)
                        null -> null
                    }
                    if (resolvedInfo != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = TrolleyGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = resolvedInfo,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CharcoalText,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = viewModel::submitEmailAuth,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryPurple,
                            contentColor = SurfaceWhite,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("email_auth_submit_button"),
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                color = SurfaceWhite,
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("auth_loading_indicator"),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    if (state.tab == AuthTab.SIGN_IN) R.string.auth_sign_in_email else R.string.auth_create_account,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = SurfaceWhite,
                            )
                        }
                    }

                    if (state.tab == AuthTab.SIGN_IN) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = viewModel::sendPasswordReset,
                                enabled = !state.isBusy,
                                modifier = Modifier.testTag("forgot_password_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_forgot_password),
                                    color = PrimaryPurple,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.auth_privacy_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate,
                )
            }
        }
    }
}

@Composable
private fun AuthSegmentPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) SurfaceWhite else SoftGrey,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) PrimaryPurple else MutedSlate,
            )
        }
    }
}
