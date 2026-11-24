package cat.ruteta.auth.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import cat.ruteta.auth.R
import cat.ruteta.auth.ui.theme.LoginButtonLight
import cat.ruteta.auth.ui.theme.LoginButtonText
import cat.ruteta.auth.ui.theme.RutetaTheme

@Composable
fun WelcomeScreen(
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onLogin: () -> Unit = {},
    onRegister: () -> Unit = {},
) {
    // Qué botón se ha pulsado, para mostrar el indicador de carga solo en ese.
    var loginPressed by rememberSaveable { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
    ) {
        // Logo y Nombre de la App centrado
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ruteta_logo),
                contentDescription = "Logo Ruteta",
                modifier = Modifier.size(220.dp),
            )
        }

        // Botones inferiores
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(
                onClick = {
                    loginPressed = true
                    onLogin()
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoginButtonLight,
                    disabledContainerColor = LoginButtonLight.copy(alpha = 0.7f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (isLoading && loginPressed) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = LoginButtonText,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "LOG IN",
                        color = LoginButtonText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }

            Button(
                onClick = {
                    loginPressed = false
                    onRegister()
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (isLoading && !loginPressed) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "REGISTER",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
}

@Preview(name = "Welcome Screen Light Preview", showBackground = true)
@Composable
fun WelcomeScreenPreview() {
    RutetaTheme(darkTheme = false) {
        WelcomeScreen()
    }
}

@Preview(name = "Welcome Screen Dark Preview", showBackground = true)
@Composable
fun WelcomeScreenDarkPreview() {
    RutetaTheme(darkTheme = true) {
        WelcomeScreen()
    }
}
