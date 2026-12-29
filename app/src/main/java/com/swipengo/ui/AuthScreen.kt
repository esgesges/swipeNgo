package com.swipengo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.swipengo.BuildConfig
import com.swipengo.data.Failure
import com.swipengo.data.GoogleRequest
import com.swipengo.data.LoginRequest
import com.swipengo.data.Session
import com.swipengo.data.SignupRequest
import com.swipengo.data.apiCall

@Composable
fun AuthScreen(onSignedUp: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf("start") }
    BackHandler(mode != "start") { mode = "start" }
    when (mode) {
        "start" -> Start(onSignup = { mode = "signup" }, onLogin = { mode = "login" })
        "login" -> Login(onBack = { mode = "start" }, onSignup = { mode = "signup" }, onSignedUp)
        else -> Signup(onBack = { mode = "start" }, onSignedUp)
    }
}

@Composable
private fun Start(onSignup: () -> Unit, onLogin: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        // The product in one picture: a small deck of plans to swipe
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(210.dp, 280.dp).offset(x = 44.dp).rotate(12f).clip(RoundedCornerShape(32.dp)).background(gradient(2)))
            Box(Modifier.size(210.dp, 280.dp).offset(x = (-36).dp).rotate(-9f).clip(RoundedCornerShape(32.dp)).background(gradient(1)))
            Box(Modifier.size(220.dp, 290.dp).rotate(2f).clip(RoundedCornerShape(32.dp)).background(gradient(0)).padding(22.dp)) {
                Column(Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag("Stasera, 19:30", null, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
                    Text("Spritz\nin piazza?", style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
        Text("Chi c'è\nstasera?", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(10.dp))
        Text("Scopri chi esce vicino a te, unisciti o proponi tu qualcosa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        BigButton("Crea un account", onSignup)
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Ho già un account", onLogin)
    }
}

@Composable
fun FormColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, type: KeyboardType = KeyboardType.Text,
    max: Int = 100, lines: Int = 1, hint: String? = null, error: Boolean = false,
) {
    OutlinedTextField(
        value, { if (it.length <= max) onChange(it) }, modifier.fillMaxWidth(),
        label = { Text(label) }, supportingText = hint?.let { { Text(it) } }, isError = error,
        singleLine = lines == 1, minLines = lines, shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = type, imeAction = if (lines == 1) ImeAction.Next else ImeAction.Default,
            capitalization = if (type == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, hint: String?) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { if (it.length <= 200) onChange(it) }, Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true,
        supportingText = hint?.let { { Text(it) } }, shape = RoundedCornerShape(16.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (visible) "Nascondi password" else "Mostra password")
            }
        },
    )
}

@Composable
private fun Login(onBack: () -> Unit, onSignup: () -> Unit, onSignedUp: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val actions = rememberActions()
    Page("Bentornato", onBack) { modifier ->
        FormColumn(modifier) {
            Field(email, { email = it }, "Email", type = KeyboardType.Email)
            PasswordField(password, { password = it }, null)
            BigButton("Accedi", { actions.run { Session.open(apiCall { login(LoginRequest(email.trim(), password)) }) } },
                enabled = email.isNotBlank() && password.isNotEmpty(), busy = actions.busy)
            GoogleButton(actions, null, onSignedUp)
            TextButton(onSignup, Modifier.align(Alignment.CenterHorizontally)) { Text("Non hai un account? Creane uno") }
        }
    }
}

@Composable
private fun Signup(onBack: () -> Unit, onSignedUp: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var surname by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var invite by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val actions = rememberActions()
    Page("Crea il tuo account", onBack) { modifier ->
        FormColumn(modifier) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field(name, { name = it }, "Nome", Modifier.weight(1f), max = 40)
                Field(surname, { surname = it }, "Cognome", Modifier.weight(1f), max = 40)
            }
            Field(email, { email = it }, "Email", type = KeyboardType.Email)
            PasswordField(password, { password = it }, "Almeno 8 caratteri")
            Field(age, { v -> age = v.filter(Char::isDigit) }, "Età", type = KeyboardType.Number, max = 3, hint = "Serve per mostrarti gli eventi adatti. È visibile sul tuo profilo")
            Field(invite, { invite = it.uppercase() }, "Codice invito (facoltativo)", max = 8)
            BigButton("Iscriviti", {
                actions.run {
                    val auth = apiCall { signup(SignupRequest(name.trim(), surname.trim(), email.trim(), password, age.toInt(), invite.trim().ifEmpty { null })) }
                    onSignedUp()
                    Session.open(auth)
                }
            }, enabled = name.isNotBlank() && surname.isNotBlank() && email.isNotBlank() && password.length >= 8 && age.isNotEmpty(), busy = actions.busy)
            GoogleButton(actions, invite.trim().ifEmpty { null }, onSignedUp)
        }
    }
}

/** Hidden until GOOGLE_WEB_CLIENT_ID is configured. */
@Composable
private fun GoogleButton(actions: Actions, invite: String?, onSignedUp: () -> Unit) {
    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) return
    val context = LocalContext.current
    var needsAge by remember { mutableStateOf<String?>(null) }
    fun signIn(idToken: String, age: Int?) = actions.run(onError = { (it.code == "age_required").also { yes -> if (yes) needsAge = idToken } }) {
        val auth = apiCall { googleLogin(GoogleRequest(idToken, age, invite)) }
        if (age != null) onSignedUp()
        Session.open(auth)
    }
    var token by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(token) { token?.let { signIn(it, null) }; token = null }

    SecondaryButton("Continua con Google", {
        actions.run {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()).build()
            try {
                val credential = CredentialManager.create(context).getCredential(context, request).credential
                token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            } catch (_: GetCredentialCancellationException) {
            } catch (_: GetCredentialException) {
                throw Failure("google", "Accesso con Google non riuscito")
            }
        }
    }, enabled = !actions.busy)

    needsAge?.let { idToken ->
        var age by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { needsAge = null },
            title = { Text("Quanti anni hai?") },
            text = { Field(age, { v -> age = v.filter(Char::isDigit) }, "Età", type = KeyboardType.Number, max = 3) },
            confirmButton = { TextButton({ needsAge = null; signIn(idToken, age.toInt()) }, enabled = age.isNotEmpty()) { Text("Continua") } },
        )
    }
}
