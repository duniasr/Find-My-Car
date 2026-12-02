package com.findmycar.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.findmycar.utils.GoogleSignInHelper
import com.findmycar.utils.GoogleSignInHelper.findActivity
import com.findmycar.utils.GoogleSignInOutcome
import com.findmycar.utils.LoginIdentifierType
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showForgotPasswordDialog by remember { mutableStateOf(false) }

    val onLaunchGoogleSignIn: () -> Unit = {
        if (!uiState.isLoading) {
            if (activity == null) {
                viewModel.setExternalError("No se pudo iniciar el acceso con Google desde este dispositivo.")
            } else {
                coroutineScope.launch {
                    when (val outcome = GoogleSignInHelper.requestGoogleSignIn(activity)) {
                        is GoogleSignInOutcome.IdToken -> {
                            viewModel.handleGoogleIdToken(outcome.token)
                        }
                        is GoogleSignInOutcome.NeedsWebOAuthFallback -> {
                            viewModel.handleGoogleWebSignIn(activity)
                        }
                        is GoogleSignInOutcome.Cancelled -> Unit
                        is GoogleSignInOutcome.Error -> {
                            viewModel.setExternalError(outcome.message)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(uiState.infoMessage) {
        val message = uiState.infoMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessages()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val status = uiState.authStatus) {
                is AuthStatus.NeedsEmailVerification -> {
                    EmailVerificationScreen(
                        email = status.email,
                        isLoading = uiState.isLoading,
                        errorMessage = uiState.errorMessage,
                        onCheckVerified = viewModel::checkEmailVerificationStatus,
                        onResendVerification = viewModel::resendVerificationEmail,
                        onBackToLogin = viewModel::signOut
                    )
                }

                is AuthStatus.NeedsProfileCompletion -> {
                    CompleteGoogleProfileScreen(
                        email = status.email,
                        uiState = uiState,
                        onNameChange = viewModel::updateName,
                        onUsernameChange = viewModel::updateUsername,
                        onPasswordChange = viewModel::updatePassword,
                        onConfirmPasswordChange = viewModel::updateConfirmPassword,
                        onSubmit = viewModel::completeGoogleProfile,
                        onCancelAndSignOut = viewModel::signOut
                    )
                }

                else -> {
                    if (uiState.mode == AuthMode.LOGIN) {
                        LoginScreen(
                            uiState = uiState,
                            onLoginIdentifierChange = viewModel::updateLoginIdentifier,
                            onPasswordChange = viewModel::updatePassword,
                            onSubmitLogin = viewModel::submitLogin,
                            onGoogleSignIn = onLaunchGoogleSignIn,
                            onForgotPasswordClick = { showForgotPasswordDialog = true },
                            onGoToRegister = { viewModel.switchMode(AuthMode.REGISTER) }
                        )
                    } else {
                        RegisterScreen(
                            uiState = uiState,
                            onNameChange = viewModel::updateName,
                            onUsernameChange = viewModel::updateUsername,
                            onEmailChange = viewModel::updateEmail,
                            onPasswordChange = viewModel::updatePassword,
                            onConfirmPasswordChange = viewModel::updateConfirmPassword,
                            onSubmitRegistration = viewModel::submitRegistration,
                            onGoogleSignIn = onLaunchGoogleSignIn,
                            onGoToLogin = { viewModel.switchMode(AuthMode.LOGIN) }
                        )
                    }
                }
            }
        }
    }

    if (showForgotPasswordDialog) {
        val initialEmail = if (uiState.detectedLoginType == LoginIdentifierType.EMAIL) {
            uiState.loginIdentifier
        } else {
            uiState.email
        }
        ForgotPasswordDialog(
            initialEmail = initialEmail,
            onSendLink = { emailInput ->
                showForgotPasswordDialog = false
                viewModel.sendPasswordReset(emailInput)
            },
            onDismiss = { showForgotPasswordDialog = false }
        )
    }
}
