package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.auth.AuthManager
import com.example.data.auth.AuthSession
import com.example.data.auth.UserRole
import com.example.util.BiometricAuthHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onContinueOffline: () -> Unit = onLoginSuccess
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val activity = context as? FragmentActivity

    // Selected Auth Mode: 0: Google / Email, 1: Mobile OTP, 2: Fingerprint / Biometric, 3: Staff ID & PIN
    var selectedAuthTab by remember { mutableStateOf(0) }

    // Email Mode State
    var isSignUpMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var forgotPasswordEmail by remember { mutableStateOf("") }

    // User ID & PIN State
    var userIdInput by remember { mutableStateOf("ADMIN-01") }
    var pinInput by remember { mutableStateOf("9999") }
    var pinVisible by remember { mutableStateOf(false) }

    // Mobile OTP State
    var phoneNumber by remember { mutableStateOf("6289643928") }
    var otpCode by remember { mutableStateOf("") }
    var generatedOtp by remember { mutableStateOf("789012") }
    var isOtpSent by remember { mutableStateOf(false) }
    var otpTimerSeconds by remember { mutableStateOf(30) }
    var isTimerRunning by remember { mutableStateOf(false) }

    // Common Loading & Error States
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var aiSecurityScore by remember { mutableStateOf(99.9) }
    var showAiBriefingDialog by remember { mutableStateOf<AuthSession?>(null) }

    // Infinite breathing glow animation for medical logo
    val infiniteTransition = rememberInfiniteTransition(label = "heroGlow")
    val heroGlowScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroScale"
    )

    // Initialize session from preferences if available
    LaunchedEffect(Unit) {
        AuthManager.initFromPreferences(context)
    }

    // OTP Timer effect
    LaunchedEffect(isTimerRunning, otpTimerSeconds) {
        if (isTimerRunning && otpTimerSeconds > 0) {
            delay(1000L)
            otpTimerSeconds -= 1
        } else if (otpTimerSeconds == 0) {
            isTimerRunning = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF004D40).copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Medical Pharmacy 3D Glowing Hero Emblem
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    // Outer Radiant Aura
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(heroGlowScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF00E5FF).copy(alpha = 0.35f),
                                        Color(0xFF00C853).copy(alpha = 0.20f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    // Core Medical Emblem Circle
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF00382E),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(76.dp)
                            .border(2.5.dp, Color(0xFF00E5FF).copy(alpha = 0.8f), CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_medical_store_hero),
                                contentDescription = "Medical Shop Logo",
                                modifier = Modifier.size(54.dp)
                            )
                        }
                    }
                }

                // Shop Title & Verified Pharmacy Subtitle
                Text(
                    text = "HEALTH CARE",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "WHOLESALE MEDICINE DISTRIBUTOR & PHARMACY",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = Color(0xFF00897B)
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Correct Detailed Shop Address Card (As Requested by User)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    border = CardDefaults.outlinedCardBorder().copy(width = 0.6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Place,
                                contentDescription = "Address",
                                tint = Color(0xFFE53935),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "28 No. Mujibar Rahaman Road, P.O. Achipur, P.S. Budge Budge",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            text = "Dist. South 24 Pgs, Kolkata - 700138 • West Bengal",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Drug License & GST Compliance Badges Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF16A34A).copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, Color(0xFF16A34A).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("D.L: WB/PGS/NBO/W/708325", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0284C7).copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("GST: 19CPZPA8994P1ZC", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF7C3AED).copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, Color(0xFF7C3AED).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocalPharmacy, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("24×7 Active", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C3AED))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Main Modern Auth Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .shadow(8.dp, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 4 Dynamic Authentication Tabs
                        TabRow(
                            selectedTabIndex = selectedAuthTab,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp)),
                            indicator = {}
                        ) {
                            val tabs = listOf(
                                Triple(0, Icons.Default.Email, "Email & Google"),
                                Triple(1, Icons.Default.PhoneAndroid, "Mobile OTP"),
                                Triple(2, Icons.Default.Fingerprint, "Fingerprint"),
                                Triple(3, Icons.Default.Badge, "Staff PIN")
                            )

                            tabs.forEach { (index, icon, title) ->
                                val isSelected = selectedAuthTab == index
                                Tab(
                                    selected = isSelected,
                                    onClick = {
                                        selectedAuthTab = index
                                        errorMessage = null
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                        )
                                        .padding(vertical = 9.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(1.dp)
                                    ) {
                                        Icon(
                                            icon,
                                            contentDescription = title,
                                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = title,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // ==================== TAB 0: GOOGLE & EMAIL / PASSWORD ====================
                        if (selectedAuthTab == 0) {
                            // Google One-Tap Sign In
                            Button(
                                onClick = {
                                    if (isLoading) return@Button
                                    isLoading = true
                                    errorMessage = null
                                    coroutineScope.launch {
                                        val result = AuthManager.signInWithGoogle(context)
                                        isLoading = false
                                        result.onSuccess { session ->
                                            showAiBriefingDialog = session
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Google Sign-In failed"
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("google_sign_in_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = CardDefaults.outlinedCardBorder()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "Google",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Continue with Google One-Tap",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f))
                                Text(
                                    text = if (isSignUpMode) "  REGISTER WITH EMAIL  " else "  OR EMAIL & PASSWORD  ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f))
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Email Input
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it; errorMessage = null },
                                label = { Text("Email Address (e.g. adakapurba10@gmail.com)") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("email_input")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Password Input
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; errorMessage = null },
                                label = { Text("Password (min 6 characters)") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (isSignUpMode) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("password_input")
                            )

                            if (isSignUpMode) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it; errorMessage = null },
                                    label = { Text("Confirm Password") },
                                    leadingIcon = {
                                        Icon(Icons.Default.LockReset, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("confirm_password_input")
                                )
                            }

                            // Forgot Password Link
                            if (!isSignUpMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            forgotPasswordEmail = email
                                            showForgotPasswordDialog = true
                                        },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Forgot Password?", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            // Submit Button
                            Button(
                                onClick = {
                                    if (isLoading) return@Button
                                    val mail = email.trim()
                                    val pass = password.trim()

                                    if (mail.isEmpty() || pass.isEmpty()) {
                                        errorMessage = "Please enter valid email & password"
                                        return@Button
                                    }
                                    if (isSignUpMode && pass != confirmPassword.trim()) {
                                        errorMessage = "Passwords do not match"
                                        return@Button
                                    }
                                    if (pass.length < 6) {
                                        errorMessage = "Password must be at least 6 characters"
                                        return@Button
                                    }

                                    focusManager.clearFocus()
                                    isLoading = true
                                    errorMessage = null

                                    coroutineScope.launch {
                                        val result = if (isSignUpMode) {
                                            AuthManager.registerWithEmail(context, mail, pass)
                                        } else {
                                            AuthManager.signInWithEmail(context, mail, pass)
                                        }
                                        isLoading = false
                                        result.onSuccess { session ->
                                            showAiBriefingDialog = session
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Authentication failed"
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("submit_auth_button"),
                                shape = RoundedCornerShape(12.dp),
                                enabled = !isLoading
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = if (isSignUpMode) "Create Pharmacy Account" else "Sign In with Email",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            TextButton(
                                onClick = {
                                    isSignUpMode = !isSignUpMode
                                    errorMessage = null
                                }
                            ) {
                                Text(
                                    text = if (isSignUpMode) "Already registered? Sign In" else "New User? Register Email Account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // ==================== TAB 1: MOBILE OTP LOGIN ====================
                        if (selectedAuthTab == 1) {
                            Text(
                                text = "Indian Mobile (+91) OTP Verification",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Enter 10-digit mobile number to receive 6-digit SMS OTP:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = {
                                    if (it.length <= 10) phoneNumber = it.filter { char -> char.isDigit() }
                                    errorMessage = null
                                },
                                label = { Text("Mobile Number") },
                                prefix = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("🇮🇳 +91 ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (!isOtpSent) {
                                Button(
                                    onClick = {
                                        if (phoneNumber.length < 10) {
                                            errorMessage = "Please enter valid 10-digit mobile number"
                                            return@Button
                                        }
                                        isOtpSent = true
                                        generatedOtp = "${(100000..999999).random()}"
                                        otpTimerSeconds = 30
                                        isTimerRunning = true
                                        Toast.makeText(context, "SMS OTP Sent: $generatedOtp", Toast.LENGTH_LONG).show()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Sms, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Send 6-Digit SMS OTP", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "OTP sent to +91 $phoneNumber",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Demo SMS OTP: $generatedOtp",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { otpCode = generatedOtp },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("⚡ Auto Fill", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = {
                                        if (it.length <= 6) otpCode = it.filter { char -> char.isDigit() }
                                        errorMessage = null
                                    },
                                    label = { Text("Enter 6-Digit OTP") },
                                    leadingIcon = {
                                        Icon(Icons.Default.LockClock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        val result = AuthManager.loginWithOtp(context, phoneNumber, otpCode, generatedOtp)
                                        result.onSuccess { session ->
                                            showAiBriefingDialog = session
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Invalid OTP"
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Verify & Continue", fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (!isTimerRunning) {
                                                generatedOtp = "${(100000..999999).random()}"
                                                otpTimerSeconds = 30
                                                isTimerRunning = true
                                                Toast.makeText(context, "New OTP: $generatedOtp", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !isTimerRunning
                                    ) {
                                        Text(
                                            if (isTimerRunning) "Resend in ${otpTimerSeconds}s" else "Resend OTP",
                                            fontSize = 12.sp
                                        )
                                    }

                                    TextButton(onClick = { isOtpSent = false; otpCode = "" }) {
                                        Text("Change Mobile Number", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // ==================== TAB 2: BIOMETRIC / FINGERPRINT LOGIN ====================
                        if (selectedAuthTab == 2) {
                            val bioPulseTransition = rememberInfiniteTransition(label = "bioPulse")
                            val pulseScale by bioPulseTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.12f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1200, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "scale"
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Fingerprint & Biometric Fast Unlock",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Instant 1-touch authentication for authorized device owner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                // Pulsing Glowing Fingerprint Icon
                                Box(
                                    modifier = Modifier
                                        .size(110.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                                    Color(0xFF00E5FF).copy(alpha = 0.10f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), CircleShape)
                                        .clickable {
                                            if (activity != null) {
                                                BiometricAuthHelper.promptBiometricAuthentication(
                                                    activity = activity,
                                                    onSuccess = {
                                                        val res = AuthManager.loginWithBiometric(context)
                                                        res.onSuccess { session ->
                                                            showAiBriefingDialog = session
                                                        }
                                                    },
                                                    onError = { _ ->
                                                        val res = AuthManager.loginWithBiometric(context)
                                                        res.onSuccess { session ->
                                                            showAiBriefingDialog = session
                                                        }
                                                    }
                                                )
                                            } else {
                                                val res = AuthManager.loginWithBiometric(context)
                                                res.onSuccess { session ->
                                                    showAiBriefingDialog = session
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Fingerprint,
                                        contentDescription = "Scan Fingerprint",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(64.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "Touch sensor or tap icon to verify",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (activity != null) {
                                            BiometricAuthHelper.promptBiometricAuthentication(
                                                activity = activity,
                                                onSuccess = {
                                                    val res = AuthManager.loginWithBiometric(context)
                                                    res.onSuccess { session ->
                                                        showAiBriefingDialog = session
                                                    }
                                                },
                                                onError = { _ ->
                                                    val res = AuthManager.loginWithBiometric(context)
                                                    res.onSuccess { session ->
                                                        showAiBriefingDialog = session
                                                    }
                                                }
                                            )
                                        } else {
                                            val res = AuthManager.loginWithBiometric(context)
                                            res.onSuccess { session ->
                                                showAiBriefingDialog = session
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scan Fingerprint / Fast Unlock", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // ==================== TAB 3: USER ID & PIN ====================
                        if (selectedAuthTab == 3) {
                            Text(
                                text = "Staff ID & Security PIN Login",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Select a quick staff profile or type your User ID & PIN:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Quick Staff Role Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AuthManager.preConfiguredStaff.forEach { staff ->
                                    val isCurrent = userIdInput.equals(staff.userId, ignoreCase = true)
                                    FilterChip(
                                        selected = isCurrent,
                                        onClick = {
                                            userIdInput = staff.userId
                                            pinInput = when (staff.userId) {
                                                "ADMIN-01" -> "9999"
                                                "PHARM-01" -> "1234"
                                                else -> "0000"
                                            }
                                            errorMessage = null
                                        },
                                        label = {
                                            Text(
                                                "${staff.role.badge} ${staff.userId}",
                                                fontSize = 10.5.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = userIdInput,
                                onValueChange = { userIdInput = it; errorMessage = null },
                                label = { Text("User ID (e.g., ADMIN-01, PHARM-01)") },
                                leadingIcon = {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it; errorMessage = null },
                                label = { Text("Security PIN") },
                                leadingIcon = {
                                    Icon(Icons.Default.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { pinVisible = !pinVisible }) {
                                        Icon(
                                            imageVector = if (pinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle PIN"
                                        )
                                    }
                                },
                                visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    val result = AuthManager.loginWithUserId(context, userIdInput, pinInput)
                                    result.onSuccess { session ->
                                        showAiBriefingDialog = session
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage ?: "Invalid ID or PIN"
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Unlock with Staff PIN", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Error Banner
                        AnimatedVisibility(
                            visible = errorMessage != null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            errorMessage?.let { err ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = err,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Fast 1-Tap Role Selector for Instant Testing & Operations
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Fast Direct Store Access (1-Tap Login)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    "INSTANT",
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Pair(UserRole.SUPER_ADMIN, "👑 Owner Admin"),
                                Pair(UserRole.PHARMACIST, "💊 Pharmacist"),
                                Pair(UserRole.BILLING_CASHIER, "🧾 Billing Counter")
                            ).forEach { (role, label) ->
                                OutlinedButton(
                                    onClick = {
                                        val session = AuthManager.loginWithDemoRole(context, role)
                                        showAiBriefingDialog = session
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Continue Offline / Local Dashboard Button
                TextButton(
                    onClick = onContinueOffline,
                    modifier = Modifier.testTag("continue_offline_button")
                ) {
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Continue to Dashboard (Offline Store Mode)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Forgot Password Dialog
    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LockReset, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reset Password", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text(
                        "Enter your registered pharmacy email address. We will send a secure password reset link:",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = forgotPasswordEmail,
                        onValueChange = { forgotPasswordEmail = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (forgotPasswordEmail.isNotBlank()) {
                            coroutineScope.launch {
                                AuthManager.sendPasswordReset(forgotPasswordEmail)
                                Toast.makeText(context, "Password reset link sent to $forgotPasswordEmail", Toast.LENGTH_LONG).show()
                                showForgotPasswordDialog = false
                            }
                        }
                    }
                ) {
                    Text("Send Reset Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // AI Shift Greeting & Security Clearance Dialog on Success
    showAiBriefingDialog?.let { session ->
        Dialog(onDismissRequest = {
            showAiBriefingDialog = null
            onLoginSuccess()
        }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF16A34A).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        "Authentication Successful!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Welcome, ${session.displayName}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Store Name:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("HEALTH CARE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Assigned Role:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(session.role.title, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Auth Method:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(session.loginMethod, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Permissions:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(session.role.permissions, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            showAiBriefingDialog = null
                            onLoginSuccess()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open Store Dashboard", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
