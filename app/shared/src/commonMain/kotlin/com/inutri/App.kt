package com.inutri

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inutri.resources.Res
import com.inutri.resources.nunito_bold
import com.inutri.resources.nunito_extrabold
import com.inutri.resources.nunito_regular
import io.ktor.client.HttpClient
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import org.jetbrains.compose.resources.Font

@Composable
private fun nunito() = FontFamily(
    Font(Res.font.nunito_regular, FontWeight.Normal),
    Font(Res.font.nunito_bold, FontWeight.Bold),
    Font(Res.font.nunito_extrabold, FontWeight.ExtraBold),
)

internal val LocalBody = staticCompositionLocalOf { TextStyle(color = Brand.Seed, fontSize = 16.sp) }

fun statusText(status: ServerStatus): String = when (status) {
    ServerStatus.NotConfigured -> "Servidor por configurar"
    ServerStatus.Checking -> "A verificar o servidor…"
    ServerStatus.Connected -> "Ligado ao servidor"
    ServerStatus.Unreachable -> "Sem ligação ao servidor"
}

/** The patient app: sign-in (INU-15), consent on first access (INU-22), home, plan and documents (INU-16), and the weekly feedback (INU-17). */
@Composable
fun App(platform: PlatformServices) {
    val client = remember { buildServerConfig?.let { supabaseClient(it) } }
    val privacyRepository = remember { client?.let { SupabasePrivacy(it) } }
    val controller = remember { AuthController(client?.let { SupabasePatientAuth(it) }, platform.lock, platform.flags, privacyRepository) }
    val privacy = remember { PrivacyController(privacyRepository) }
    val today = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val feedback = remember { FeedbackController(client?.let { SupabaseFeedback(it) }, today) }
    val home = remember { HomeController(client?.let { SupabaseHome(it) }, platform.documents, platform.reminders, today) }
    val evolution = remember { EvolutionController(client?.let { SupabaseEvolution(it) }, today) }
    val booking = remember { BookingController(client?.let { SupabaseBooking(it) }) }
    val intake = remember { IntakeController(client?.let { SupabaseIntake(it) }, today) }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(ServerStatus.Checking) }

    LaunchedEffect(Unit) { controller.start() }
    // Signed in: load her home; any other screen: forget her data and wipe the documents opened on the phone.
    LaunchedEffect(state.screen == Screen.Home) {
        if (state.screen == Screen.Home) {
            home.load()
        } else {
            home.reset()
            evolution.reset()
            booking.reset()
            intake.reset()
            privacy.reset()
        }
    }
    LaunchedEffect(Unit) {
        val http = HttpClient()
        try {
            status = checkServer(buildServerConfig, http)
        } finally {
            http.close()
        }
    }

    fun act(action: suspend AuthController.() -> Unit) {
        if (!state.busy) scope.launch { controller.action() }
    }

    CompositionLocalProvider(LocalBody provides TextStyle(fontFamily = nunito(), color = Brand.Seed, fontSize = 16.sp)) {
        when (val screen = state.screen) {
            Screen.Starting -> Page { Spacer(Modifier.weight(1f)); Header(null, null); Spacer(Modifier.weight(1f)) }
            Screen.Login -> LoginScreen(state, status, act = ::act)
            Screen.InviteCode -> InviteCodeScreen(state, act = ::act)
            Screen.RecoveryEmail -> RecoveryEmailScreen(state, act = ::act)
            Screen.RecoveryCode -> RecoveryCodeScreen(state, act = ::act)
            is Screen.NewPassword -> NewPasswordScreen(state, screen.firstAccess, act = ::act)
            Screen.Locked -> LockedScreen(state, act = ::act)
            Screen.Consent -> ConsentScreen(state, onConsent = { agreed -> act { giveConsent(agreed) } }, onSignOut = { act { signOut() } })
            Screen.Home -> MainScreen(home, feedback, evolution, privacy, booking, intake, today()) { act { signOut() } }
        }
    }
}

private typealias Act = (suspend AuthController.() -> Unit) -> Unit

@Composable
private fun LoginScreen(state: AuthUiState, status: ServerStatus, act: Act) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by rememberSaveable { mutableStateOf("") }
    Page {
        Header("Olá! Que bom ver-te.", "Entra para veres o teu plano e o teu progresso.")
        Form {
            Field("Email", email, { email = it }, KeyboardType.Email)
            Field("Palavra-passe", password, { password = it }, KeyboardType.Password, secret = true)
            NoticeBox(state.notice)
            MainButton("Entrar", state.busy) { act { signIn(email, password) } }
            LinkButton("Esqueci-me da palavra-passe") { act { openRecovery(email) } }
        }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.fillMaxWidth().background(Brand.LightGreen, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText("Ainda não tens conta?", style = LocalBody.current.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 14.sp))
            BasicText(
                "A tua conta é criada pela tua nutricionista. Recebes um email com um código: escreve-o em \"Primeiro acesso\" " +
                    "e escolhe a tua palavra-passe. Depois, a app pede Face ID, impressão digital ou o código do telemóvel ao abrir.",
                style = LocalBody.current.copy(fontSize = 14.sp, lineHeight = 20.sp),
            )
            BasicText(
                "Primeiro acesso",
                modifier = Modifier.clickable(role = Role.Button) { act { openFirstAccess(email) } }.padding(vertical = 6.dp),
                style = LocalBody.current.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp),
            )
        }
        ServerStatusRow(status)
    }
}

@Composable
private fun InviteCodeScreen(state: AuthUiState, act: Act) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var code by rememberSaveable { mutableStateOf("") }
    Page {
        Header("Primeiro acesso", "Escreve o teu email e o código de $CODE_LENGTH algarismos que recebeste no email do convite.")
        Form {
            Field("Email", email, { email = it }, KeyboardType.Email)
            Field("Código", code, { code = it.take(CODE_LENGTH + 2) }, KeyboardType.NumberPassword)
            NoticeBox(state.notice)
            MainButton("Continuar", state.busy) { act { verifyInvite(email, code) } }
            LinkButton("Voltar") { act { backToLogin() } }
        }
    }
}

@Composable
private fun RecoveryEmailScreen(state: AuthUiState, act: Act) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    Page {
        Header("Recuperar a palavra-passe", "Escreve o teu email. Enviamos-te um código para escolheres uma palavra-passe nova.")
        Form {
            Field("Email", email, { email = it }, KeyboardType.Email)
            NoticeBox(state.notice)
            MainButton("Enviar código", state.busy) { act { sendRecoveryCode(email) } }
            LinkButton("Voltar") { act { backToLogin() } }
        }
    }
}

@Composable
private fun RecoveryCodeScreen(state: AuthUiState, act: Act) {
    var code by rememberSaveable { mutableStateOf("") }
    Page {
        Header("Escreve o código", "Enviámos um código de $CODE_LENGTH algarismos para ${state.email}.")
        Form {
            Field("Código", code, { code = it.take(CODE_LENGTH + 2) }, KeyboardType.NumberPassword)
            NoticeBox(state.notice)
            MainButton("Continuar", state.busy) { act { verifyRecovery(code) } }
            LinkButton("Enviar outro código") { act { sendRecoveryCode(state.email) } }
            LinkButton("Voltar") { act { backToLogin() } }
        }
    }
}

@Composable
private fun NewPasswordScreen(state: AuthUiState, firstAccess: Boolean, act: Act) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    Page {
        Header(
            if (firstAccess) "Escolhe a tua palavra-passe" else "Escolhe uma palavra-passe nova",
            "Com pelo menos $MIN_PASSWORD_LENGTH caracteres. É com ela e com o teu email que entras na app.",
        )
        Form {
            Field("Palavra-passe", password, { password = it }, KeyboardType.Password, secret = true)
            Field("Repete a palavra-passe", confirmation, { confirmation = it }, KeyboardType.Password, secret = true)
            NoticeBox(state.notice)
            MainButton("Guardar e entrar", state.busy) { act { setPassword(password, confirmation) } }
            LinkButton("Cancelar") { act { cancelNewPassword() } }
        }
    }
}

@Composable
private fun LockedScreen(state: AuthUiState, act: Act) {
    Page {
        Spacer(Modifier.weight(1f))
        Header("Olá de novo!", Texts.UNLOCK_REASON)
        Form {
            NoticeBox(state.notice)
            MainButton("Desbloquear", state.busy) { act { unlock() } }
            LinkButton("Sair") { act { signOut() } }
        }
        Spacer(Modifier.weight(1f))
    }
}

/** Signed in. The real home screen comes in INU-16; for now it opens the weekly feedback (INU-17). */
// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

@Composable
internal fun Page(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brand.Cream).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
            content = content,
        )
    }
}

@Composable
internal fun Header(title: String?, subtitle: String?) {
    val body = LocalBody.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Logo()
        BasicText(AppConfig.APP_NAME, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 18.sp))
        if (title != null) {
            BasicText(
                title,
                modifier = Modifier.semantics { heading() },
                style = body.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind, textAlign = TextAlign.Center),
            )
        }
        if (subtitle != null) BasicText(subtitle, style = body.copy(textAlign = TextAlign.Center))
    }
}

@Composable
internal fun Form(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
internal fun Field(label: String?, value: String, onChange: (String) -> Unit, keyboard: KeyboardType, secret: Boolean = false) {
    val body = LocalBody.current
    // Not saveable on purpose: the password is hidden again whenever the screen changes (INU-60).
    var shown by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) BasicText(label, style = body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = body,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
                .background(Color.White, RoundedCornerShape(14.dp))
                .border(1.dp, Brand.Border, RoundedCornerShape(14.dp)),
            decorationBox = { inner ->
                Row(
                    Modifier.padding(start = 16.dp, end = if (secret) 4.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(vertical = 14.dp)) { inner() }
                    if (secret) EyeToggle(shown) { shown = !shown }
                }
            },
        )
    }
}

@Composable
internal fun MainButton(text: String, busy: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(top = 6.dp)
            .background(if (busy) Brand.Rind.copy(alpha = 0.6f) else Brand.Rind, RoundedCornerShape(99.dp))
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick)
            .padding(15.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            if (busy) "Um momento…" else text,
            style = LocalBody.current.copy(color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp),
        )
    }
}

@Composable
internal fun ColumnScope.LinkButton(text: String, onClick: () -> Unit) {
    BasicText(
        text,
        modifier = Modifier.align(Alignment.CenterHorizontally).clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        style = LocalBody.current.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
    )
}

/** Information on light green; a problem on light salmon. Never red (brand tone). */
@Composable
internal fun NoticeBox(notice: Notice?) {
    if (notice == null) return
    BasicText(
        notice.text,
        modifier = Modifier.fillMaxWidth()
            .background(if (notice.problem) Brand.LightSalmon else Brand.LightGreen, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = LocalBody.current.copy(fontSize = 14.sp, lineHeight = 20.sp),
    )
}

@Composable
private fun ServerStatusRow(status: ServerStatus) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val dot = when (status) {
            ServerStatus.Connected -> Brand.Lime
            ServerStatus.Unreachable -> Brand.Salmon
            else -> Brand.Honey
        }
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        BasicText(statusText(status), style = LocalBody.current.copy(fontSize = 13.sp))
    }
}

/** The watermelon slice from the mockup. */
/** Eye inside a password field: open while the password is shown, crossed out while it is hidden. */
@Composable
private fun EyeToggle(shown: Boolean, onToggle: () -> Unit) {
    val description = if (shown) Texts.HIDE_PASSWORD else Texts.SHOW_PASSWORD
    Canvas(
        Modifier.size(44.dp)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onToggle)
            .semantics { contentDescription = description }
            .padding(11.dp),
    ) {
        val unit = size.width / 22f
        val stroke = Stroke(width = 1.8f * unit, cap = StrokeCap.Round)
        drawOval(Brand.Rind, topLeft = Offset(1 * unit, 5 * unit), size = Size(20 * unit, 12 * unit), style = stroke)
        drawCircle(Brand.Rind, radius = 3 * unit, center = Offset(11 * unit, 11 * unit))
        if (!shown) {
            drawLine(Brand.Rind, Offset(3 * unit, 20 * unit), Offset(19 * unit, 2 * unit), strokeWidth = 1.8f * unit, cap = StrokeCap.Round)
        }
    }
}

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
