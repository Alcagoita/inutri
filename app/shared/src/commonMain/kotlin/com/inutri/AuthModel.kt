package com.inutri

/** Where the patient is in the sign-in flow (INU-15). */
sealed interface Screen {
    /** Checking whether a session is kept on the phone. */
    data object Starting : Screen
    data object Login : Screen
    /** First access: email and the code from the invite email. */
    data object InviteCode : Screen
    /** "Esqueci-me da palavra-passe": asks for the email. */
    data object RecoveryEmail : Screen
    /** The code from the recovery email. */
    data object RecoveryCode : Screen
    /** Choosing the password, after a valid invite or recovery code. */
    data class NewPassword(val firstAccess: Boolean) : Screen
    /** A session is kept: Face ID, fingerprint or the phone code before anything else. */
    data object Locked : Screen
    /** Signed in, but no consent in the app to the current text yet: nothing else opens until she gives it (INU-22). */
    data object Consent : Screen
    /** Signed in. The real home screen comes in INU-16. */
    data object Home : Screen
}

data class Notice(val text: String, val problem: Boolean)

data class AuthUiState(
    val screen: Screen = Screen.Starting,
    val email: String = "",
    val notice: Notice? = null,
    val busy: Boolean = false,
)

/** What start_patient_session() says about the signed-in account (docs/modelo-de-dados.md, INU-46). */
enum class AccountState { Active, Deactivated, None }

enum class AuthFailure {
    /** Wrong email or password, or a code that is wrong or expired. Never says whether the account exists. */
    Rejected,
    WeakPassword,
    SamePassword,
    TooManyRequests,
    Network,
}

class AuthException(val failure: AuthFailure, cause: Throwable? = null) : Exception(failure.name, cause)

/** The server side of the sign-in. Throws [AuthException]. */
interface PatientAuth {
    /** Waits for the kept session to load; true when one exists (even if it could not be refreshed offline). */
    suspend fun hasSession(): Boolean
    suspend fun signIn(email: String, password: String)
    suspend fun sendRecoveryCode(email: String)
    suspend fun verifyCode(email: String, code: String, firstAccess: Boolean)
    suspend fun setPassword(password: String)
    suspend fun startSession(): AccountState
    /** Ends the session on the phone, even without internet. */
    suspend fun signOut()
}

enum class UnlockResult { Unlocked, Failed, NotAvailable }

/** Face ID, fingerprint or the phone code. */
interface DeviceLock {
    suspend fun unlock(reason: String): UnlockResult
}

/** Small flags kept on the phone. */
interface FlagStore {
    /** True between a valid code and the chosen password: an abandoned flow must not stay signed in. */
    var passwordPending: Boolean
    /** The consent text version she accepted in the app, so an offline open doesn't stop her (INU-22). Wiped on sign out. */
    var consentedVersion: String?
}

class PlatformServices(val lock: DeviceLock, val flags: FlagStore, val documents: DocumentViewer, val reminders: Reminders)

const val CODE_LENGTH = 6
const val MIN_PASSWORD_LENGTH = 10 // Same as Supabase Auth (minimum_password_length).

private val emailShape = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

fun cleanEmail(email: String): String = email.trim()

fun cleanCode(code: String): String = code.filter { !it.isWhitespace() }

/** Null when the email looks complete, otherwise what to tell the patient. */
fun emailProblem(email: String): String? = when {
    cleanEmail(email).isEmpty() -> Texts.EMAIL_EMPTY
    !emailShape.matches(cleanEmail(email)) -> Texts.EMAIL_SHAPE
    else -> null
}

fun codeProblem(code: String): String? {
    val clean = cleanCode(code)
    return if (clean.length == CODE_LENGTH && clean.all { it in '0'..'9' }) null else Texts.CODE_SHAPE
}

fun passwordProblem(password: String, confirmation: String): String? = when {
    password.length < MIN_PASSWORD_LENGTH -> Texts.PASSWORD_SHORT
    password != confirmation -> Texts.PASSWORD_MISMATCH
    else -> null
}

/** Patient app voice: warm and clear. No health data and no advice. */
object Texts {
    const val EMAIL_EMPTY = "Escreve o teu email."
    const val EMAIL_SHAPE = "Este email não parece completo. Confirma-o, por favor."
    const val PASSWORD_EMPTY = "Escreve a tua palavra-passe."
    const val CODE_SHAPE = "O código tem $CODE_LENGTH algarismos. Copia-o do email."
    const val PASSWORD_SHORT = "A palavra-passe precisa de pelo menos $MIN_PASSWORD_LENGTH caracteres."
    const val PASSWORD_MISMATCH = "As duas palavras-passe não são iguais."
    const val WRONG_LOGIN = "O email ou a palavra-passe não estão certos. Tenta outra vez."
    const val INVITE_CODE_REJECTED = "Este código não é válido ou já expirou. Pede um novo convite à tua nutricionista."
    const val RECOVERY_CODE_REJECTED = "Este código não é válido ou já expirou. Pede um novo código."
    const val RECOVERY_SENT = "Se houver uma conta com este email, enviámos-te um código. Se não o vires, espreita o spam."
    const val WEAK_PASSWORD = "Escolhe uma palavra-passe mais difícil de adivinhar."
    const val SAME_PASSWORD = "Escolhe uma palavra-passe diferente da anterior."
    const val TOO_MANY = "Fizeste muitos pedidos seguidos. Espera uns minutos e tenta outra vez."
    const val NETWORK = "Sem ligação ao servidor. Verifica a internet e tenta outra vez."
    const val DEACTIVATED = "A tua conta não está ativa. Fala com a tua nutricionista."
    const val NOT_A_PATIENT = "Este email não tem conta na app. A conta é criada pela tua nutricionista, que te envia um convite por email."
    const val NOT_CONFIGURED = "A app ainda não está ligada ao servidor."
    const val UNLOCK_REASON = "Confirma que és tu para abrires a app."
    const val UNLOCK_FAILED = "Não foi possível confirmar que és tu. Tenta outra vez."
    const val SIGNED_OUT = "Saíste da app."
    const val SHOW_PASSWORD = "Mostrar palavra-passe"
    const val HIDE_PASSWORD = "Esconder palavra-passe"
}
