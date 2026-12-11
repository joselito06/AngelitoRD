package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.jbncode.angelitord.R
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.models.MyRequestState
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme
import com.jbncode.angelitord.utils.GroupStep

/*
 * Vistas previas del rediseño con datos de ejemplo, para revisar sin sesión ni Firebase:
 * teléfono de 360×640 con letra al 130 %, modo oscuro y tablet (riel + lista + detalle). [R-02, R-03, R-04]
 */

private val names = mapOf(
    "ana" to "Ana Pérez", "jose" to "José Rodríguez", "maria" to "María Castillo",
    "luis" to "Luis Pérez", "carmen" to "Carmen Gómez", "rafael" to "Rafael Fernández"
)
private val DAY = 24L * 60 * 60 * 1000

private val readyGroup = AngelitoGroup(
    groupId = "g1", groupName = "Familia Pérez", adminId = "ana", members = names.keys.toList(),
    memberNames = names, status = GroupStatus.READY, budget = 1500.0,
    eventDate = System.currentTimeMillis() + 18 * DAY, eventTime = 19 * 60
)
private val waitingGroup = AngelitoGroup(
    groupId = "g2", groupName = "Oficina Contabilidad", adminId = "ana", members = listOf("ana", "jose"),
    memberNames = names, status = GroupStatus.PENDING, pendingRequests = listOf("luis", "carmen")
)
private val drawnGroup = AngelitoGroup(
    groupId = "g3", groupName = "Amigos del colegio", adminId = "maria", members = names.keys.toList(),
    memberNames = names, status = GroupStatus.ASSIGNED, budget = 1000.0,
    eventDate = System.currentTimeMillis() + 12 * DAY
)
private val members = names.map { (id, name) -> User(userId = id, name = name) }

@Composable
private fun HomeListSample() {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeSectionHeader(stringResource(R.string.home_section_requests, 1))
        MyRequestTonalCard(MyJoinRequest("g9", "Vecinos Torre B", MyRequestState.WAITING), onRemove = {})
        HomeSectionHeader(stringResource(R.string.home_section_active, 3))
        HomeGroupCard(readyGroup, isAdmin = true, hasUnseenDraw = false, onClick = {}, selected = true)
        HomeGroupCard(waitingGroup, isAdmin = true, hasUnseenDraw = false, onClick = {})
        HomeGroupCard(drawnGroup, isAdmin = false, hasUnseenDraw = true, onClick = {})
        ArchivedToggle(count = 2, expanded = false, onToggle = {})
    }
}

@Composable
private fun DetailSample(dark: Boolean = false) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GroupStepper(current = GroupStep.DRAW)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NextStepCard(
                title = stringResource(R.string.step_draw_title),
                body = pluralStringResource(R.plurals.step_draw_body, 6, 6),
                primary = NextStepAction(stringResource(R.string.detail_draw), {}),
                secondary = NextStepAction(stringResource(R.string.step_invite_more_people), {})
            )
            EventInfoCard(readyGroup)
            MemberListCard(
                members, adminId = "ana", currentUserId = "ana",
                headerCount = stringResource(R.string.requests_header_count, 0)
            )
            if (!dark) MyAngelitoCard(drawnGroup, hasUnseenDraw = false, hasViewed = false, onSeeAngelito = {})
        }
    }
}

@Preview(name = "Mis grupos · 360×640 · letra 130 %", widthDp = 360, heightDp = 640, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneHomePreview() {
    AngelitoRDTheme(darkTheme = false) {
        Surface {
            AngelitoNavigationSuite(NavigationSuiteType.NavigationBar, "home", {}, {}) { HomeListSample() }
        }
    }
}

@Preview(name = "Detalle · 360×640 · letra 130 %", widthDp = 360, heightDp = 1400, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneDetailPreview() {
    AngelitoRDTheme(darkTheme = false) { Surface { DetailSample() } }
}

// Inglés: los textos suelen ser más largos; nada debe cortarse [R-30]
@Preview(name = "EN · Mis grupos · 360×640 · letra 130 %", locale = "en", widthDp = 360, heightDp = 640, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneHomeEnglishPreview() = PhoneHomePreview()

@Preview(name = "EN · Detalle · 360 · letra 130 %", locale = "en", widthDp = 360, heightDp = 1400, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneDetailEnglishPreview() = PhoneDetailPreview()

// Francés, portugués e italiano: textos aún más largos [R-31]
@Preview(name = "FR · Mis grupos · 360×640 · 130 %", locale = "fr", widthDp = 360, heightDp = 640, fontScale = 1.3f, showBackground = true)
@Preview(name = "PT · Mis grupos · 360×640 · 130 %", locale = "pt-rBR", widthDp = 360, heightDp = 640, fontScale = 1.3f, showBackground = true)
@Preview(name = "IT · Mis grupos · 360×640 · 130 %", locale = "it", widthDp = 360, heightDp = 640, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneHomeOtherLanguagesPreview() = PhoneHomePreview()

@Preview(name = "FR · Detalle · 360 · 130 %", locale = "fr", widthDp = 360, heightDp = 1500, fontScale = 1.3f, showBackground = true)
@Preview(name = "PT · Detalle · 360 · 130 %", locale = "pt-rBR", widthDp = 360, heightDp = 1500, fontScale = 1.3f, showBackground = true)
@Preview(name = "IT · Detalle · 360 · 130 %", locale = "it", widthDp = 360, heightDp = 1500, fontScale = 1.3f, showBackground = true)
@Composable
private fun PhoneDetailOtherLanguagesPreview() = PhoneDetailPreview()

@Preview(name = "Detalle oscuro · 360", widthDp = 360, heightDp = 1100, showBackground = true)
@Composable
private fun PhoneDetailDarkPreview() {
    AngelitoRDTheme(darkTheme = true) { Surface { DetailSample(dark = true) } }
}

@Preview(name = "Tablet 1280×800: riel + lista + detalle", widthDp = 1280, heightDp = 800, showBackground = true)
@Composable
private fun TabletPreview() {
    AngelitoRDTheme(darkTheme = false) {
        Surface {
            AngelitoNavigationSuite(NavigationSuiteType.NavigationRail, "home", {}, {}) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(380.dp).fillMaxHeight()) {
                        Text(
                            "Mis grupos",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 20.dp, top = 20.dp)
                        )
                        HomeListSample()
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f)) { DetailSample() }
                }
            }
        }
    }
}

@Suppress("unused")
private val unusedPadding = PaddingValues(0.dp)
