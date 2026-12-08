package com.alecu.balancetycoon.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alecu.balancetycoon.GameViewModel
import com.alecu.balancetycoon.R
import com.alecu.balancetycoon.core.game.Departments
import com.alecu.balancetycoon.core.game.GameEngine
import com.alecu.balancetycoon.core.game.Practice
import com.alecu.balancetycoon.core.game.PracticeModule
import com.alecu.balancetycoon.core.i18n.Lang
import com.alecu.balancetycoon.ui.theme.Palette

/** Modo práctica: repaso de los módulos del ciclo con diplomas que mejoran la gestoría. */
@Composable
fun PracticeScreen(vm: GameViewModel, engine: GameEngine, lang: Lang, tick: Long) {
    val run = vm.practice
    if (run != null) {
        PracticeSession(vm, run, lang)
        return
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "intro") {
            SectionCard {
                PixelText("🎓 " + stringResource(R.string.practice_title), size = 18.sp, color = Palette.Gold)
                Text(stringResource(R.string.practice_intro, Practice.PASS, Practice.SESSION), style = MaterialTheme.typography.bodyMedium, color = Palette.Cream)
                Hint(stringResource(R.string.practice_diplomas, engine.diplomas(), Practice.topics.size), Palette.Mint)
            }
        }
        items(PracticeModule.entries, key = { it.id }) { module ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(module.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PixelText(module.label.get(lang), size = 16.sp, color = Palette.Gold, maxLines = 2)
                        val depts = module.depts.joinToString(if (lang == Lang.ES) " y " else " and ") { Departments.get(it).name.get(lang) }
                        val bonus = Math.round((engine.practiceMultiplier(module.depts.first()) - 1.0) * 100).toInt()
                        Hint(stringResource(R.string.practice_module_bonus, depts, bonus))
                    }
                }
                for (t in Practice.topicsOf(module)) {
                    val best = engine.practiceBest(t.id)
                    val passed = engine.practicePassed(t.id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (passed) "🎓" else t.emoji, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.label.get(lang), fontWeight = FontWeight.SemiBold, color = Palette.Cream)
                            Hint(
                                if (best == 0 && !engine.state.practiceBest.containsKey(t.id)) stringResource(R.string.practice_not_done)
                                else stringResource(R.string.practice_best, best, Practice.SESSION),
                                if (passed) Palette.Mint else Palette.Muted,
                            )
                        }
                        PriceButton(
                            stringResource(if (engine.state.practiceBest.containsKey(t.id)) R.string.practice_retry else R.string.practice_start), null,
                            onClick = { vm.startPractice(t.id) },
                            color = if (passed) Palette.Mint else Palette.Gold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeSession(vm: GameViewModel, run: GameViewModel.PracticeRun, lang: Lang) {
    val topic = Practice.topic(run.topicId) ?: return
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "header") {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(topic.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PixelText(topic.label.get(lang), size = 16.sp, color = Palette.Gold, maxLines = 2)
                        Hint(topic.module.label.get(lang))
                    }
                    PriceButton(stringResource(R.string.practice_exit), null, onClick = { vm.closePractice() }, color = Palette.PanelLight)
                }
                val shown = if (run.finished) run.questions.size else run.index + if (run.chosen != null) 1 else 0
                GameProgressBar(
                    shown / run.questions.size.toFloat(),
                    stringResource(R.string.practice_progress, minOf(run.index + 1, run.questions.size), run.questions.size, run.score),
                    Modifier.fillMaxWidth(),
                    color = Palette.Gold,
                )
            }
        }
        if (run.finished) {
            item(key = "result") {
                val passed = run.score >= Practice.PASS
                SectionCard(containerColor = if (passed) Color(0xFF1F4A36) else Color(0xFF4A2A26)) {
                    PixelText(
                        (if (passed) "✅ " else "📚 ") + stringResource(R.string.practice_score, run.score, run.questions.size),
                        size = 20.sp,
                        color = if (passed) Palette.Mint else Palette.Gold,
                    )
                    Text(
                        stringResource(if (passed) R.string.practice_passed else R.string.practice_failed, Practice.PASS),
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Cream,
                    )
                    if (run.diploma) {
                        val depts = topic.module.depts.joinToString(if (lang == Lang.ES) " y " else " and ") { Departments.get(it).name.get(lang) }
                        Text("🎓 " + stringResource(R.string.practice_diploma, depts), fontWeight = FontWeight.Bold, color = Palette.Gold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PriceButton(stringResource(R.string.practice_retry), null, onClick = { vm.startPractice(run.topicId) }, modifier = Modifier.weight(1f), color = Palette.Gold)
                        PriceButton(stringResource(R.string.practice_back), null, onClick = { vm.closePractice() }, modifier = Modifier.weight(1f))
                    }
                }
            }
            return@LazyColumn
        }
        item(key = "q${run.index}") {
            val q = run.current
            val chosen = run.chosen
            SectionCard {
                Text(q.text.get(lang), style = MaterialTheme.typography.bodyLarge, color = Palette.Cream)
                q.options.forEachIndexed { i, option ->
                    val border = when {
                        chosen == null -> Palette.Mint.copy(alpha = 0.6f)
                        i == q.correct -> Palette.Mint
                        i == chosen -> Palette.Red
                        else -> Palette.Stroke
                    }
                    val mark = when {
                        chosen == null -> ""
                        i == q.correct -> "✓ "
                        i == chosen -> "✗ "
                        else -> ""
                    }
                    OutlinedButton(
                        onClick = { vm.answerPractice(i) },
                        enabled = chosen == null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(2.dp, border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Palette.Cream,
                            disabledContentColor = if (i == q.correct || i == chosen) Palette.Cream else Palette.Muted,
                        ),
                    ) {
                        Text(mark + option.get(lang), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (chosen != null) {
                    val ok = chosen == q.correct
                    PixelText(
                        (if (ok) "✅ " else "❌ ") + stringResource(if (ok) R.string.practice_ok else R.string.practice_wrong),
                        size = 16.sp,
                        color = if (ok) Palette.Mint else Palette.Red,
                    )
                    Text(q.explanation.get(lang), style = MaterialTheme.typography.bodyMedium, color = Palette.Cream)
                    PriceButton(
                        stringResource(if (run.index + 1 < run.questions.size) R.string.practice_next else R.string.practice_finish), null,
                        onClick = { vm.nextPractice() },
                        modifier = Modifier.fillMaxWidth(),
                        color = Palette.Gold,
                    )
                }
            }
        }
    }
}
