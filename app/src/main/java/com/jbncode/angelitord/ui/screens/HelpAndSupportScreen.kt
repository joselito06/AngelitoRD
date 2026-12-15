package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.utils.ExtraGroupGate

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.WhatsApp
import com.jbncode.angelitord.utils.AppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpAndSupportScreen(
    onNavigateBack: () -> Unit,
    onShowIntro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.help_title),
                onNavigationClick = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Contacto rápido
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.help_need_help),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.help_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Métodos de contacto
            Text(
                text = stringResource(R.string.help_contact),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            ContactMethodCard(
                icon = Icons.Default.Email,
                title = stringResource(R.string.help_email),
                subtitle = AppInfo.SUPPORT_EMAIL,
                description = stringResource(R.string.help_email_response),
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:${AppInfo.SUPPORT_EMAIL}")
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.help_email_subject))
                    }
                    context.startActivity(intent)
                }
            )

            ContactMethodCard(
                icon = Icons.WhatsApp,
                title = stringResource(R.string.help_whatsapp),
                //subtitle = "+1 (809) 555-0123",
                subtitle = stringResource(R.string.help_no_contact),
                description = stringResource(R.string.help_hours),
                onClick = {
                    /*val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse("https://wa.me/18095550123")
                    }
                    context.startActivity(intent)*/
                }
            )

            ContactMethodCard(
                icon = Icons.Default.Phone,
                title = stringResource(R.string.help_phone),
                //subtitle = "+1 (809) 555-0123",
                subtitle = stringResource(R.string.help_no_contact),
                description = stringResource(R.string.help_hours),
                onClick = {
                    /*val intent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:+18095550123")
                    }
                    context.startActivity(intent)*/
                }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Guía corta de cómo funciona [T-04] y la introducción otra vez [T-01]
            HowItWorksGuide(onShowIntro = onShowIntro)

            Spacer(modifier = Modifier.height(32.dp))

            // FAQs, según docs/reglas-de-negocio.md [T-05]
            Text(
                text = stringResource(R.string.help_faq),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            listOf(
                R.string.help_q_create to R.string.help_a_create,
                R.string.help_q_invite to R.string.help_a_invite,
                R.string.help_q_qr to R.string.help_a_qr,
                R.string.help_q_requests to R.string.help_a_requests,
                R.string.help_q_draw to R.string.help_a_draw,
                R.string.help_q_redraw to R.string.help_a_redraw,
                R.string.help_q_who_gives to R.string.help_a_who_gives,
                R.string.help_q_exclusions to R.string.help_a_exclusions,
                R.string.help_q_edit to R.string.help_a_edit,
                R.string.help_q_complete to R.string.help_a_complete,
                R.string.help_q_repeat_year to R.string.help_a_repeat_year,
                R.string.help_q_directions to R.string.help_a_directions,
                R.string.help_q_wishlist_links to R.string.help_a_wishlist_links,
                R.string.help_q_leave to R.string.help_a_leave,
                R.string.help_q_transfer to R.string.help_a_transfer,
                R.string.help_q_abandoned to R.string.help_a_abandoned,
                R.string.help_q_reminders to R.string.help_a_reminders,
                R.string.help_q_angelito_changed to R.string.help_a_angelito_changed,
                R.string.help_q_many to R.string.help_a_many,
                R.string.help_q_theme to R.string.help_a_theme,
                R.string.help_q_free to R.string.help_a_free,
                R.string.help_q_how_many_groups to R.string.help_a_how_many_groups, // [R-47]
                R.string.help_q_remove_ads to R.string.help_a_remove_ads,
                R.string.help_q_secure to R.string.help_a_secure,
                R.string.help_q_delete to R.string.help_a_delete
            ).forEach { (question, answer) ->
                // Solo "¿Cuántos grupos puedo organizar?" lleva un número: el de Remote Config
                val answerText = if (answer == R.string.help_a_how_many_groups) {
                    stringResource(answer, ExtraGroupGate.freeActiveGroups())
                } else stringResource(answer)
                FAQItem(question = stringResource(question), answer = answerText)
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Tutoriales
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.help_videos),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.help_videos_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                data = Uri.parse("https://www.youtube.com/@angelitord-w5y")
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.help_videos_button))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * "Cómo funciona": secciones cortas, de crear a salir. [T-04]
 * Cada sección se lee de una vez con TalkBack (título y texto).
 */
@Composable
private fun HowItWorksGuide(onShowIntro: () -> Unit) {
    val sections = listOf(
        Triple(Icons.Default.AddCircle, R.string.guide_create, R.string.guide_create_body),
        Triple(Icons.Default.Share, R.string.guide_invite, R.string.guide_invite_body),
        Triple(Icons.Default.PersonAdd, R.string.guide_requests, R.string.guide_requests_body),
        Triple(Icons.Default.Shuffle, R.string.guide_draw, R.string.guide_draw_body),
        Triple(Icons.Default.CardGiftcard, R.string.guide_angelito, R.string.guide_angelito_body),
        Triple(Icons.Default.Checklist, R.string.guide_wishlist, R.string.guide_wishlist_body),
        Triple(Icons.Default.ManageAccounts, R.string.guide_leave, R.string.guide_leave_body)
    )

    Text(
        text = stringResource(R.string.guide_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(modifier = Modifier.height(12.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            sections.forEach { (icon, title, body) ->
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onShowIntro,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.guide_show_intro))
            }
        }
    }
}

@Composable
fun ContactMethodCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FAQItem(
    question: String,
    answer: String
) {
    var expanded by remember { mutableStateOf(false) }
    // TalkBack dice si la respuesta está abierta o cerrada [UI-08]
    val state = stringResource(if (expanded) R.string.help_faq_expanded else R.string.help_faq_collapsed)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics { stateDescription = state },
        onClick = { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}