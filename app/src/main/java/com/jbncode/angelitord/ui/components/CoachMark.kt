package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.jbncode.angelitord.R
import kotlinx.coroutines.launch

/**
 * Consejo que señala [content] (el botón real) la primera vez. [T-02]
 *
 * Aparece cuando [show] es true y el botón ya está en pantalla (en una lista, cuando la
 * persona llega a él), y lo acerca a la vista. Se cierra con "Entendido" o tocando fuera;
 * entonces llama a [onDismiss] una vez, para guardar que ya se vio.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CoachMark(
    show: Boolean,
    title: String,
    text: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val state = rememberTooltipState(isPersistent = true)
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        bringIntoView.bringIntoView()
        // Persistente: show() espera hasta que se cierra (con el botón o tocando fuera)
        state.show()
        currentOnDismiss()
    }

    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                title = { Text(title) },
                action = {
                    TextButton(onClick = { scope.launch { state.dismiss() } }) {
                        Text(stringResource(R.string.tip_got_it))
                    }
                }
            ) { Text(text) }
        },
        state = state,
        modifier = Modifier.bringIntoViewRequester(bringIntoView)
    ) {
        content()
    }
}
