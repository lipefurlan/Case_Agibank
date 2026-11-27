package com.felipe.tvshows.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.StreamingOption
import com.felipe.tvshows.presentation.components.ArrowOutIcon
import com.felipe.tvshows.presentation.components.PillButton
import com.felipe.tvshows.presentation.components.PillStyle
import com.felipe.tvshows.presentation.theme.Series

/**
 * "Assistir no streaming": com 1 opção abre direto; com 2 ou mais abre uma folha para escolher.
 * Sem nenhuma opção o botão nem aparece (e "Mais informações" vira o botão principal).
 *
 * `isAppInstalled` vem do Fragment (precisa do PackageManager) e só muda o texto de apoio:
 * "App instalado" ou "Abre no navegador".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamingButton(
    options: List<StreamingOption>,
    onOpen: (StreamingOption) -> Unit,
    isAppInstalled: (url: String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    // rememberSaveable: se girar a tela com a folha aberta, ela continua aberta.
    var picking by rememberSaveable { mutableStateOf(false) }
    PillButton(
        text = if (options.size == 1) stringResource(R.string.detail_watch_on, options.first().name) else stringResource(R.string.detail_watch),
        onClick = { if (options.size == 1) onOpen(options.first()) else picking = true },
        style = PillStyle.Solid,
        leadingPlay = true,
        modifier = modifier.fillMaxWidth(),
    )
    if (picking) {
        val c = Series.colors
        ModalBottomSheet(
            onDismissRequest = { picking = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.sheet,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(Modifier.padding(horizontal = 18.dp).navigationBarsPadding().padding(bottom = 18.dp)) {
                Text(stringResource(R.string.detail_watch_pick).uppercase(), style = Series.type.label)
                Text(
                    stringResource(R.string.detail_watch_pick_body),
                    style = Series.type.small,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                options.forEach { option ->
                    HorizontalDivider(color = c.line)
                    OptionRow(option, installed = remember(option.url) { isAppInstalled(option.url) }) {
                        picking = false
                        onOpen(option)
                    }
                }
                HorizontalDivider(color = c.line)
                PillButton(
                    text = stringResource(R.string.detail_watch_cancel),
                    onClick = { picking = false },
                    style = PillStyle.Outline,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun OptionRow(option: StreamingOption, installed: Boolean, onClick: () -> Unit) {
    val c = Series.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        // "Logo": quadrado com a inicial, numa cor fixa derivada do nome (sem usar marca de ninguém).
        Box(
            Modifier.size(36.dp).background(logoColor(option.name), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(option.name.take(1).uppercase(), style = Series.type.cardTitle.copy(fontSize = 16.sp, color = Color.White))
        }
        Column(Modifier.weight(1f)) {
            Text(option.name, style = Series.type.cardTitle.copy(fontSize = 15.sp))
            Text(
                stringResource(if (installed) R.string.detail_watch_app else R.string.detail_watch_browser),
                style = Series.type.mono.copy(fontSize = 11.sp, color = if (installed) c.accent else c.muted),
                maxLines = 1,
            )
        }
        ArrowOutIcon(c.ink)
    }
}

/** Mesma cor sempre para o mesmo nome: matiz pelo hash, saturação e luz fixas. */
private fun logoColor(name: String): Color {
    val hue = Math.floorMod(name.lowercase().hashCode(), 360).toFloat()
    return Color(ColorUtils.HSLToColor(floatArrayOf(hue, 0.45f, 0.42f)))
}

