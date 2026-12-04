@file:OptIn(ExperimentalLayoutApi::class)

package com.stroexd.hsdecktracker.overlay

import android.content.Intent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stroexd.hsdecktracker.MainActivity
import com.stroexd.hsdecktracker.AppContainer
import com.stroexd.hsdecktracker.CollectionActivity
import com.stroexd.hsdecktracker.R
import com.stroexd.hsdecktracker.appContainer
import com.stroexd.hsdecktracker.core.collection.ReceivedStatus
import com.stroexd.hsdecktracker.core.util.formatNumber
import com.stroexd.hsdecktracker.core.vision.VisionGameTracker
import com.stroexd.hsdecktracker.core.cards.CardDatabase
import com.stroexd.hsdecktracker.core.tracker.CoachMechanics
import com.stroexd.hsdecktracker.core.tracker.TrackerState
import com.stroexd.hsdecktracker.ui.label
import com.stroexd.hsdecktracker.ui.labelRes
import com.stroexd.hsdecktracker.ui.message
import com.stroexd.hsdecktracker.ui.theme.HsColors
import com.stroexd.hsdecktracker.ui.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun OverlayContent(
    kind: CoachPanel,
    panelSize: DpSize,
    fixedHeight: Boolean,
    layoutLocked: Boolean,
    onLayoutLockedChange: (Boolean) -> Unit,
    onAdjustFont: (Float) -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onResize: (Float, Float) -> Unit,
    initiallyCollapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onTextInput: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val container = remember { context.appContainer }
    val state by container.tracker.state.collectAsStateWithLifecycle()
    val cardState by container.cards.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val metaState by container.meta.state.collectAsStateWithLifecycle()
    var collapsed by remember { mutableStateOf(initiallyCollapsed) }

    LaunchedEffect(collapsed) { onCollapsedChange(collapsed) }
    val activityId by remember { container.collectionActivity.map { it?.id } }.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(activityId) {
        if (kind == CoachPanel.DECK && activityId != null) collapsed = false
    }

    val dragModifier = if (layoutLocked) Modifier else Modifier.pointerInput(layoutLocked) {
        detectDragGestures(onDragEnd = onDragEnd, onDragCancel = onDragEnd) { change, dragAmount ->
            change.consume()
            onDrag(dragAmount.x, dragAmount.y)
        }
    }

    if (collapsed) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.alpha(settings.overlayOpacity),
            onClick = { collapsed = false },
        ) {
            Box(Modifier.size(BUBBLE_SIZE), contentAlignment = Alignment.Center) {
                Text(
                    "HS",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .width(panelSize.width)
            .then(if (fixedHeight && !layoutLocked) Modifier.height(panelSize.height) else Modifier.heightIn(max = panelSize.height))
            .alpha(settings.overlayOpacity),
    ) {
        Column {
            var controls by remember { mutableStateOf(false) }
            if (layoutLocked) {
                Row(Modifier.fillMaxWidth().clickable { controls = !controls }.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RecognitionDot(container)
                    Text(stringResource(R.string.coach_opponent), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (controls || !layoutLocked)
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (kind != CoachPanel.DECK) Text(stringResource(kind.title), style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = { onLayoutLockedChange(!layoutLocked) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (layoutLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = stringResource(if (layoutLocked) R.string.coach_unlock else R.string.coach_lock),
                    )
                }
                if (!layoutLocked && kind == CoachPanel.DECK) {
                    IconButton(onClick = { onAdjustFont(-0.1f) }) {
                        Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.coach_font_smaller))
                    }
                    IconButton(onClick = { onAdjustFont(0.1f) }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.coach_font_larger))
                    }
                }
                if (layoutLocked && kind == CoachPanel.DECK) {
                    IconButton(onClick = { collapsed = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.minimize))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                    }
                }
            }
            if (!layoutLocked) {
                Box(Modifier.fillMaxWidth().height(52.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .then(dragModifier), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.coach_move), style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(52.dp)
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .pointerInput(Unit) {
                        detectDragGestures(onDragEnd = onDragEnd, onDragCancel = onDragEnd) { change, amount ->
                            change.consume()
                            onResize(amount.x, amount.y)
                        }
                    }, contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.coach_resize), style = MaterialTheme.typography.labelMedium)
                }
            }
            val scanning by remember { container.recognition.map { it.scan != null }.distinctUntilChanged() }
                .collectAsStateWithLifecycle(initialValue = false)
            if (settings.showRecognitionDebug) RecognitionDebugLine(container)
            val recognition by container.recognition.collectAsStateWithLifecycle()
            val current = state
            if (!recognition.active) {
                Column(Modifier.padding(8.dp)) {
                    Text(stringResource(R.string.coach_capture_stopped), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = {
                        context.startActivity(Intent(context, MainActivity::class.java)
                            .setAction(MainActivity.ACTION_PLAY)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }) { Text(stringResource(R.string.coach_capture_resume)) }
                }
            } else if (scanning) {
                CollectionScanPanel(container)
            } else if (recognition.phase == VisionGameTracker.Phase.MULLIGAN && recognition.openingChoices.isNotEmpty()) {
                val keep = remember(recognition.openingChoices, cardState.db) {
                    com.stroexd.hsdecktracker.core.tracker.CoachAdvisor.openingKeep(recognition.openingChoices, cardState.db)
                }
                Text(if (keep == null) stringResource(R.string.mulligan_no_pick)
                    else stringResource(R.string.mulligan_keep, keep.name, keep.cost),
                    modifier = Modifier.padding(6.dp), style = MaterialTheme.typography.labelMedium)
            } else if (current == null || recognition.phase != VisionGameTracker.Phase.PLAYING) {
                if (cardState.db.isEmpty) IdleHint(container)
            } else {
                val last = current.opponentCards.lastOrNull()?.let(cardState.db::byDbfId)
                val archetype = remember(current.opponentCards, current.opponentClass, current.format, metaState) {
                    val predictions = container.predictOpponent(current, metaState)
                    val best = predictions.firstOrNull()
                    best?.deck?.archetypeName?.takeIf { name ->
                        best.matchedCards >= 2 && best.matchedCards == best.seenCards &&
                            predictions.filter { it.matchedCards == best.matchedCards }.all { it.deck.archetypeName == name }
                    }
                }
                val snapshot by container.coachSnapshot.collectAsStateWithLifecycle()
                var fresh by remember(snapshot) { mutableStateOf(snapshot?.isFresh(System.currentTimeMillis()) == true) }
                LaunchedEffect(snapshot) {
                    val stamp = snapshot?.capturedAt ?: return@LaunchedEffect
                    delay((stamp + 2501L - System.currentTimeMillis()).coerceAtLeast(0))
                    fresh = false
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {
                    val board = snapshot?.board?.takeIf { fresh }
                    val ownCount = board?.friendlyDeckCount?.toString()
                        ?: current.remainingCount.takeIf { current.initialCount > 0 }?.let { "≈$it" } ?: "?"
                    val lastEnemyDeck by container.lastEnemyDeck.collectAsStateWithLifecycle()
                    val enemyCount = board?.enemyDeckCount?.toString() ?: lastEnemyDeck?.let {
                        stringResource(R.string.last_deck_reading, it)
                    } ?: "?"
                    Text(stringResource(R.string.coach_deck_counts, ownCount, enemyCount),
                        style = MaterialTheme.typography.labelSmall)
                    val buffs = remember(current.opponentCards, cardState.db) {
                        current.opponentCards.mapNotNull { cardState.db.byDbfId(it)?.name }
                            .groupingBy { it.lowercase(java.util.Locale.ROOT) }.eachCount()
                    }
                    val handBuffs = (buffs["кровоотвод"] ?: 0) + (buffs["blood tap"] ?: 0)
                    val boardBuffs = (buffs["антимагический панцирь"] ?: 0) + (buffs["anti-magic shell"] ?: 0)
                    if (handBuffs > 0) Text(stringResource(R.string.memory_hand_buff, handBuffs), style = MaterialTheme.typography.labelSmall)
                    if (boardBuffs > 0) Text(stringResource(R.string.memory_board_buff, boardBuffs), style = MaterialTheme.typography.labelSmall)
                    if (archetype != null) Text(stringResource(R.string.coach_archetype, archetype), style = MaterialTheme.typography.labelSmall)
                    if (last != null) {
                        Text(stringResource(R.string.coach_last_enemy, last.name), style = MaterialTheme.typography.labelMedium)
                        if (fresh && snapshot?.ownTurn == true && !recognition.turnRecognitionLost) {
                            val hint = when {
                                "DEATHRATTLE" in last.mechanics -> R.string.coach_tip_deathrattle
                                "DIVINE_SHIELD" in last.mechanics -> R.string.coach_tip_shield
                                "TAUNT" in last.mechanics -> R.string.coach_tip_taunt
                                else -> null
                            }
                            if (hint != null) Text(stringResource(hint), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (recognition.turnRecognitionLost) Text(stringResource(R.string.coach_turn_not_visible), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun RecognitionDebugLine(container: AppContainer) {
    val recognition by container.recognition.collectAsStateWithLifecycle()
    if (!recognition.active) return
    Text(
        stringResource(
            R.string.recognition_debug,
            stringResource(recognition.phase.labelRes()),
            recognition.frames,
            recognition.recognized.joinToString(", "),
        ),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun CollectionActivityCard(container: AppContainer) {
    val activity by container.collectionActivity.collectAsStateWithLifecycle()
    val current = activity ?: return
    val cardState by container.cards.state.collectAsStateWithLifecycle()
    fun name(id: Int) = cardState.db.byDbfId(id)?.name ?: "#$id"
    val removed = -current.cards.sumOf { it.copies }
    val dust = (if (current.dust > 0) "+" else "") + formatNumber(current.dust)
    val lines: List<String> = when (current.kind) {
        CollectionActivity.Kind.PACK -> {
            val newCards = current.cards.count { it.status == ReceivedStatus.NEW }
            val duplicates = current.cards.count { it.status == ReceivedStatus.DUPLICATE }
            val summary = listOfNotNull(
                stringResource(R.string.activity_new, newCards).takeIf { newCards > 0 },
                pluralStringResource(R.plurals.activity_duplicates, duplicates, duplicates).takeIf { duplicates > 0 },
            ).joinToString(" · ")
            val shown = current.cards.sortedBy { it.status?.let { status -> PACK_ORDER.indexOf(status) } }.take(MAX_ACTIVITY_LINES)
            listOf(pluralStringResource(R.plurals.activity_pack, current.cards.size, current.cards.size), summary) +
                shown.map { changed ->
                    val card = cardState.db.byDbfId(changed.dbfId)
                    when (changed.status) {
                        ReceivedStatus.NEW -> stringResource(R.string.activity_card_new, name(changed.dbfId))
                        ReceivedStatus.DUPLICATE ->
                            stringResource(R.string.activity_card_duplicate, name(changed.dbfId), formatNumber(card?.rarityType?.disenchantValue ?: 0))
                        else -> name(changed.dbfId)
                    }
                } +
                listOfNotNull((current.cards.size - shown.size).takeIf { it > 0 }?.let { stringResource(R.string.more_issues, it) })
        }
        CollectionActivity.Kind.DISENCHANT ->
            listOf(stringResource(R.string.activity_disenchanted, current.cards.joinToString { name(it.dbfId) }), stringResource(R.string.activity_dust, dust))
        CollectionActivity.Kind.CRAFT ->
            listOf(stringResource(R.string.activity_crafted, current.cards.joinToString { name(it.dbfId) }), stringResource(R.string.activity_dust, dust))
        CollectionActivity.Kind.MASS_DISENCHANT -> if (current.undo == null) {
            listOf(stringResource(R.string.activity_mass_question), pluralStringResource(R.plurals.activity_mass_proposal, removed, removed, dust))
        } else {
            listOf(pluralStringResource(R.plurals.activity_mass_done, removed, removed), stringResource(R.string.activity_dust, dust))
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(6.dp),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            lines.filter { it.isNotEmpty() }.forEachIndexed { i, text ->
                Text(
                    text,
                    style = if (i == 0) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == 0) FontWeight.Bold else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (current.undo == null) {
                    TextButton(onClick = { container.dismissCollectionActivity() }) { Text(stringResource(R.string.no)) }
                    TextButton(onClick = { container.confirmMassDisenchant() }) { Text(stringResource(R.string.remove)) }
                } else {
                    TextButton(onClick = { container.undoCollectionActivity() }) { Text(stringResource(R.string.undo)) }
                    TextButton(onClick = { container.dismissCollectionActivity() }) { Text(stringResource(R.string.ok)) }
                }
            }
        }
    }
}

internal val BUBBLE_SIZE = 56.dp

private val PACK_ORDER = listOf(ReceivedStatus.NEW, ReceivedStatus.DUPLICATE, ReceivedStatus.COPY)
private const val MAX_ACTIVITY_LINES = 6

@Composable
private fun CollectionScanPanel(container: AppContainer) {
    val context = LocalContext.current
    val recognition by container.recognition.collectAsStateWithLifecycle()
    val scan = recognition.scan ?: return
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            stringResource(if (recognition.active) R.string.scan_instructions else R.string.scan_needs_capture),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(stringResource(R.string.scan_progress, scan.pages, scan.cards, scan.copies), style = MaterialTheme.typography.labelLarge)
        if (scan.lastPage.isNotEmpty()) {
            Text(
                stringResource(R.string.scan_last_page, scan.lastPage.joinToString(", ")),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = {
                container.finishCollectionScan(save = true) { changed ->
                    context.toast(context.resources.getQuantityString(R.plurals.scan_saved, changed, changed))
                }
            },
            enabled = scan.cards > 0,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.save)) }
        OutlinedButton(onClick = { container.finishCollectionScan(save = false) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun IdleHint(container: AppContainer) {
    val recognition by container.recognition.collectAsStateWithLifecycle()
    val cards by container.cards.state.collectAsStateWithLifecycle()
    Column(Modifier.padding(10.dp)) {
        val message = when {
            cards.db.isEmpty && cards.loading -> stringResource(R.string.loading_cards)
            cards.db.isEmpty && cards.error != null -> cards.error!!.message()
            cards.db.isEmpty -> stringResource(R.string.coach_cards_missing)
            recognition.frames == 0 -> stringResource(R.string.coach_waiting_frames)
            else -> stringResource(R.string.coach_waiting_game, recognition.frames)
        }
        Text(message, style = MaterialTheme.typography.bodySmall)
        if (cards.db.isEmpty && !cards.loading) {
            TextButton(onClick = { container.refreshCards() }) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
private fun RecognitionDot(container: AppContainer) {
    val recognition by container.recognition.collectAsStateWithLifecycle()
    val color = when {
        !recognition.active -> MaterialTheme.colorScheme.outline
        recognition.turnRecognitionLost -> HsColors.Warning
        recognition.phase == VisionGameTracker.Phase.PLAYING || recognition.phase == VisionGameTracker.Phase.MULLIGAN -> HsColors.Win
        else -> HsColors.Warning
    }
    Box(
        Modifier
            .padding(end = 6.dp)
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}




@Composable
private fun CoachProgressPanel(
    container: AppContainer,
    state: TrackerState,
    db: CardDatabase,
) {
    val recognition by container.recognition.collectAsStateWithLifecycle()
    if (!recognition.active || recognition.phase != VisionGameTracker.Phase.PLAYING) return
    val progress = remember(state.opponentCards, db) {
        CoachMechanics.opponentProgress(state, db)
    }
    if (progress.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        progress.forEach { item ->
            Text(item.label + " " + item.observed + "/" + item.target,
                style = MaterialTheme.typography.labelSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(item.target) { i ->
                    Box(Modifier.weight(1f).size(5.dp).background(
                        if (i < item.observed) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        RoundedCornerShape(2.dp)
                    ))
                }
            }
        }
    }
}


@Composable
private fun CoachOpponentHistory(state: TrackerState, db: CardDatabase) {
    val recent = remember(state.opponentCards, db) {
        state.opponentCards.asReversed().groupingBy { it }.eachCount().entries
            .mapNotNull { entry -> db.byDbfId(entry.key)?.let { it.name to entry.value } }.take(5)
    }
    if (recent.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.coach_observed_cards), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        recent.forEach { (name, count) ->
            Text("$name ×$count", style = MaterialTheme.typography.labelSmall)
        }
    }
}
