package com.inutri

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

/** First access (mockup "App · Consentimento"): nothing else opens until she agrees (INU-22). */
@Composable
internal fun ConsentScreen(state: AuthUiState, onConsent: (Boolean) -> Unit, onSignOut: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    var readingPolicy by rememberSaveable { mutableStateOf(false) }
    if (readingPolicy) return PolicyScreen { readingPolicy = false }
    val body = LocalBody.current
    Page {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(PrivacyTexts.CONSENT_EYEBROW, style = body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brand.Rind))
            BasicText(
                PrivacyTexts.CONSENT_TITLE,
                Modifier.semantics { heading() },
                body.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind),
            )
            BasicText(PrivacyTexts.CONSENT_INTRO, style = body.copy(lineHeight = 22.sp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((title, text) in PrivacyTexts.CONSENT_POINTS) {
                Card {
                    BasicText(title, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                    BasicText(text, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
                }
            }
        }
        Form {
            LinkButton(PrivacyTexts.READ_POLICY) { readingPolicy = true }
            AgreeBox(agreed) { agreed = !agreed }
            NoticeBox(state.notice)
            MainButton(PrivacyTexts.CONSENT_CONTINUE, state.busy) { onConsent(agreed) }
            BasicText(PrivacyTexts.PROVISIONAL, Modifier.fillMaxWidth(), body.copy(fontSize = 13.sp, textAlign = TextAlign.Center))
            LinkButton("Sair", onSignOut)
        }
    }
}

/** The tick box: a large touch target, read as a checkbox. */
@Composable
private fun AgreeBox(agreed: Boolean, onToggle: () -> Unit) {
    val body = LocalBody.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .background(if (agreed) Brand.LightGreen else Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, if (agreed) Brand.Rind else Brand.Border, RoundedCornerShape(14.dp))
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics { selected = agreed }
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp)
                .background(if (agreed) Brand.Rind else Color.White, RoundedCornerShape(6.dp))
                .border(2.dp, Brand.Rind, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (agreed) BasicText("✓", style = body.copy(color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp))
        }
        BasicText(PrivacyTexts.CONSENT_CHECK, Modifier.weight(1f), body.copy(fontSize = 15.sp, lineHeight = 21.sp))
    }
}

/** The full privacy policy (provisional until the lawyer's text arrives). */
@Composable
internal fun PolicyScreen(onBack: () -> Unit) {
    val body = LocalBody.current
    Page {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(
                PrivacyTexts.POLICY_TITLE,
                Modifier.semantics { heading() },
                body.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind),
            )
            BasicText(PrivacyTexts.PROVISIONAL, style = body.copy(fontSize = 13.sp))
        }
        PolicySections()
        BasicText("Versão $CONSENT_VERSION", style = body.copy(fontSize = 13.sp))
        Form { LinkButton(PrivacyTexts.BACK, onBack) }
    }
}

@Composable
private fun ColumnScope.PolicySections() {
    val body = LocalBody.current
    for ((title, text) in PrivacyTexts.POLICY_SECTIONS) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BasicText(title, Modifier.semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            BasicText(text, style = body.copy(fontSize = 15.sp, lineHeight = 22.sp))
        }
    }
}

/** "Privacidade e os teus dados", from Início: the policy and the requests for a copy or deletion of her data. */
@Composable
internal fun PrivacyScreen(privacy: PrivacyController, onBack: () -> Unit) {
    val state by privacy.state.collectAsState()
    val scope = rememberCoroutineScope()
    var readingPolicy by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { privacy.load() }
    if (readingPolicy) return PolicyScreen { readingPolicy = false }
    val body = LocalBody.current
    val zone = TimeZone.currentSystemDefault()
    Page {
        BasicText(
            PrivacyTexts.PRIVACY_TITLE,
            Modifier.semantics { heading() },
            body.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind),
        )
        Card(onClick = { readingPolicy = true }) {
            BasicText(PrivacyTexts.POLICY_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            Small("Versão $CONSENT_VERSION")
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BasicText(PrivacyTexts.YOUR_DATA, Modifier.semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 20.sp))
            BasicText(PrivacyTexts.YOUR_DATA_TEXT, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
            NoticeBox(state.notice)
            if (state.loading) Small("A carregar…")
            for (kind in DataRequestKind.entries) {
                RequestCard(
                    label = if (kind == DataRequestKind.Export) PrivacyTexts.ASK_EXPORT else PrivacyTexts.ASK_DELETE,
                    status = requestStatus(state.requests, kind, zone),
                    enabled = !state.busy && !state.loading && openRequest(state.requests, kind) == null,
                ) { scope.launch { privacy.ask(kind) } }
            }
            if (state.confirming == DataRequestKind.Delete) {
                Card(background = Brand.LightSalmon) {
                    BasicText(PrivacyTexts.CONFIRM_DELETE_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
                    BasicText(PrivacyTexts.CONFIRM_DELETE_TEXT, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
                    MainButton(PrivacyTexts.CONFIRM_YES, state.busy) { scope.launch { privacy.confirm() } }
                    LinkButton(PrivacyTexts.CONFIRM_NO) { privacy.cancel() }
                }
            }
        }
        Form { LinkButton(PrivacyTexts.BACK, onBack) }
    }
}

@Composable
private fun RequestCard(label: String, status: String?, enabled: Boolean, onClick: () -> Unit) {
    val body = LocalBody.current
    Card(onClick = if (enabled) onClick else null) {
        BasicText(label, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
        status?.let { Small(it) }
    }
}
