package com.athif.dozzie

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.navigation.NavController
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.athif.dozzie.ui.theme.BorderColor
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.util.UUID

private const val WEB_CLIENT_ID = "968778247314-bjrqh3cd5bdr1if844sfo2qvdeligoep.apps.googleusercontent.com"

/**
 * Returns true only when a genuinely different user has signed in on this device.
 * An empty [previousUserId] means no previous user — first sign-in ever — so we
 * do NOT clear (the new user starts fresh with no pet to clear anyway).
 */
internal fun shouldClearPetChoice(previousUserId: String, newUserId: String): Boolean =
    previousUserId.isNotEmpty() && previousUserId != newUserId

@Composable
fun AuthScreen(navController: NavController) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()
    var loading      by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Computes the right post-auth destination and navigates there.
    // Suspend so it can read DataStore; always called from within scope.launch.
    suspend fun navigateToApp() {
        val petChosen   = AppPreferences.petChosen(context).first()
        val selectedPet = AppPreferences.selectedPet(context).first()
        val overlayDone = AppPreferences.overlayPromptDone(context).first()
        val dest = computeStartDestination(
            onboardingDone = true,   // already past onboarding to reach AUTH
            loggedIn       = true,   // just signed in
            hasTokens      = true,   // tokens just saved
            petChosen      = petChosen,
            overlayDone    = overlayDone,
            selectedPet    = selectedPet,
        )
        navController.navigate(dest) {
            popUpTo(Routes.AUTH) { inclusive = true }
        }
    }

    fun signInWithGoogle() {
        loading = true
        errorMessage = null
        Log.d("DozzieAuth", "signInWithGoogle start — BASE_URL=${BuildConfig.BASE_URL}")
        // Fresh nonce per attempt — baked into the ID token by Google so the
        // backend can verify this token was requested by this specific sign-in.
        val nonce = UUID.randomUUID().toString()
        scope.launch {
            try {
                // 1. Get the Google ID token via Android Credential Manager
                val cm      = CredentialManager.create(context)
                val option  = GetGoogleIdOption.Builder()
                    .setServerClientId(WEB_CLIENT_ID)
                    .setFilterByAuthorizedAccounts(false)
                    .setNonce(nonce)
                    .build()
                val result     = cm.getCredential(
                    context = context,
                    request = GetCredentialRequest.Builder().addCredentialOption(option).build(),
                )
                val credential = GoogleIdTokenCredential.createFrom(result.credential.data)

                // 2. Send to Dozzie backend — verifies the token and issues session tokens
                val response = ApiClient.getInstance(context)
                    .create(AuthApiService::class.java)
                    .signInWithGoogle(GoogleSignInRequest(credential.idToken, nonce))

                // 3. Persist session tokens (encrypted) and profile (plain DataStore)
                // Read the previously stored userId BEFORE setProfile overwrites it so
                // we can detect when a different account signs in on this device.
                val previousUserId = AppPreferences.userId(context).first()

                SecureStorage.saveTokens(
                    context,
                    accessToken          = response.accessToken,
                    refreshToken         = response.refreshToken,
                    accessTokenExpiresAt = response.expiresAt,
                )
                AppPreferences.setProfile(
                    context,
                    displayName = response.displayName,
                    email       = response.email,
                    photoUrl    = response.photoUrl ?: "",
                    userId      = response.userId,
                )
                AppPreferences.setLoggedIn(context, true)

                // Different user on this device → clear per-user pet selection so
                // they go through the picker.  Same user (e.g. after session expiry)
                // keeps their chosen pet and skips the picker entirely.
                if (shouldClearPetChoice(previousUserId, response.userId)) {
                    Log.d("DozzieAuth", "New user detected — clearing pet choice")
                    AppPreferences.clearPetChoice(context)
                }

                Log.d("DozzieAuth", "Sign-in succeeded")
                navigateToApp()
            } catch (e: GetCredentialException) {
                Log.e("DozzieAuth", "Credential Manager error: ${e.type}", e)
                errorMessage = "Couldn't sign in. Please try again."
            } catch (e: HttpException) {
                val body = e.response()?.errorBody()?.string() ?: "(no body)"
                Log.e("DozzieAuth", "Backend HTTP ${e.code()}: $body", e)
                errorMessage = "Sign-in failed. Please try again."
            } catch (e: Exception) {
                Log.e("DozzieAuth", "Unexpected error: ${e::class.simpleName} — ${e.message}", e)
                errorMessage = "Sign-in failed. Please try again."
            } finally {
                loading = false
            }
        }
    }

    val termsAnnotated = buildAnnotatedString {
        append("By continuing you agree to the ")
        pushStringAnnotation("terms", "terms")
        withStyle(SpanStyle(textDecoration = TextDecoration.Underline, color = KoalaDark)) {
            append("Terms")
        }
        pop()
        append(" and ")
        pushStringAnnotation("privacy", "privacy")
        withStyle(SpanStyle(textDecoration = TextDecoration.Underline, color = KoalaDark)) {
            append("Privacy Policy")
        }
        pop()
        append(".")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream)
            .systemBarsPadding(),
    ) {
        // Main content — truly centred
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text       = "Welcome to Dozzie",
                fontFamily = Fredoka,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 34.sp,
                color      = KoalaDark,
                textAlign  = TextAlign.Center,
            )

            Spacer(Modifier.height(50.dp))

            // Static koala image — pre-cut PNG, no gap to button below
            Image(
                painter            = painterResource(R.drawable.login_koala),
                contentDescription = null,
                contentScale       = ContentScale.Fit,
                modifier           = Modifier.fillMaxWidth(0.68f),
            )

            // Google sign-in button — flush below image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .border(1.5.dp, BorderColor, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(22.dp),
                        color       = KoalaDark,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Button(
                        onClick   = { signInWithGoogle() },
                        colors    = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor   = KoalaDark,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp),
                        modifier  = Modifier.fillMaxWidth().height(58.dp),
                    ) {
                        Image(
                            painter            = painterResource(R.drawable.ic_google),
                            contentDescription = null,
                            modifier           = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(
                            "Continue with Google",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 17.sp,
                            color      = KoalaDark,
                        )
                    }
                }
            }

            errorMessage?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Color.Red, fontSize = 14.sp, fontFamily = Nunito, textAlign = TextAlign.Center)
            }
        }

        // Terms pinned to bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ClickableText(
                text  = termsAnnotated,
                style = TextStyle(
                    fontFamily = Nunito,
                    fontSize   = 13.sp,
                    color      = MutedText,
                    textAlign  = TextAlign.Center,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                onClick  = { offset ->
                    termsAnnotated.getStringAnnotations("terms", offset, offset)
                        .firstOrNull()?.let { AppLinks.openUrl(context, AppLinks.TERMS) }
                    termsAnnotated.getStringAnnotations("privacy", offset, offset)
                        .firstOrNull()?.let { AppLinks.openUrl(context, AppLinks.PRIVACY_POLICY) }
                },
            )
        }
    }
}

