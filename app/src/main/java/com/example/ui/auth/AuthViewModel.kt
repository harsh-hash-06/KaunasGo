package com.example.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthErrorType
import com.example.data.auth.AuthOutcome
import com.example.data.auth.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthTab {
    SIGN_IN,
    REGISTER,
}

enum class AuthEmailError {
    INVALID_EMAIL,
}

enum class AuthPasswordError {
    TOO_SHORT,
    WEAK_PASSWORD,
}

enum class AuthConfirmPasswordError {
    MISMATCH,
}

enum class AuthBannerError {
    WRONG_CREDENTIALS,
    USER_NOT_FOUND,
    USER_DISABLED,
    EMAIL_IN_USE,
    TOO_MANY_REQUESTS,
    NETWORK_ERROR,
    EMAIL_NOT_ENABLED,
    CANCELLED,
    GENERIC_FAILURE,
}

enum class AuthInfoType {
    VERIFICATION_SENT,
    RESET_SENT,
}

data class AuthUiState(
    val tab: AuthTab = AuthTab.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isBusy: Boolean = false,
    val emailError: AuthEmailError? = null,
    val passwordError: AuthPasswordError? = null,
    val confirmPasswordError: AuthConfirmPasswordError? = null,
    val bannerError: AuthBannerError? = null,
    val infoMessageResType: AuthInfoType? = null,
    val infoEmailArg: String = "",
    val autoSignInAttempted: Boolean = false,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun setTab(tab: AuthTab) {
        _uiState.update {
            it.copy(
                tab = tab,
                emailError = null,
                passwordError = null,
                confirmPasswordError = null,
                bannerError = null,
                infoMessageResType = null,
            )
        }
    }

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                emailError = null,
                bannerError = null,
            )
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                confirmPasswordError = null,
                bannerError = null,
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = null,
                bannerError = null,
            )
        }
    }

    fun attemptAutoSignIn(context: Context) {
        if (_uiState.value.autoSignInAttempted) return
        _uiState.update { it.copy(autoSignInAttempted = true) }
        viewModelScope.launch {
            authRepository.attemptSilentGoogleSignIn(context)
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    bannerError = null,
                )
            }
            when (val outcome = authRepository.signInWithGoogle(context)) {
                is AuthOutcome.Success -> _uiState.update { it.copy(isBusy = false) }
                AuthOutcome.Cancelled -> _uiState.update {
                    it.copy(isBusy = false, bannerError = AuthBannerError.CANCELLED)
                }
                AuthOutcome.EmailAuthNotEnabled -> _uiState.update {
                    it.copy(isBusy = false, bannerError = AuthBannerError.EMAIL_NOT_ENABLED)
                }
                is AuthOutcome.Error -> applyAuthError(outcome.errorType)
                else -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun submitEmailAuth() {
        val state = _uiState.value
        if (state.isBusy) return
        val email = state.email.trim()
        val emailErr = if (!isValidEmail(email)) AuthEmailError.INVALID_EMAIL else null
        val passwordErr = if (state.password.length < 8) AuthPasswordError.TOO_SHORT else null
        val confirmErr = if (state.tab == AuthTab.REGISTER && state.password != state.confirmPassword) {
            AuthConfirmPasswordError.MISMATCH
        } else {
            null
        }

        if (emailErr != null || passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    emailError = emailErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr,
                    bannerError = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    bannerError = null,
                    infoMessageResType = null,
                )
            }
            val outcome = if (state.tab == AuthTab.SIGN_IN) {
                authRepository.signInWithEmail(email, state.password)
            } else {
                authRepository.registerWithEmail(email, state.password)
            }
            when (outcome) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            infoMessageResType = if (state.tab == AuthTab.REGISTER) AuthInfoType.VERIFICATION_SENT else null,
                            infoEmailArg = email,
                        )
                    }
                }
                AuthOutcome.EmailAuthNotEnabled -> _uiState.update {
                    it.copy(isBusy = false, bannerError = AuthBannerError.EMAIL_NOT_ENABLED)
                }
                is AuthOutcome.Error -> applyAuthError(outcome.errorType)
                else -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun sendPasswordReset() {
        val state = _uiState.value
        if (state.isBusy) return
        val email = state.email.trim()
        if (!isValidEmail(email)) {
            _uiState.update { it.copy(emailError = AuthEmailError.INVALID_EMAIL, bannerError = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    bannerError = null,
                )
            }
            when (val outcome = authRepository.sendPasswordReset(email)) {
                is AuthOutcome.PasswordResetSent -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        infoMessageResType = AuthInfoType.RESET_SENT,
                        infoEmailArg = outcome.email,
                    )
                }
                AuthOutcome.EmailAuthNotEnabled -> _uiState.update {
                    it.copy(isBusy = false, bannerError = AuthBannerError.EMAIL_NOT_ENABLED)
                }
                is AuthOutcome.Error -> applyAuthError(outcome.errorType)
                else -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun applyAuthError(errorType: AuthErrorType) {
        when (errorType) {
            AuthErrorType.INVALID_EMAIL -> _uiState.update {
                it.copy(isBusy = false, emailError = AuthEmailError.INVALID_EMAIL, bannerError = null)
            }
            AuthErrorType.WEAK_PASSWORD -> _uiState.update {
                it.copy(isBusy = false, passwordError = AuthPasswordError.WEAK_PASSWORD, bannerError = null)
            }
            AuthErrorType.WRONG_CREDENTIALS -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.WRONG_CREDENTIALS)
            }
            AuthErrorType.USER_NOT_FOUND -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.USER_NOT_FOUND)
            }
            AuthErrorType.USER_DISABLED -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.USER_DISABLED)
            }
            AuthErrorType.EMAIL_IN_USE -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.EMAIL_IN_USE)
            }
            AuthErrorType.TOO_MANY_REQUESTS -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.TOO_MANY_REQUESTS)
            }
            AuthErrorType.NETWORK_ERROR -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.NETWORK_ERROR)
            }
            AuthErrorType.EMAIL_NOT_ENABLED -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.EMAIL_NOT_ENABLED)
            }
            AuthErrorType.GENERIC_FAILURE -> _uiState.update {
                it.copy(isBusy = false, bannerError = AuthBannerError.GENERIC_FAILURE)
            }
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())
    }
}
