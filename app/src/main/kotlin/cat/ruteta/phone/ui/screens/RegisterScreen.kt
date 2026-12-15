package cat.ruteta.phone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.auth.GoogleAccount
import cat.ruteta.phone.auth.UsernameRules

/**
 * Último paso del registro: elegir el nombre de usuario.
 * El nombre real viene de la cuenta de Google. Los errores se muestran en el aviso superior.
 */
@Composable
fun RegisterUsernameScreen(
    account: GoogleAccount,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onBack: () -> Unit = {},
    onSignUp: (username: String) -> Unit = {},
) {
    // Sugerencia inicial a partir del nombre de Google; el usuario puede cambiarla.
    var username by rememberSaveable(account.email) {
        mutableStateOf(UsernameRules.suggest(account.name, account.email))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .padding(24.dp),
    ) {
        IconButton(onClick = onBack, enabled = !isLoading, modifier = Modifier.padding(top = 16.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Nom d'usuari",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Hola, ${account.name}. Tria com vols que t'identifiquin a la comunitat de Ruteta.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        )

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = username,
            onValueChange = { username = UsernameRules.sanitize(it) },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            enabled = !isLoading,
            prefix = { Text("@") },
            placeholder = {
                Text("usuari", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
            },
            supportingText = { Text(text = UsernameRules.HINT) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onSignUp(username) }),
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onSignUp(username) },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            ),
            shape = MaterialTheme.shapes.medium,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(text = "Registrar-me", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Registrant-te, acceptas la política de privacitat i tractament de dades de Ruteta.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        )
    }
}

//ESTO ES UNA PREVIEW ENTIENDO?
@Preview(showBackground = true)
@Composable
fun RegisterUsernameScreenPreview() {
    RutetaTheme {
        RegisterUsernameScreen(account = GoogleAccount(email = "ruteter@gmail.com", name = "ruteter", idToken = ""))
    }
}
