package com.asxar.password.autofill

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.autofill.AutofillManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class AutofillAuthActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val targetDomain = intent.getStringExtra("target_domain") ?: ""
        val mode = intent.getStringExtra("mode") ?: "fill"

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF060609),
                    surface = Color(0xFF111118),
                    primary = Color(0xFF7C3AED),
                    onBackground = Color(0xFFF4F4F5),
                    onSurface = Color(0xFFF4F4F5)
                )
            ) {
                var masterPassword by remember { mutableStateOf("") }
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF060609)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (mode == "save") "Save Password to ASXAR" else "Unlock ASXAR Autofill",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = targetDomain.ifBlank { "Local Encrypted Vault" },
                            color = Color(0xFFA1A1AA)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = masterPassword,
                            onValueChange = { masterPassword = it },
                            label = { Text("Master Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (masterPassword.length >= 10) {
                                    setResult(Activity.RESULT_OK, Intent())
                                    finish()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (mode == "save") "Confirm Save" else "Verify & Continue")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val manager = BiometricManager.from(this@AutofillAuthActivity)
                                if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS) {
                                    val prompt = BiometricPrompt(
                                        this@AutofillAuthActivity,
                                        ContextCompat.getMainExecutor(this@AutofillAuthActivity),
                                        object : BiometricPrompt.AuthenticationCallback() {
                                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                                setResult(Activity.RESULT_OK, Intent())
                                                finish()
                                            }
                                        }
                                    )
                                    val info = BiometricPrompt.PromptInfo.Builder()
                                        .setTitle("ASXAR PASSWORD")
                                        .setSubtitle("Authenticate autofill access")
                                        .setNegativeButtonText("Cancel")
                                        .build()
                                    prompt.authenticate(info)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Use Biometrics")
                        }
                        TextButton(
                            onClick = {
                                setResult(Activity.RESULT_CANCELED)
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }
}
