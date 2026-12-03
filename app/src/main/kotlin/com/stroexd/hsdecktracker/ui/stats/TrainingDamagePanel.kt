package com.stroexd.hsdecktracker.ui.stats

import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.stroexd.hsdecktracker.R
import com.stroexd.hsdecktracker.core.tracker.TrainingDamage
import java.util.Locale

@Composable
internal fun TrainingDamagePanel() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var mana by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var attack by rememberSaveable { mutableStateOf("") }
    var inputs by rememberSaveable { mutableStateOf("") }
    var comboActive by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = expanded, onClick = { expanded = !expanded }, label = { Text(stringResource(R.string.coach_training)) })
        if (!expanded) return@Column

        Text(stringResource(R.string.coach_training_scope), style = MaterialTheme.typography.bodySmall)
        TrainingNumber(mana, { mana = it }, R.string.coach_training_mana)
        TrainingNumber(target, { target = it }, R.string.coach_training_target)
        TrainingNumber(attack, { attack = it }, R.string.coach_training_attack)
        FilterChip(
            selected = comboActive,
            onClick = { comboActive = !comboActive },
            label = { Text(stringResource(R.string.coach_training_combo)) },
        )
        val rows = inputs.lineSequence().filter { it.isNotBlank() }.map { row ->
            val fields = row.trim().split(Regex("\\s+"))
            val values = fields.mapNotNull { it.toIntOrNull() }
            if (values.size != fields.size || values.size !in 2..3) null
            else TrainingDamage.Play(values[0], values[1], values.getOrElse(2) { 0 })
        }.take(TrainingDamage.MAX_PLAYS + 1).toList()
        OutlinedTextField(
            value = inputs,
            onValueChange = { if (it.length <= 256) inputs = it },
            label = { Text(stringResource(R.string.coach_training_plays)) },
            supportingText = { Text(stringResource(R.string.coach_training_example)) },
            isError = rows.any { it == null } || rows.size > TrainingDamage.MAX_PLAYS,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 5,
        )
        val manaValue = mana.toIntOrNull()
        val targetValue = target.toIntOrNull()
        val attackValue = attack.toIntOrNull()
        if (manaValue != null && targetValue != null && attackValue != null && rows.none { it == null }) {
            val result = TrainingDamage.analyze(manaValue, targetValue, attackValue, rows.filterNotNull(), comboActive)
            if (result == null) {
                Text(stringResource(R.string.coach_training_invalid), color = MaterialTheme.colorScheme.error)
            } else {
                val damage = stringResource(
                    if (result.lethal) R.string.coach_training_lethal else R.string.coach_training_damage,
                    result.damage,
                    result.manaSpent,
                )
                Text(damage)
                val order = result.order.takeIf { it.isNotEmpty() }?.let {
                    stringResource(R.string.coach_training_order, it.joinToString(" → ") { row -> (row + 1).toString() })
                }
                if (order != null) Text(order)
                ReadTrainingResult(listOfNotNull(damage, order).joinToString(". "))
            }
        }
    }
}

@Composable
private fun TrainingNumber(value: String, onChange: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) onChange(it) },
        label = { Text(stringResource(label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}


@Composable
private fun ReadTrainingResult(summary: String) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var spoken by rememberSaveable { mutableStateOf<String?>(null) }
    DisposableEffect(context, locale) {
        var disposed = false
        lateinit var tts: TextToSpeech
        tts = TextToSpeech(context.applicationContext) { status ->
            Handler(Looper.getMainLooper()).post {
                if (!disposed && status == TextToSpeech.SUCCESS) {
                    val voice = tts.voices?.firstOrNull {
                        it.locale.language == locale.language && !it.isNetworkConnectionRequired
                    }
                    if (voice != null && tts.setVoice(voice) == TextToSpeech.SUCCESS) engine = tts
                }
            }
        }
        onDispose {
            disposed = true
            engine = null
            tts.stop()
            tts.shutdown()
        }
    }
    DisposableEffect(summary, engine) {
        val activeEngine = engine
        onDispose { activeEngine?.stop() }
    }
    val ready = engine
    if (ready != null) {
        TextButton(
            enabled = spoken != summary,
            onClick = {
                if (ready.speak(summary, TextToSpeech.QUEUE_FLUSH, null, "training-result") == TextToSpeech.SUCCESS) {
                    spoken = summary
                }
            },
        ) { Text(stringResource(R.string.coach_training_read)) }
    }
}
