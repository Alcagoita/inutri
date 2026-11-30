package com.inutri

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inutri.resources.Res
import com.inutri.resources.nunito_bold
import com.inutri.resources.nunito_extrabold
import com.inutri.resources.nunito_regular
import io.ktor.client.HttpClient
import org.jetbrains.compose.resources.Font

@Composable
private fun nunito() = FontFamily(
    Font(Res.font.nunito_regular, FontWeight.Normal),
    Font(Res.font.nunito_bold, FontWeight.Bold),
    Font(Res.font.nunito_extrabold, FontWeight.ExtraBold),
)

fun statusText(status: ServerStatus): String = when (status) {
    ServerStatus.NotConfigured -> "Servidor por configurar"
    ServerStatus.Checking -> "A verificar o servidor…"
    ServerStatus.Connected -> "Ligado ao servidor"
    ServerStatus.Unreachable -> "Sem ligação ao servidor"
}

/** The patient app. For now only the entry screen; login comes in INU-15. */
@Composable
fun App() {
    var status by remember { mutableStateOf(ServerStatus.Checking) }
    LaunchedEffect(Unit) {
        val http = HttpClient()
        try {
            status = checkServer(buildServerConfig, http)
        } finally {
            http.close()
        }
    }
    LoginScreen(status)
}

@Composable
fun LoginScreen(status: ServerStatus) {
    val family = nunito()
    val body = TextStyle(fontFamily = family, color = Brand.Seed, fontSize = 16.sp)
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize().background(Brand.Cream).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Logo()
                BasicText(AppConfig.APP_NAME, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 18.sp))
                BasicText(
                    "Olá! Que bom ver-te.",
                    modifier = Modifier.semantics { heading() },
                    style = body.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind, textAlign = TextAlign.Center),
                )
                BasicText(
                    "Entra para veres o teu plano e a tua evolução.",
                    style = body.copy(textAlign = TextAlign.Center),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Field("Email", email, { email = it }, family, KeyboardType.Email, secret = false)
                Field("Palavra-passe", password, { password = it }, family, KeyboardType.Password, secret = true)
                Box(
                    Modifier.fillMaxWidth().padding(top = 6.dp)
                        .background(Brand.Rind, RoundedCornerShape(99.dp))
                        .clickable(role = Role.Button) { notice = true }
                        .padding(15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("Entrar", style = body.copy(color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp))
                }
                if (notice) {
                    BasicText(
                        "O login ainda não está ativo nesta versão de teste.",
                        modifier = Modifier.fillMaxWidth().background(Brand.LightGreen, RoundedCornerShape(14.dp)).padding(12.dp),
                        style = body.copy(fontSize = 14.sp),
                    )
                }
                BasicText(
                    "Esqueci-me da palavra-passe",
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(10.dp),
                    style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                Modifier.fillMaxWidth().background(Brand.LightGreen, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BasicText("Ainda não tens conta?", style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 14.sp))
                BasicText(
                    "A tua conta é criada pela tua nutricionista. Recebes um convite por email e defines lá a tua palavra-passe. " +
                        "Depois de entrares, a app pede Face ID, impressão digital ou o código do telemóvel ao abrir.",
                    style = body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val dot = when (status) {
                    ServerStatus.Connected -> Brand.Lime
                    ServerStatus.Unreachable -> Brand.Salmon
                    else -> Brand.Honey
                }
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                BasicText(statusText(status), style = body.copy(fontSize = 13.sp))
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    family: FontFamily,
    keyboard: KeyboardType,
    secret: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(label, style = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Brand.Seed))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = family, fontSize = 16.sp, color = Brand.Seed),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
                .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(14.dp))
                .border(1.dp, Brand.Line, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

/** The watermelon slice from the mockup. */
@Composable
private fun Logo() {
    Canvas(Modifier.size(72.dp)) {
        val unit = size.width / 28f
        val arcSize = Size(22 * unit, 22 * unit)
        val topLeft = Offset(3 * unit, -1 * unit)
        drawArc(Brand.LightGreen, 0f, 180f, useCenter = false, topLeft = topLeft, size = arcSize)
        drawArc(Brand.Rind, 0f, 180f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(width = 2 * unit))
        listOf(10f to 14f, 14f to 17f, 18f to 14f).forEach { (x, y) ->
            drawCircle(Brand.Seed, radius = 1.3f * unit, center = Offset(x * unit, y * unit))
        }
    }
}
