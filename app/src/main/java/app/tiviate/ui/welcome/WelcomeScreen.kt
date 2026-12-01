package app.tiviate.ui.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import app.tiviate.R
import app.tiviate.SupabaseConfig
import app.tiviate.ui.LocalGraph
import app.tiviate.ui.LocalNavigator
import app.tiviate.ui.Screen
import app.tiviate.ui.t
import app.tiviate.ui.theme.Tokens

@Composable
fun WelcomeScreen() {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val graph = LocalGraph.current
    var statusText by remember { mutableStateOf("A preparar a sua lista e guia TV...") }

    LaunchedEffect(Unit) {
        val token = SupabaseConfig.getAccessToken(context)
        if (token.isNullOrBlank()) {
            statusText = "Sessão não encontrada. Reinicie a aplicação para iniciar sessão."
            return@LaunchedEffect
        }

        val m3uUrl = SupabaseConfig.m3uProxyUrl(token)
        val epgUrl = SupabaseConfig.epgProxyUrl(token)

        // TODO: ligar aqui o método de criação/atualização de playlist e EPG do `graph`
        // usando `m3uUrl` e `epgUrl` (sem guardar URLs reais nem mostrar ao utilizador).
        statusText = "A carregar canais e guia EPG..."
        runCatching { nav.push(Screen.Syncing) }
    }

    Column(
        Modifier.fillMaxSize().padding(Tokens.SafeMargin).testTag("welcome_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(112.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            t("NexaPlay"),
            style = TextStyle(color = Tokens.Text, fontSize = Tokens.TitleSize, fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(12.dp))
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(
            text = statusText,
            style = TextStyle(color = Tokens.TextSecondary, fontSize = Tokens.BodySize, textAlign = TextAlign.Center),
            modifier = Modifier.widthIn(max = 560.dp),
        )
    }
}
