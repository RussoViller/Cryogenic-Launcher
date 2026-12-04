package com.russoviller.cryogenic.ui.screens.content.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.setting.enums.CryoLiquidWave
import com.russoviller.cryogenic.ui.base.BaseScreen
import com.russoviller.cryogenic.ui.components.AnimatedColumn
import com.russoviller.cryogenic.ui.components.CryoInterface2
import com.russoviller.cryogenic.ui.components.animated
import com.russoviller.cryogenic.ui.components.findActivity
import com.russoviller.cryogenic.ui.components.verticalScrollWithBar
import com.russoviller.cryogenic.ui.screens.NestedNavKey
import com.russoviller.cryogenic.ui.screens.NormalNavKey
import com.russoviller.cryogenic.ui.screens.TitledNavKey
import com.russoviller.cryogenic.ui.screens.content.settings.layouts.CardPosition
import com.russoviller.cryogenic.ui.screens.content.settings.layouts.ListSettingsCard
import com.russoviller.cryogenic.ui.screens.content.settings.layouts.SettingsCardColumn
import com.russoviller.cryogenic.ui.screens.content.settings.layouts.SwitchSettingsCard

/**
 * Aba "Liquid Glass": ligar/desligar (a onda sai de onde a pessoa tocou), cutscene, segurar para
 * ligar e as formas da onda de quando liga (sem cutscene) e de quando desliga.
 */
@Composable
fun LiquidGlassSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.LiquidGlass, settingsScreenKey, false)
    ) { isVisible ->
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 12.dp),
            isVisible = isVisible
        ) {
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    //o cartão inteiro liga/desliga; a onda sai do ponto tocado
                    val holder = remember { TouchHolder() }
                    SwitchSettingsCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { holder.coords = it }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val down = event.changes.firstOrNull { it.pressed } ?: continue
                                        val c = holder.coords
                                        if (c != null && c.isAttached) holder.last = c.localToWindow(down.position)
                                    }
                                }
                            },
                        position = CardPosition.Top,
                        checked = AllSettings.cryoInterface2.state,
                        onCheckedChange = {
                            val origin = holder.last
                                ?: holder.coords?.takeIf { it.isAttached }?.boundsInWindow()?.center
                                ?: Offset.Zero
                            CryoInterface2.request(context.findActivity(), origin, scope)
                        },
                        title = stringResource(R.string.cryo_ui2_setting_title),
                        summary = stringResource(R.string.cryo_ui2_setting_summary)
                    )
                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.cryoLiquidSkipCutscene,
                        title = stringResource(R.string.cryo_ui2_cutscene_title),
                        summary = stringResource(R.string.cryo_ui2_cutscene_summary)
                    )
                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.cryoLiquidSkipHold,
                        title = stringResource(R.string.cryo_ui2_skiphold_title),
                        summary = stringResource(R.string.cryo_ui2_skiphold_summary)
                    )
                }
            }

            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    ListSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.cryoLiquidWaveOn,
                        items = CryoLiquidWave.entries,
                        title = stringResource(R.string.cryo_wave_on_title),
                        summary = stringResource(R.string.cryo_wave_on_summary),
                        getItemText = { stringResource(it.textRes) },
                        //com a cutscene ativa, ligar toca a cutscene (a onda é só sem ela)
                        enabled = AllSettings.cryoLiquidSkipCutscene.state
                    )
                    ListSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.cryoLiquidWaveOff,
                        items = CryoLiquidWave.entries,
                        title = stringResource(R.string.cryo_wave_off_title),
                        summary = stringResource(R.string.cryo_wave_off_summary),
                        getItemText = { stringResource(it.textRes) }
                    )
                }
            }
        }
    }
}

/** Último toque no cartão do Liquid Glass (na janela). */
private class TouchHolder {
    var coords: LayoutCoordinates? = null
    var last: Offset? = null
}
