package com.asxar.password.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val AsxarBlack = Color(0xFF060609)
private val AsxarGraphite = Color(0xFF111118)
private val AsxarViolet = Color(0xFF7C3AED)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = AsxarBlack,
                    surface = AsxarGraphite,
                    primary = AsxarViolet,
                    onBackground = Color(0xFFF4F4F5),
                    onSurface = Color(0xFFF4F4F5)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AsxarBlack
                ) {
                    AsxarWelcomeScreen(
                        onRequestAutofillSettings = { openAutofillSettings() },
                        onTriggerBiometric = { onSuccess -> promptBiometric(onSuccess) }
                    )
                }
            }
        }
    }

    private fun openAutofillSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun promptBiometric(onSuccess: () -> Unit) {
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ASXAR PASSWORD")
            .setSubtitle("Verify identity with device biometrics")
            .setNegativeButtonText("Use Master Password")
            .build()
        prompt.authenticate(info)
    }
}

@Composable
fun AsxarWelcomeScreen(
    onRequestAutofillSettings: () -> Unit,
    onTriggerBiometric: (onSuccess: () -> Unit) -> Unit
) {
    var masterPassword by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "ASXAR PASSWORD",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your passwords. Your control.",
            fontSize = 14.sp,
            color = Color(0xFFA1A1AA)
        )
        Spacer(modifier = Modifier.height(28.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = AsxarGraphite),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                if (!unlocked) {
                    OutlinedTextField(
                        value = masterPassword,
                        onValueChange = { masterPassword = it },
                        label = { Text("Master Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { if (masterPassword.length >= 10) unlocked = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AsxarViolet)
                    ) {
                        Text("Unlock Vault")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onTriggerBiometric { unlocked = true } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Unlock with Biometrics")
                    }
                } else {
                    Text("Local Encrypted Vault Unlocked", color = Color(0xFFA78BFA), fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestAutofillSettings,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AsxarViolet)
                    ) {
                        Text("Enable Android Autofill Provider")
                    }
                }
            }
        }
    }
}
