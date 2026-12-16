package com.inutri

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/** On Início (INU-96): the notices of decided requests, then "Marcar consulta" with her next consult or pending request. */
@Composable
internal fun BookingHomeCards(state: BookingUiState, zone: TimeZone, onOpen: () -> Unit, onSeen: () -> Unit) {
    val body = LocalBody.current
    val notices = bookingNotices(state.appointments)
    if (notices.isNotEmpty()) {
        Card(background = Brand.LightSalmon) {
            for (appointment in notices) {
                BasicText(BookingTexts.notice(appointment, zone), style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
            }
            BasicText(
                BookingTexts.SEEN,
                Modifier.clickable(role = Role.Button, onClick = onSeen).padding(vertical = 8.dp),
                body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp),
            )
        }
    }
    // A time offered from the waiting list (INU-97): shows until she requests it or leaves the list.
    for (entry in openOffers(state.waitlist, state.appointments, Clock.System.now())) {
        Card(background = Brand.LightSalmon, onClick = onOpen) {
            BasicText(WaitlistTexts.offer(entry.offeredStartsAt!!, zone), style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
            BasicText(WaitlistTexts.OFFER_SEE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp))
        }
    }
    Card(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(BookingTexts.TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
                Small(bookingHomeSubtitle(state.appointments, Clock.System.now(), zone))
            }
            BasicText("›", style = body.copy(fontSize = 26.sp, color = Brand.Rind, fontWeight = FontWeight.Bold))
        }
    }
}

/** "Marcar consulta" (INU-96): her appointments with their state, then the consult type and its free times. */
@Composable
fun BookingScreen(controller: BookingController, zone: TimeZone, onBack: () -> Unit) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    fun go(action: suspend BookingController.() -> Unit) {
        if (!state.busy) scope.launch { controller.action() }
    }
    LaunchedEffect(Unit) { controller.open() }
    val body = LocalBody.current
    Page {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BasicText(
                BookingTexts.BACK,
                Modifier.clickable(role = Role.Button, onClick = onBack).padding(vertical = 6.dp),
                body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
            )
            BasicText(BookingTexts.TITLE, Modifier.semantics { heading() }, body.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
        }
        NoticeBox(state.notice)
        if (state.loading) return@Page Small("A carregar…")
        MyWaitlist(state, zone, ::go, controller)
        MyAppointments(state, zone, ::go, controller)
        ChooseTime(state, zone, ::go, controller)
    }
}

/** Where she is on the waiting list (INU-97), with a time offered to her first, and how to leave. */
@Composable
private fun MyWaitlist(state: BookingUiState, zone: TimeZone, go: (suspend BookingController.() -> Unit) -> Unit, controller: BookingController) {
    val now = Clock.System.now()
    val today = now.toLocalDateTime(zone).date
    val entries = openEntries(state.waitlist).sortedBy { offeredTime(it, state.appointments, now) == null }
    if (entries.isEmpty()) return
    val body = LocalBody.current
    BasicText(WaitlistTexts.TITLE, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    for (entry in entries) {
        val offered = offeredTime(entry, state.appointments, now)
        Card(background = if (offered != null) Brand.LightSalmon else Color.White) {
            if (offered != null) {
                BasicText(WaitlistTexts.offer(offered, zone), style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                entry.consultTypeName?.let { Small(it) }
                val places = state.offers[entry.id]
                if (places != null) Small(if (places.isEmpty()) WaitlistTexts.OFFER_GONE else WaitlistTexts.OFFER_HOW)
                for (slot in places.orEmpty()) {
                    Small(slotWhere(slot))
                    MainButton(BookingTexts.REQUEST, state.busy) { go { requestOffer(entry.id, slot) } }
                }
            } else {
                entry.consultTypeName?.let { BasicText(it, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp)) }
                Small(WaitlistTexts.before(entry.untilDate))
                Small(if (entry.untilDate <= today) WaitlistTexts.DATE_PASSED else WaitlistTexts.WAITING)
            }
            if (state.leaving == entry.id) {
                Small(WaitlistTexts.LEAVE_ASK)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ActionText(if (state.busy) "Um momento…" else WaitlistTexts.LEAVE_YES) { go { leaveWaitlist() } }
                    ActionText(BookingTexts.CANCEL_NO) { controller.askLeave(null) }
                }
            } else {
                ActionText(WaitlistTexts.LEAVE) { controller.askLeave(entry.id) }
            }
        }
    }
}

/** "Avisa-me se abrir uma vaga mais cedo" (INU-97): always shows while she is not on the list of this type yet. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun JoinWaitlist(state: BookingUiState, type: ConsultType, zone: TimeZone, go: (suspend BookingController.() -> Unit) -> Unit) {
    val today = Clock.System.now().toLocalDateTime(zone).date
    if (openEntries(state.waitlist).any { it.consultTypeId == type.id }) return
    val choices = untilChoices(state.slots, today, zone)
    var asking by remember(type.id) { mutableStateOf(false) }
    var until by remember(type.id, choices) { mutableStateOf(choices.last()) }
    val body = LocalBody.current
    Card(background = Brand.LightGreen) {
        if (!asking) {
            ActionText(WaitlistTexts.JOIN) { asking = true }
        } else {
            BasicText(WaitlistTexts.UNTIL, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (day in choices) Pill(WaitlistTexts.before(day), day == until) { until = day }
            }
            MainButton(WaitlistTexts.JOIN_SEND, state.busy) { go { joinWaitlist(until) } }
            ActionText(WaitlistTexts.JOIN_NO) { asking = false }
        }
    }
}

@Composable
private fun MyAppointments(state: BookingUiState, zone: TimeZone, go: (suspend BookingController.() -> Unit) -> Unit, controller: BookingController) {
    val now = Clock.System.now()
    val mine = upcomingAppointments(state.appointments, now)
    if (mine.isEmpty()) return
    val body = LocalBody.current
    BasicText(BookingTexts.MINE, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    for (appointment in mine) {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        whenLabel(appointment.startsAt, zone),
                        style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp),
                    )
                    Small(listOfNotNull(appointment.consultTypeName, appointmentWhere(appointment)).joinToString(" · "))
                    appointment.location?.address?.takeIf { appointment.status == AppointmentStatus.Confirmed }?.let { Small(it) }
                }
                StatusChip(appointment.status)
            }
            appointment.message?.takeIf { appointment.status == AppointmentStatus.Declined || appointment.status == AppointmentStatus.Cancelled }?.let { message ->
                Column(
                    Modifier.fillMaxWidth().background(Brand.LightSalmon, RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BasicText(BookingTexts.MESSAGE, style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 13.sp))
                    BasicText(message, style = body.copy(fontSize = 14.sp, lineHeight = 20.sp))
                }
            }
            if (canCancel(appointment, now)) {
                if (state.cancelling == appointment.id) {
                    Small(BookingTexts.CANCEL_ASK)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ActionText(if (state.busy) "Um momento…" else BookingTexts.CANCEL_YES) { go { cancel() } }
                        ActionText(BookingTexts.CANCEL_NO) { controller.askCancel(null) }
                    }
                } else {
                    ActionText(BookingTexts.CANCEL) { controller.askCancel(appointment.id) }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.ChooseTime(state: BookingUiState, zone: TimeZone, go: (suspend BookingController.() -> Unit) -> Unit, controller: BookingController) {
    val body = LocalBody.current
    if (state.types.isEmpty()) {
        return Card(background = Brand.LightGreen) { BasicText(BookingTexts.NO_TYPES, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp)) }
    }
    BasicText(BookingTexts.INTRO, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
    if (state.types.size > 1) {
        BasicText(BookingTexts.CHOOSE_TYPE, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
        for (type in state.types) {
            val on = type == state.type
            Card(background = if (on) Brand.LightGreen else Color.White, onClick = { go { chooseType(type) } }) {
                BasicText(type.name, Modifier.semantics { selected = on }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                Small(consultTypeLabel(type))
            }
        }
    } else {
        state.type?.let { Small("${it.name} · ${consultTypeLabel(it)}") }
    }
    if (state.type == null) return
    BasicText(BookingTexts.CHOOSE_TIME, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    if (state.loadingSlots) return Small("A carregar…")
    JoinWaitlist(state, state.type, zone, go)
    val days = slotDays(state.slots, zone)
    if (days.isEmpty()) {
        return Card(background = Brand.LightGreen) { BasicText(BookingTexts.NO_SLOTS, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp)) }
    }
    for (day in days) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(longDayLabel(day.day), style = body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (slot in day.slots) {
                    val on = slot == state.chosen
                    Pill(hourLabel(slot.startsAt, zone) + if (distinctPlaces(day)) " · ${slotWhere(slot)}" else "", on) {
                        controller.choose(if (on) null else slot)
                    }
                }
            }
            state.chosen?.takeIf { it in day.slots }?.let { slot ->
                Card(background = Brand.LightGreen) {
                    BasicText(whenLabel(slot.startsAt, zone), style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                    Small("${state.type.name} · ${slotWhere(slot)}")
                    MainButton(BookingTexts.REQUEST, state.busy) { go { request() } }
                }
            }
        }
    }
}

/** With one place only, the times show without it. */
private fun distinctPlaces(day: SlotDay): Boolean = day.slots.map { it.locationId }.distinct().size > 1

/** Requested on honey, confirmed on light green, not confirmed and cancelled on cream with a border. Never red (brand tone). */
@Composable
private fun StatusChip(status: AppointmentStatus) {
    val background = when (status) {
        AppointmentStatus.Requested -> Brand.Honey
        AppointmentStatus.Confirmed -> Brand.LightGreen
        AppointmentStatus.Declined, AppointmentStatus.Cancelled -> Brand.Cream
    }
    val neutral = background == Brand.Cream
    BasicText(
        BookingTexts.statusLabel(status),
        Modifier.background(background, RoundedCornerShape(99.dp))
            .then(if (neutral) Modifier.border(1.dp, Brand.Border, RoundedCornerShape(99.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        LocalBody.current.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand.Seed),
    )
}

/** One choice among several: a time, or a date of the waiting list. */
@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    BasicText(
        text,
        Modifier.heightIn(min = 44.dp)
            .background(if (on) Brand.Rind else Color.White, shape)
            .border(1.dp, if (on) Brand.Rind else Brand.Border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        LocalBody.current.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (on) Brand.Cream else Brand.Rind),
    )
}

@Composable
private fun ActionText(text: String, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        LocalBody.current.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp),
    )
}
