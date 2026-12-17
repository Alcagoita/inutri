package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Consent and privacy in the app (INU-22). The patient gives consent on first access (`method = app`) and can't go on
 * without it; she reads the privacy policy and asks for a copy of her data or for her account to be deleted.
 * docs/modelo-de-dados.md: `consents`, `data_requests`. Decided in INU-56: consent in the app or by email.
 */

/**
 * The version of the consent text and the privacy policy. The same text version as the website's CONSENT_TEXT
 * (inutri-web, supabase/functions/_shared/consent.ts): change both together when the lawyer's text arrives.
 */
const val CONSENT_VERSION = "provisorio-2026-12b"

class PrivacyException(cause: Throwable? = null) : Exception("Network", cause)

enum class DataRequestKind(val db: String) {
    Export("export"), Delete("delete");

    companion object {
        fun of(db: String?): DataRequestKind? = entries.firstOrNull { it.db == db }
    }
}

data class DataRequest(val kind: DataRequestKind, val createdAt: Instant, val handledAt: Instant?)

/** The server side of consent and data requests, on her own rows only. Throws [PrivacyException]. */
interface PrivacyRepository {
    /** True when she already gave consent in the app to [version]. Consents by email or manual don't count here. */
    suspend fun hasAppConsent(version: String): Boolean

    /** Records her consent: `method = app`, `recorded_by = patient`; the server sets the date. */
    suspend fun giveAppConsent(version: String)

    suspend fun dataRequests(): List<DataRequest>

    suspend fun requestData(kind: DataRequestKind)
}

/** The request of [kind] still waiting for the professional, if any: a second one is never sent. */
fun openRequest(requests: List<DataRequest>, kind: DataRequestKind): DataRequest? =
    requests.filter { it.kind == kind && it.handledAt == null }.maxByOrNull { it.createdAt }

/** "Pedido enviado a 5 dez. …" or, once handled, "Tratado a 6 dez." for the latest request of [kind]. */
fun requestStatus(requests: List<DataRequest>, kind: DataRequestKind, zone: TimeZone): String? {
    val day = { at: Instant -> dayLabel(at.toLocalDateTime(zone).date) }
    openRequest(requests, kind)?.let { return PrivacyTexts.sentOn(day(it.createdAt)) }
    val latest = requests.filter { it.kind == kind }.maxByOrNull { it.createdAt } ?: return null
    return latest.handledAt?.let { PrivacyTexts.handledOn(day(it)) }
}

data class PrivacyUiState(
    val loading: Boolean = false,
    val requests: List<DataRequest> = emptyList(),
    /** The request waiting for "Sim, pedir" (deleting the account asks first). */
    val confirming: DataRequestKind? = null,
    val busy: Boolean = false,
    val notice: Notice? = null,
)

/** "Privacidade e os teus dados", from Início. [repository] is null when this build has no server. */
class PrivacyController(private val repository: PrivacyRepository?) {
    private val _state = MutableStateFlow(PrivacyUiState())
    val state: StateFlow<PrivacyUiState> = _state.asStateFlow()

    suspend fun load() {
        val repository = repository ?: return _state.update { it.copy(notice = Notice(Texts.NOT_CONFIGURED, true)) }
        _state.update { it.copy(loading = true, notice = null, confirming = null) }
        try {
            val requests = repository.dataRequests()
            _state.update { it.copy(loading = false, requests = requests) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, notice = Notice(PrivacyTexts.LOAD_FAILED, true)) }
        }
    }

    /** A copy of her data is asked at once; deleting the account asks "Tens a certeza?" first. */
    suspend fun ask(kind: DataRequestKind) {
        if (kind == DataRequestKind.Delete) return _state.update { it.copy(confirming = kind, notice = null) }
        send(kind)
    }

    fun cancel() = _state.update { it.copy(confirming = null) }

    suspend fun confirm() {
        val kind = _state.value.confirming ?: return
        send(kind)
    }

    private suspend fun send(kind: DataRequestKind) {
        val repository = repository ?: return
        if (_state.value.busy) return
        if (openRequest(_state.value.requests, kind) != null) {
            return _state.update { it.copy(confirming = null, notice = Notice(PrivacyTexts.ALREADY_ASKED, false)) }
        }
        _state.update { it.copy(busy = true, notice = null) }
        try {
            repository.requestData(kind)
            val requests = repository.dataRequests()
            _state.update { it.copy(busy = false, confirming = null, requests = requests, notice = Notice(PrivacyTexts.sent(kind), false)) }
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(PrivacyTexts.SEND_FAILED, true)) }
        }
    }

    fun reset() {
        _state.value = PrivacyUiState()
    }
}

/** Patient app voice: warm and clear. No promises of results and no medical advice. */
object PrivacyTexts {
    const val PROVISIONAL = "Texto provisório: os textos finais vêm de um jurista."

    // Consent on first access (mockup "App · Consentimento").
    const val CONSENT_EYEBROW = "Primeiro acesso"
    const val CONSENT_TITLE = "Os teus dados, explicados"
    const val CONSENT_INTRO =
        "Antes de começar, lê como cuidamos dos teus dados. O peso, as medidas e a medicação são dados de saúde, " +
            "por isso precisamos da tua autorização."
    val CONSENT_POINTS = listOf(
        "Quem vê" to "Só a tua nutricionista. Nunca comparamos os teus dados com os de outras pessoas.",
        "Onde ficam" to "Em servidores na Europa, protegidos.",
        "Para que servem" to "Para a tua nutricionista acompanhar o teu plano. A app não dá conselhos médicos.",
        "Os teus direitos" to "Podes pedir uma cópia dos teus dados ou pedir para apagar a conta em «Privacidade e os teus dados», quando quiseres.",
    )
    const val READ_POLICY = "Ler a política de privacidade completa"
    const val CONSENT_CHECK = "Autorizo o tratamento dos meus dados de saúde para o acompanhamento com a minha nutricionista."
    const val CONSENT_CONTINUE = "Continuar"
    const val MUST_AGREE = "Para continuar, marca a autorização acima."
    const val CONSENT_FAILED = "Não conseguimos guardar a tua autorização. Verifica a internet e tenta outra vez."

    // Privacy policy (provisional, same sections as the website's page).
    const val POLICY_TITLE = "Política de privacidade"
    val POLICY_SECTIONS = listOf(
        "Quem trata os teus dados" to
            "A tua nutricionista é responsável pelos dados do teu acompanhamento. A app e o website servem só para esse acompanhamento.",
        "Que dados guardamos" to
            "O teu nome e email, o teu plano alimentar, o feedback semanal, as medições (peso, perímetros, massa gorda e muscular) " +
            "e, se for o caso, as doses de medicação que a tua nutricionista regista. O peso, as medidas e a medicação são dados de saúde.",
        "Para que servem" to
            "Para a tua nutricionista preparar o teu plano e acompanhar a tua evolução. Não são usados para publicidade, " +
            "não são vendidos e a app não dá conselhos médicos.",
        "Onde ficam" to
            "Em servidores na União Europeia (Irlanda), protegidos. No telemóvel, o que a app guarda para ler sem internet fica " +
            "cifrado e é apagado quando sais.",
        "Quem vê" to "Só a tua nutricionista. Os emails e as notificações nunca levam dados de saúde.",
        "Quanto tempo ficam" to "O prazo de conservação vai ser definido com o jurista antes de a app ser usada com pacientes.",
        "Os teus direitos" to
            "Podes ver os teus dados na app, pedir uma cópia, pedir que sejam corrigidos ou apagados, e retirar o consentimento. " +
            "Os pedidos de cópia e de eliminação fazem-se em \"Privacidade e os teus dados\"; os outros, com a tua nutricionista. " +
            "Podes também apresentar queixa à Comissão Nacional de Proteção de Dados (CNPD).",
    )

    // "Privacidade e os teus dados", from Início.
    const val PRIVACY_LINK = "Privacidade e os teus dados"
    const val PRIVACY_LINK_SUBTITLE = "A política de privacidade e os pedidos sobre os teus dados"
    const val SETTINGS_TITLE = "Definições"
    const val PRIVACY_TITLE = "Privacidade e os teus dados"
    const val YOUR_DATA = "Os teus dados"
    const val YOUR_DATA_TEXT = "Os pedidos chegam à tua nutricionista, que trata deles e te responde."
    const val ASK_EXPORT = "Pedir uma cópia dos meus dados"
    const val ASK_DELETE = "Pedir para apagar a minha conta"
    const val CONFIRM_DELETE_TITLE = "Pedir para apagar a tua conta?"
    const val CONFIRM_DELETE_TEXT =
        "A tua nutricionista recebe o pedido e fala contigo antes de apagar a conta e os teus dados. Até lá, continuas a usar a app."
    const val CONFIRM_YES = "Sim, pedir"
    const val CONFIRM_NO = "Cancelar"
    const val ALREADY_ASKED = "Já fizeste este pedido. A tua nutricionista vai tratar dele."
    const val LOAD_FAILED = "Não conseguimos carregar os teus pedidos. Verifica a internet e tenta outra vez."
    const val SEND_FAILED = "Não conseguimos enviar o pedido. Verifica a internet e tenta outra vez."
    const val BACK = "Voltar"

    fun sent(kind: DataRequestKind) = when (kind) {
        DataRequestKind.Export -> "Pedido enviado. A tua nutricionista vai enviar-te uma cópia dos teus dados."
        DataRequestKind.Delete -> "Pedido enviado. A tua nutricionista vai falar contigo sobre apagar a conta."
    }

    fun sentOn(day: String) = "Pedido enviado a $day. A tua nutricionista vai tratar dele."

    fun handledOn(day: String) = "Tratado a $day."
}
