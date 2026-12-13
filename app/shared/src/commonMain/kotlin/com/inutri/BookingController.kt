package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The time she asked for was taken in the meantime (the database refuses overlapping requests). */
class SlotTakenException(cause: Throwable? = null) : Exception("Slot taken", cause)

/** The server side of "Marcar consulta". Throws [HomeException], or [SlotTakenException] on a time no longer free. */
interface BookingRepository {
    /** Her own patient id, or null when she has no patients row she can read. */
    suspend fun patientId(): String?

    /** The active consult types of her professional. */
    suspend fun consultTypes(): List<ConsultType>

    /** Free times from free_slots, for her professional and [typeId], between [from] and [to]. */
    suspend fun freeSlots(typeId: String, from: Instant, to: Instant): List<FreeSlot>

    /** Her own appointments, with the type name and the location. */
    suspend fun appointments(): List<Appointment>

    /** Creates her request (requested, from the app) for [slot]. */
    suspend fun request(patientId: String, typeId: String, slot: FreeSlot)

    /** Cancels her own request. */
    suspend fun cancel(appointmentId: String)

    /** Sets patient_seen_at on her own rows, so the notices stop showing. */
    suspend fun markSeen(appointmentIds: List<String>, at: Instant)

    /** Her own waiting-list rows, with the type name (INU-97). */
    suspend fun waitlist(): List<WaitlistEntry>

    /** Puts her on the waiting list of [typeId]. Being there already is no problem. */
    suspend fun joinWaitlist(patientId: String, typeId: String, until: LocalDate)

    /** Takes her off the list. */
    suspend fun leaveWaitlist(entryId: String)
}

data class BookingUiState(
    val loading: Boolean = true,
    val appointments: List<Appointment> = emptyList(),
    val types: List<ConsultType> = emptyList(),
    val type: ConsultType? = null,
    val slots: List<FreeSlot> = emptyList(),
    val loadingSlots: Boolean = false,
    /** The time she tapped, waiting for "Pedir esta hora". */
    val chosen: FreeSlot? = null,
    /** The request she tapped "Cancelar pedido" on, waiting for "Sim, cancelar". */
    val cancelling: String? = null,
    /** Her waiting-list rows (INU-97). */
    val waitlist: List<WaitlistEntry> = emptyList(),
    /** The offered time of each row in [waitlist], at each place where it is still free. No key: not known. */
    val offers: Map<String, List<FreeSlot>> = emptyMap(),
    /** The row she tapped "Sair da lista de espera" on, waiting for "Sim, sair". */
    val leaving: String? = null,
    val busy: Boolean = false,
    val notice: Notice? = null,
)

/** "Marcar consulta" and the notices of decided requests (INU-96). [repository] is null when this build has no server. */
class BookingController(
    private val repository: BookingRepository?,
    private val now: () -> Instant = { Clock.System.now() },
) {
    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()
    private var patientId: String? = null

    /** Her appointments: for the notices and the next consult on Início. */
    suspend fun loadAppointments() {
        val repository = repository ?: return _state.update { it.copy(loading = false) }
        try {
            val appointments = repository.appointments()
            val waitlist = repository.waitlist()
            _state.update { it.copy(loading = false, appointments = appointments, waitlist = waitlist) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Início still works without them; the booking screen says what went wrong.
            _state.update { it.copy(loading = false) }
        }
    }

    /** Opens "Marcar consulta": her appointments, the types and, with one type only, its free times. */
    suspend fun open() {
        val repository = repository ?: return _state.update { it.copy(loading = false, notice = Notice(Texts.NOT_CONFIGURED, true)) }
        _state.update { it.copy(loading = true, notice = null, chosen = null, cancelling = null, leaving = null, type = null, slots = emptyList()) }
        try {
            patientId = patientId ?: repository.patientId()
            val appointments = repository.appointments()
            val types = repository.consultTypes().sortedBy { it.name }
            val waitlist = repository.waitlist()
            val offers = offeredSlots(repository, waitlist, appointments)
            _state.update { it.copy(loading = false, appointments = appointments, types = types, waitlist = waitlist, offers = offers) }
            types.singleOrNull()?.let { chooseType(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, notice = Notice(BookingTexts.LOAD_FAILED, true)) }
        }
    }

    /** Shows the free times of [type] for the next weeks. */
    suspend fun chooseType(type: ConsultType) {
        val repository = repository ?: return
        _state.update { it.copy(type = type, slots = emptyList(), chosen = null, loadingSlots = true, notice = null) }
        try {
            val from = now()
            val slots = repository.freeSlots(type.id, from, from + SLOTS_AHEAD)
            _state.update { if (it.type == type) it.copy(slots = slots, loadingSlots = false) else it }
        } catch (e: CancellationException) {
            _state.update { it.copy(loadingSlots = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loadingSlots = false, notice = Notice(BookingTexts.LOAD_FAILED, true)) }
        }
    }

    fun choose(slot: FreeSlot?) = _state.update { it.copy(chosen = slot, cancelling = null, leaving = null, notice = null) }

    /** Sends her request for the chosen time; the professional approves or declines it on the website. */
    suspend fun request() {
        val repository = repository ?: return
        val state = _state.value
        val type = state.type ?: return
        val slot = state.chosen ?: return
        val patient = patientId ?: return
        if (state.busy) return
        _state.update { it.copy(busy = true, notice = null) }
        try {
            repository.request(patient, type.id, slot)
            val appointments = repository.appointments()
            _state.update { it.copy(busy = false, chosen = null, appointments = appointments) }
            // Her request takes that time, and any other time that overlaps it.
            chooseType(type)
            _state.update { it.copy(notice = Notice(BookingTexts.REQUESTED, false)) }
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: SlotTakenException) {
            _state.update { it.copy(busy = false, chosen = null) }
            chooseType(type)
            _state.update { it.copy(notice = Notice(BookingTexts.SLOT_TAKEN, true)) }
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(BookingTexts.SEND_FAILED, true)) }
        }
    }

    /** First tap on "Cancelar pedido": asks to confirm. */
    fun askCancel(appointmentId: String?) = _state.update { it.copy(cancelling = appointmentId, leaving = null, chosen = null, notice = null) }

    /** Cancels the request she confirmed; its time becomes free again. */
    suspend fun cancel() {
        val repository = repository ?: return
        val state = _state.value
        val id = state.cancelling ?: return
        val appointment = state.appointments.firstOrNull { it.id == id } ?: return
        if (state.busy || !canCancel(appointment, now())) return
        _state.update { it.copy(busy = true, notice = null) }
        try {
            repository.cancel(id)
            _state.update { current ->
                current.copy(
                    busy = false, cancelling = null, notice = Notice(BookingTexts.CANCELLED, false),
                    appointments = current.appointments.map { if (it.id == id) it.copy(status = AppointmentStatus.Cancelled) else it },
                )
            }
            // A time offered to her is open again once she cancels her request for it.
            refreshOffers(repository)
            state.type?.let { chooseType(it) }
            _state.update { it.copy(notice = Notice(BookingTexts.CANCELLED, false)) }
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(BookingTexts.CANCEL_FAILED, true)) }
        }
    }

    /** "Entendido" on the notices: marks them seen on the server, so they do not show again. */
    suspend fun dismissNotices() {
        val repository = repository ?: return
        val ids = bookingNotices(_state.value.appointments).map { it.id }
        if (ids.isEmpty()) return
        val at = now()
        _state.update { state -> state.copy(appointments = state.appointments.map { if (it.id in ids) it.copy(seenAt = at) else it }) }
        try {
            repository.markSeen(ids, at)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not saved: they show again next time she opens the app, which is harmless.
        }
    }

    /** Where each time offered to her is still free: the offer itself carries only the time. */
    private suspend fun offeredSlots(
        repository: BookingRepository,
        waitlist: List<WaitlistEntry>,
        appointments: List<Appointment>,
    ): Map<String, List<FreeSlot>> = openOffers(waitlist, appointments, now()).associate { entry ->
        val start = entry.offeredStartsAt!!
        entry.id to repository.freeSlots(entry.consultTypeId, start, start + 1.days).filter { it.startsAt == start }
    }

    private suspend fun refreshOffers(repository: BookingRepository) {
        val state = _state.value
        val offers = try {
            offeredSlots(repository, state.waitlist, state.appointments)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyMap() // Not known; she reads them again when she opens the screen.
        }
        _state.update { it.copy(offers = offers) }
    }

    /** "Avisa-me se abrir uma vaga mais cedo": joins the list of the chosen type, for a consult before [until]. */
    suspend fun joinWaitlist(until: LocalDate) {
        val type = _state.value.type ?: return
        val patient = patientId ?: return
        changeWaitlist(WaitlistTexts.JOINED, WaitlistTexts.JOIN_FAILED) { it.joinWaitlist(patient, type.id, until) }
    }

    /** First tap on "Sair da lista de espera": asks to confirm. */
    fun askLeave(entryId: String?) = _state.update { it.copy(leaving = entryId, cancelling = null, chosen = null, notice = null) }

    /** Leaves the list she confirmed. A time offered to her goes to the next in line (the server does that). */
    suspend fun leaveWaitlist() {
        val id = _state.value.leaving ?: return
        changeWaitlist(WaitlistTexts.LEFT, WaitlistTexts.LEAVE_FAILED) { it.leaveWaitlist(id) }
    }

    private suspend fun changeWaitlist(done: String, failed: String, change: suspend (BookingRepository) -> Unit) {
        val repository = repository ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, notice = null) }
        try {
            change(repository)
            val waitlist = repository.waitlist()
            _state.update { it.copy(busy = false, leaving = null, waitlist = waitlist, notice = Notice(done, false)) }
            refreshOffers(repository)
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(failed, true)) }
        }
    }

    /** Requests a time offered to her. Like any other request, the professional approves or declines it. */
    suspend fun requestOffer(entryId: String, slot: FreeSlot) {
        val repository = repository ?: return
        val entry = _state.value.waitlist.firstOrNull { it.id == entryId } ?: return
        val patient = patientId ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, chosen = null, cancelling = null, leaving = null, notice = null) }
        try {
            repository.request(patient, entry.consultTypeId, slot)
            val appointments = repository.appointments()
            val waitlist = repository.waitlist()
            _state.update { it.copy(busy = false, appointments = appointments, waitlist = waitlist) }
            refreshOffers(repository)
            _state.value.type?.let { chooseType(it) }
            _state.update { it.copy(notice = Notice(BookingTexts.REQUESTED, false)) }
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: SlotTakenException) {
            _state.update { state ->
                state.copy(
                    busy = false, notice = Notice(WaitlistTexts.OFFER_GONE, true),
                    offers = state.offers + (entryId to state.offers[entryId].orEmpty().minus(slot)),
                )
            }
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(BookingTexts.SEND_FAILED, true)) }
        }
    }

    /** On sign out: forget her data. */
    fun reset() {
        patientId = null
        _state.value = BookingUiState()
    }

    companion object {
        /** How far ahead she sees free times (free_slots takes at most 93 days). */
        val SLOTS_AHEAD = 56.days
    }
}

/** Her next confirmed consult still to come, for Início. */
fun nextConfirmed(all: List<Appointment>, now: Instant): Appointment? =
    all.filter { it.status == AppointmentStatus.Confirmed && it.startsAt > now }.minByOrNull { it.startsAt }

/** Her requests still waiting for an answer, for Início. */
fun pendingRequests(all: List<Appointment>, now: Instant): List<Appointment> =
    all.filter { it.status == AppointmentStatus.Requested && it.startsAt > now }.sortedBy { it.startsAt }

/** The line under "Marcar consulta" on Início. */
fun bookingHomeSubtitle(all: List<Appointment>, now: Instant, zone: TimeZone): String {
    nextConfirmed(all, now)?.let { return BookingTexts.next(it, zone) }
    pendingRequests(all, now).firstOrNull()?.let { return BookingTexts.pending(it, zone) }
    return BookingTexts.HOME_SUBTITLE
}
