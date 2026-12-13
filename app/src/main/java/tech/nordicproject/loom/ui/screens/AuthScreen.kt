package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.ui.components.DomedPrimarySurface
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@Composable
fun AuthScreen(
    loading: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onOAuth: (String) -> Unit,
) {
    var isRegister by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_loom_logo),
                contentDescription = "Loom",
                colorFilter = ColorFilter.tint(LoomColors.BrandPrimary),
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Loom",
                fontFamily = LoomDisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                color = LoomColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Your music studio, everywhere.",
            fontFamily = LoomUiFont,
            fontSize = 14.sp,
            color = LoomColors.TextSecondary,
        )

        Spacer(Modifier.height(28.dp))

        // Segmented Mode Switcher (Sign In / Create Account)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LoomColors.BgSubtle)
                .padding(4.dp),
        ) {
            listOf(false to "Sign In", true to "Create Account").forEach { (mode, label) ->
                val active = isRegister == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) LoomColors.BgWhite else Color.Transparent)
                        .clickable { isRegister = mode }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = LoomUiFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = if (active) LoomColors.TextPrimary else LoomColors.TextMuted,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // OAuth Buttons (Google & Discord)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(enabled = !loading) { onOAuth("google") },
                shape = RoundedCornerShape(14.dp),
                color = LoomColors.BgWhite,
                border = BorderStroke(1.dp, LoomColors.BorderDefault),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Google",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(enabled = !loading) { onOAuth("discord") },
                shape = RoundedCornerShape(14.dp),
                color = LoomColors.DiscordBg,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Discord",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = LoomColors.BorderSubtle)
            Text(
                text = "  or continue with email  ",
                fontFamily = LoomUiFont,
                fontSize = 12.sp,
                color = LoomColors.TextMuted,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = LoomColors.BorderSubtle)
        }
        Spacer(Modifier.height(18.dp))

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LoomColors.BrandPrimary,
            unfocusedBorderColor = LoomColors.BorderDefault,
            focusedContainerColor = LoomColors.BgAlabaster,
            unfocusedContainerColor = LoomColors.BgAlabaster,
            focusedTextColor = LoomColors.TextPrimary,
            unfocusedTextColor = LoomColors.TextPrimary,
            focusedLabelColor = LoomColors.BrandPrimary,
            unfocusedLabelColor = LoomColors.TextSecondary,
            cursorColor = LoomColors.BrandPrimary,
        )

        AnimatedContent(
            targetState = isRegister,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "auth-form",
        ) { registerMode ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (registerMode) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text("Email or username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password",
                                tint = LoomColors.TextMuted,
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoomColors.DangerBg)
                    .border(1.dp, LoomColors.Danger.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = error,
                    fontFamily = LoomUiFont,
                    fontSize = 13.sp,
                    color = LoomColors.Danger,
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        DomedPrimarySurface(
            radius = 15.dp,
            enabled = !loading,
            onClick = {
                if (isRegister) onRegister(email, username, password)
                else onLogin(identifier, password)
            },
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Text(
                    text = if (isRegister) "Create Account" else "Sign In",
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                )
            }
        }
    }
}
