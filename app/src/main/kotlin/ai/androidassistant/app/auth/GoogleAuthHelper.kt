package ai.androidassistant.app.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import ai.androidassistant.app.R
import ai.androidassistant.app.ui.components.IconBadge
import ai.androidassistant.app.ui.components.ModernSurfaceCard
import ai.androidassistant.app.ui.components.SpatialOrbImage
import ai.androidassistant.app.ui.components.ambientBackdrop
import ai.androidassistant.app.ui.theme.LocalSpatialConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "Auth"
private const val SILENT_SIGN_IN_TIMEOUT_MS = 7_500L

data class AuthUiError(
    val message: String,
    val suggestAddAccount: Boolean = false
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun mapSignInException(error: Throwable): AuthUiError = when (error) {
    is NoCredentialException -> AuthUiError(
        message = "لا يوجد حساب Google مسجّل على هذا الجهاز أو جاهز للمصادقة. أضف حساب Google من إعدادات الجهاز ثم حاول مجددًا.",
        suggestAddAccount = true
    )
    is GetCredentialUnsupportedException -> AuthUiError(
        message = "خدمة تسجيل الدخول غير مدعومة على هذا الجهاز. يرجى تحديث خدمات Google Play."
    )
    is GetCredentialProviderConfigurationException -> AuthUiError(
        message = "تعذر العثور على مزود تسجيل الدخول Google. تحقق من تحديث خدمات Google Play وإعدادات البناء."
    )
    is GetCredentialInterruptedException -> AuthUiError(
        message = "انقطعت عملية تسجيل الدخول مؤقتًا. يرجى المحاولة مرة أخرى."
    )
    is GoogleIdTokenParsingException -> AuthUiError(
        message = "تعذر قراءة رمز الهوية من Google. يرجى المحاولة مجددًا."
    )
    is GetCredentialCustomException -> AuthUiError(
        message = "حدث خطأ من مزود الحساب (${error.type}). تأكد من الاتصال بالإنترنت وإعدادات حساب Google."
    )
    is FirebaseNetworkException -> AuthUiError(
        message = "لا يوجد اتصال مستقر بالإنترنت. تحقق من الشبكة وحاول مرة أخرى."
    )
    is FirebaseAuthUserCollisionException -> AuthUiError(
        message = "هذا البريد الإلكتروني مرتبط بحساب آخر بالفعل."
    )
    is FirebaseAuthInvalidUserException -> AuthUiError(
        message = "هذا الحساب غير مفعّل أو تم تعطيله."
    )
    is FirebaseAuthInvalidCredentialsException -> AuthUiError(
        message = "بيانات اعتماد Google غير صالحة أو منتهية الصلاحية. حاول تسجيل الدخول مجددًا."
    )
    is FirebaseAuthException -> AuthUiError(
        message = "تعذرت المصادقة مع Firebase (${error.errorCode}). تحقق من اتصال الإنترنت وحاول مرة أخرى."
    )
    else -> AuthUiError(
        message = "تعذر إتمام تسجيل الدخول عبر Google. تحقق من الاتصال وحاول مجددًا."
    )
}

/**
 * Silent auto sign-in on cold start using GetGoogleIdOption (one option per request).
 * Timed out gracefully so the interactive Google button is never blocked indefinitely.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        Log.w(TAG, "default_web_client_id missing during silent sign-in", e)
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val response = withTimeoutOrNull(SILENT_SIGN_IN_TIMEOUT_MS) {
                credentialManager.getCredential(activity, request)
            }
            if (response == null) {
                Log.d(TAG, "Silent Google Sign-In timed out after ${SILENT_SIGN_IN_TIMEOUT_MS}ms; falling back to interactive button.")
                onUnauthenticated()
                return@launch
            }
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    Log.w(TAG, "Received blank Google ID token during silent sign-in.")
                    onUnauthenticated()
                    return@launch
                }
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No previously authorized Google account for silent sign-in.")
            onUnauthenticated()
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google Sign-In skipped: ${e.javaClass.simpleName}: ${e.message}")
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (strictly one option per request).
 * Unwraps ContextWrapper recursively and distinguishes user cancellation from real failures.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (AuthUiError) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError(AuthUiError("تعذر تشغيل تسجيل الدخول بدون واجهة Activity نشطة."))
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        Log.e(TAG, "default_web_client_id not found in generated resources", e)
        onAuthError(AuthUiError("إعدادات تسجيل الدخول عبر Google غير مكتملة في المشروع."))
        return
    }
    if (clientId.isBlank()) {
        onAuthError(AuthUiError("معرّف عميل Google غير صالح."))
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                if (token.isBlank()) {
                    onAuthError(AuthUiError("لم تُرجع خدمة Google رمز هوية صالح."))
                    return@launch
                }
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                Log.i(TAG, "Google Sign-In succeeded for ${googleCred.id}")
                onAuthSuccess()
            } else {
                Log.w(TAG, "Unexpected credential type returned: ${cred.type}")
                onAuthError(AuthUiError("نوع بيانات الاعتماد المسترجع غير مدعوم."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on AuthScreen unmount never logs as failure
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}", e)
            onAuthError(mapSignInException(e))
        }
    }
}

/**
 * Signs out cleanly inside NonCancellable: clears Credential Manager state BEFORE Firebase signOut
 * so subsequent sign-ins always allow picking a different Google account.
 */
fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private fun openAddGoogleAccountSettings(context: Context) {
    val addAccountIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
        putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(addAccountIntent) }
        .onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SYNC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val spatial = LocalSpatialConfig.current

    var isLoading by remember { mutableStateOf(false) }
    var isCheckingSilent by remember { mutableStateOf(true) }
    var authError by remember { mutableStateOf<AuthUiError?>(null) }

    val orbOffsetYState = if (spatial.depthEnabled) {
        val floatTransition = rememberInfiniteTransition(label = "auth_orb_float")
        floatTransition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(3200), RepeatMode.Reverse),
            label = "auth_orb_y"
        )
    } else null

    val greetingBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )

    LaunchedEffect(Unit) {
        // Let the initial frame draw and SurfaceSyncGroup complete before binding Credential Manager IPC.
        withFrameNanos { }
        delay(220)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = { isCheckingSilent = false },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .ambientBackdrop()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Floating 3D iridescent AI orb
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(144.dp)
                    .graphicsLayer { translationY = orbOffsetYState?.value ?: 0f }
            ) {
                if (spatial.depthEnabled) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (spatial.isDark) 0.44f else 0.28f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = if (spatial.isDark) 0.24f else 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(106.dp)
                        .then(
                            if (spatial.depthEnabled) {
                                Modifier.shadow(
                                    elevation = 18.dp,
                                    shape = CircleShape,
                                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    spotColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                )
                            } else Modifier
                        )
                        .clip(CircleShape)
                        .border(
                            width = 1.5.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (spatial.isDark) 0.52f else 0.90f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                )
                            ),
                            shape = CircleShape
                        )
                ) {
                    SpatialOrbImage(
                        resId = R.drawable.img_spatial_ai_orb,
                        contentDescription = "Android AI",
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Android AI",
                    style = MaterialTheme.typography.displaySmall.merge(TextStyle(brush = greetingBrush)),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "سجّل الدخول بحساب Google لتفعيل الذاكرة طويلة المدى المتزامنة والوعي السياقي الخاص بك بأمان بين جميع أجهزتك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            ModernSurfaceCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AuthFeatureRow(
                        icon = Icons.Outlined.Psychology,
                        title = "ذاكرة طويلة المدى وملف شخصي",
                        subtitle = "استخلاص التفضيلات وحفظ ملخصات المهام والأرشيف."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.CloudSync,
                        title = "مزامنة سحابية فورية",
                        subtitle = "بيانات معزولة تمامًا لكل مستخدم عبر Firebase Firestore."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.Lock,
                        title = "خصوصية وتحكم كامل",
                        subtitle = "عدّل أو احذف أي معلومة، واستخدم وضع المحادثة الخاصة."
                    )
                }
            }

            AnimatedVisibility(visible = authError != null) {
                authError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = err.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (err.suggestAddAccount) {
                                OutlinedButton(
                                    onClick = { openAddGoogleAccountSettings(context) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("add_google_account_button")
                                ) {
                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("إضافة حساب Google من الإعدادات")
                                }
                            }
                        }
                    }
                }
            }

            // Flagship official-style Google Sign-In pill button
            val buttonShape = RoundedCornerShape(999.dp)
            Button(
                onClick = {
                    if (isLoading) return@Button
                    authError = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { err ->
                            isLoading = false
                            authError = err
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (spatial.isDark) Color(0xFFF8FAFD) else Color.White,
                    contentColor = Color(0xFF1F1F1F),
                    disabledContainerColor = if (spatial.isDark) Color(0xFFCBD5E1) else Color(0xFFE5EAF2),
                    disabledContentColor = Color(0xFF475569)
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = if (spatial.depthEnabled) 8.dp else 1.dp,
                    pressedElevation = 2.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        shape = buttonShape
                    )
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF1A73E8),
                        strokeWidth = 2.2.dp
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "جارٍ تسجيل الدخول…",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    GoogleGLogo(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = "المتابعة باستخدام Google",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isCheckingSilent) {
                        Spacer(Modifier.size(10.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color(0xFF1A73E8).copy(alpha = 0.75f),
                            strokeWidth = 1.8.dp
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "تسجيل دخول آمن ومشفّر عبر Google Credential Manager",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        IconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            size = 42.dp,
            iconSize = 21.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Clean 4-color Google "G" emblem rendered natively on Canvas.
 */
@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // Blue
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Red
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Horizontal blue bar
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, midY),
            end = Offset(size.width - inset * 0.35f, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}
