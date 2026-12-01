package app.tiviate

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object SupabaseConfig {
    // Substitui pelo URL do teu projeto Supabase (ex: https://abcd1234.supabase.co)
    const val PROJECT_URL = "https://SEU_PROJETO.supabase.co"

    // Substitui pela tua Publishable key (sb_publishable_...)
    const val PUBLISHABLE_KEY = "sb_publishable_AQUI"

    private const val PREFS_NAME = "nexaplay_auth_prefs"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_USER_EMAIL = "user_email"

    fun saveSession(context: Context, accessToken: String, email: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_USER_EMAIL, email)
            .apply()
    }

    fun getAccessToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACCESS_TOKEN, null)
    }

    fun getSavedEmail(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_EMAIL, "") ?: ""
    }

    fun clearSession(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACCESS_TOKEN)
            .apply()
    }

    fun m3uProxyUrl(accessToken: String): String {
        val base = PROJECT_URL.trimEnd('/')
        return "$base/functions/v1/iptv-proxy?tipo=m3u&token=$accessToken"
    }

    fun epgProxyUrl(accessToken: String): String {
        val base = PROJECT_URL.trimEnd('/')
        return "$base/functions/v1/iptv-proxy?tipo=epg&token=$accessToken"
    }
}

sealed class AuthResult {
    data class Approved(val accessToken: String) : AuthResult()
    data class PendingApproval(val message: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

object SupabaseAuthClient {

    suspend fun checkApproved(accessToken: String): AuthResult = withContext(Dispatchers.IO) {
        val base = SupabaseConfig.PROJECT_URL.trimEnd('/')
        val endpoint = "$base/rest/v1/perfis?select=aprovado&limit=1"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
            connectTimeout = 10000
            readTimeout = 10000
        }
        try {
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            if (code !in 200..299) {
                return@withContext AuthResult.Error("Sessão expirada ou inválida. Faça login novamente.")
            }
            val arr = JSONArray(body)
            if (arr.length() == 0) {
                return@withContext AuthResult.PendingApproval("Perfil ainda não encontrado. Aguarde aprovação.")
            }
            val aprovado = arr.getJSONObject(0).optBoolean("aprovado", false)
            if (aprovado) {
                AuthResult.Approved(accessToken)
            } else {
                AuthResult.PendingApproval("A sua conta ainda aguarda aprovação do administrador.")
            }
        } catch (e: Exception) {
            AuthResult.Error("Erro ao verificar aprovação: ${e.message ?: "falha de rede"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val base = SupabaseConfig.PROJECT_URL.trimEnd('/')
        val endpoint = "$base/auth/v1/token?grant_type=password"
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }.toString()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 10000
            readTimeout = 10000
        }
        try {
            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(payload); it.flush() }
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            if (code !in 200..299) {
                val errMsg = JSONObject(body).optString("msg", "Email ou palavra-passe incorretos.")
                return@withContext AuthResult.Error(errMsg)
            }
            val token = JSONObject(body).optString("access_token", "")
            if (token.isBlank()) {
                return@withContext AuthResult.Error("Não foi possível obter o token de sessão.")
            }
            checkApproved(token)
        } catch (e: Exception) {
            AuthResult.Error("Erro no login: ${e.message ?: "falha de rede"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun signUp(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val base = SupabaseConfig.PROJECT_URL.trimEnd('/')
        val endpoint = "$base/auth/v1/signup"
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }.toString()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 10000
            readTimeout = 10000
        }
        try {
            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(payload); it.flush() }
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            if (code !in 200..299) {
                val errMsg = JSONObject(body).optString("msg", "Não foi possível criar a conta.")
                return@withContext AuthResult.Error(errMsg)
            }
            AuthResult.PendingApproval("Registo efetuado. Aguarde aprovação do administrador.")
        } catch (e: Exception) {
            AuthResult.Error("Erro no registo: ${e.message ?: "falha de rede"}")
        } finally {
            conn.disconnect()
        }
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
    }
}

@Composable
fun SupabaseGate(
    context: Context,
    onAuthenticated: (accessToken: String) -> Unit,
    content: @Composable (accessToken: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var checkingInitial by remember { mutableStateOf(true) }
    var approvedToken by remember { mutableStateOf<String?>(null) }

    var email by remember { mutableStateOf(SupabaseConfig.getSavedEmail(context)) }
    var password by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val savedToken = SupabaseConfig.getAccessToken(context)
        if (!savedToken.isNullOrBlank()) {
            when (val res = SupabaseAuthClient.checkApproved(savedToken)) {
                is AuthResult.Approved -> {
                    approvedToken = res.accessToken
                    onAuthenticated(res.accessToken)
                }
                is AuthResult.PendingApproval -> {
                    statusMessage = res.message
                }
                is AuthResult.Error -> {
                    SupabaseConfig.clearSession(context)
                    statusMessage = res.message
                }
            }
        }
        checkingInitial = false
    }

    val token = approvedToken
    if (token != null) {
        content(token)
        return
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Acesso NexaPlay", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Entre com a sua conta ou registe-se para aguardar aprovação.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(20.dp))

            if (checkingInitial || loading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "A verificar acesso...", style = MaterialTheme.typography.bodySmall)
                return@Column
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Palavra-passe") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        loading = true
                        statusMessage = null
                        scope.launch {
                            val res = SupabaseAuthClient.signIn(email, password)
                            loading = false
                            when (res) {
                                is AuthResult.Approved -> {
                                    SupabaseConfig.saveSession(context, res.accessToken, email)
                                    approvedToken = res.accessToken
                                    onAuthenticated(res.accessToken)
                                }
                                is AuthResult.PendingApproval -> {
                                    statusMessage = res.message
                                }
                                is AuthResult.Error -> {
                                    statusMessage = res.message
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Entrar")
                }

                OutlinedButton(
                    onClick = {
                        loading = true
                        statusMessage = null
                        scope.launch {
                            val res = SupabaseAuthClient.signUp(email, password)
                            loading = false
                            when (res) {
                                is AuthResult.PendingApproval -> statusMessage = res.message
                                is AuthResult.Error -> statusMessage = res.message
                                is AuthResult.Approved -> {
                                    SupabaseConfig.saveSession(context, res.accessToken, email)
                                    approvedToken = res.accessToken
                                    onAuthenticated(res.accessToken)
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Registar")
                }
            }

            statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
