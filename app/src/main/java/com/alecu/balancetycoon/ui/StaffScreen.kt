package com.alecu.balancetycoon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alecu.balancetycoon.GameViewModel
import com.alecu.balancetycoon.R
import com.alecu.balancetycoon.core.calendar.GameDate
import com.alecu.balancetycoon.core.format.Fmt
import com.alecu.balancetycoon.core.game.Candidate
import com.alecu.balancetycoon.core.game.Departments
import com.alecu.balancetycoon.core.game.DismissalKind
import com.alecu.balancetycoon.core.game.GameEngine
import com.alecu.balancetycoon.core.game.Staff
import com.alecu.balancetycoon.core.game.Trait
import com.alecu.balancetycoon.core.game.Worker
import com.alecu.balancetycoon.core.i18n.Lang
import com.alecu.balancetycoon.ui.theme.Palette

/** Plantilla: cada trabajador con su nombre, perfil, contrato y vacaciones; contratar, formar y despedir. */
@Composable
fun StaffScreen(vm: GameViewModel, engine: GameEngine, lang: Lang, tick: Long) {
    val open = Departments.all.take(engine.office().floors).filter { engine.dept(it.id).level > 0 }
    var selected by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "summary") {
            SectionCard(stringResource(R.string.staff_title)) {
                AmountRow(stringResource(R.string.staff_payroll), engine.monthlyPayrollCost(), lang, bold = true)
                Hint(stringResource(R.string.staff_summary, engine.workersTotal(), engine.maxWorkers()))
                Hint(stringResource(R.string.staff_note))
                Hint(stringResource(R.string.staff_vacation_rule))
            }
        }
        items(open, key = { it.id }) { def ->
            val d = engine.dept(def.id)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(def.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PixelText(def.name.get(lang), size = 17.sp, color = Palette.Gold)
                        Hint(stringResource(R.string.staff_ref_salary, moneyShort(def.salary, lang)))
                    }
                    PixelText("×" + Fmt.decimal2(engine.staffPower(def.id), lang), size = 15.sp, color = Palette.Mint)
                }
                for (w in d.staff) {
                    WorkerRow(w, engine, lang) { selected = def.id to w.id }
                }
                if (d.workers == 0) Hint(stringResource(R.string.staff_empty))
                if (d.workers < engine.maxWorkers()) {
                    PriceButton(
                        title = stringResource(R.string.staff_hire_choose),
                        price = stringResource(R.string.workers_count, d.workers, engine.maxWorkers()),
                        onClick = {
                            vm.playTap()
                            vm.candidatesFor = def.id
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Hint(stringResource(R.string.staff_full))
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    PixelText(stringResource(R.string.training_title) + " " + starsText(d.training, Departments.MAX_TRAINING), size = 15.sp)
                    Hint(stringResource(R.string.training_effect, d.training * 15))
                }
                when {
                    d.workers == 0 -> Hint(stringResource(R.string.training_need_staff))
                    d.training >= Departments.MAX_TRAINING -> Hint(stringResource(R.string.training_max))
                    d.training >= engine.maxTraining() -> Hint(stringResource(R.string.training_locked))
                    else -> PriceButton(
                        title = stringResource(R.string.training_btn, d.training + 1),
                        price = moneyShort(engine.trainingCost(def.id), lang) + " · " + stringResource(R.string.vat_exempt),
                        onClick = { vm.train(def.id) },
                        enabled = engine.canTrain(def.id),
                        modifier = Modifier.fillMaxWidth(),
                        color = Palette.Gold,
                    )
                }
            }
        }
    }
    vm.candidatesFor?.let { id -> if (engine.dept(id).level > 0) CandidatesDialog(vm, engine, lang, id) { vm.candidatesFor = null } }
    selected?.let { (id, workerId) ->
        val w = engine.dept(id).worker(workerId)
        if (w == null) selected = null else WorkerDialog(vm, engine, lang, id, w) { selected = null }
    }
}

/** Emoji de oficinista con el tono de piel del dibujo de la torre. */
fun workerEmoji(female: Boolean, skin: Int): String {
    val tones = listOf("🏼", "🏽", "🏾", "🏿", "🏻")
    return (if (female) "👩" else "👨") + tones[skin.mod(tones.size)] + "‍💼"
}

/** «2 años y 3 meses» · «5 meses» · «12 días». */
fun durationText(days: Long, lang: Lang): String {
    val years = days / 365
    val months = (days % 365) / 30
    val es = lang == Lang.ES
    fun y(n: Long) = if (es) "$n ${if (n == 1L) "año" else "años"}" else "$n ${if (n == 1L) "year" else "years"}"
    fun m(n: Long) = if (es) "$n ${if (n == 1L) "mes" else "meses"}" else "$n ${if (n == 1L) "month" else "months"}"
    return when {
        years > 0 && months > 0 -> y(years) + (if (es) " y " else " and ") + m(months)
        years > 0 -> y(years)
        months > 0 -> m(months)
        else -> if (es) "$days ${if (days == 1L) "día" else "días"}" else "$days ${if (days == 1L) "day" else "days"}"
    }
}

private fun output(w: Worker, day: Long): Double = w.trait.productivity * (1.0 + w.seniorityBonus(day))

@Composable
private fun TraitChip(trait: Trait, lang: Lang) {
    Text(
        trait.emoji + " " + trait.label.get(lang),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (trait == Trait.JUNIOR) Palette.PanelLight else Palette.Stroke)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = Palette.Gold,
    )
}

@Composable
private fun WorkerRow(w: Worker, engine: GameEngine, lang: Lang, onClick: () -> Unit) {
    val day = engine.state.day
    val away = w.onVacation(day)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (away) Palette.PanelDark else Palette.PanelLight)
            .border(2.dp, Palette.Stroke, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (away) "🏖️" else workerEmoji(w.female, w.skin), fontSize = 24.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(w.name, fontWeight = FontWeight.SemiBold, color = Palette.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TraitChip(w.trait, lang)
                if (w.temporary) Badge(stringResource(R.string.contract_temporary_short), color = Palette.PanelDark)
            }
            Hint(
                when {
                    away -> stringResource(R.string.worker_on_vacation, Fmt.dateShort(GameDate(w.vacationUntil), lang))
                    w.vacationScheduled(day) -> stringResource(R.string.worker_vacation_planned, Fmt.dateShort(GameDate(w.vacationFrom), lang), Fmt.dateShort(GameDate(w.vacationUntil - 1), lang))
                    else -> stringResource(R.string.worker_row_detail, durationText(w.serviceDays(day), lang), w.vacationLeft)
                },
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            PixelText("×" + Fmt.decimal2(if (away) 0.0 else output(w, day), lang), size = 14.sp, color = if (away) Palette.Muted else Palette.Mint)
            Text("›", color = Palette.Muted, fontSize = 20.sp)
        }
    }
}

@Composable
private fun CandidatesDialog(vm: GameViewModel, engine: GameEngine, lang: Lang, deptId: String, onClose: () -> Unit) {
    val def = Departments.get(deptId)
    var temporary by remember { mutableStateOf(false) }
    val pc = engine.hireCashNeeded(deptId)
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Palette.Panel,
        title = { PixelText(stringResource(R.string.candidates_title, def.name.get(lang)), size = 18.sp, color = Palette.Gold, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint(stringResource(R.string.candidates_note))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(stringResource(R.string.contract_permanent), !temporary, Modifier.weight(1f)) { temporary = false }
                    ChoiceChip(stringResource(R.string.contract_temporary), temporary, Modifier.weight(1f)) { temporary = true }
                }
                Hint(stringResource(if (temporary) R.string.contract_temporary_hint else R.string.contract_permanent_hint))
                if (pc > 0) Hint(stringResource(R.string.candidate_pc, moneyShort(pc, lang)), Palette.Gold)
                when {
                    engine.dept(deptId).workers >= engine.maxWorkers() -> Hint(stringResource(R.string.staff_full), Palette.Red)
                    !engine.canHire(deptId) -> Hint(stringResource(R.string.candidates_no_cash), Palette.Red)
                }
                engine.candidates(deptId).forEachIndexed { i, c ->
                    CandidateCard(c, deptId, engine, lang, enabled = engine.canHire(deptId)) {
                        vm.hire(deptId, i, temporary)
                        onClose()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Palette.Gold else Palette.PanelDark)
            .border(2.dp, Palette.Stroke, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        color = if (selected) Palette.Stroke else Palette.Cream,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun CandidateCard(c: Candidate, deptId: String, engine: GameEngine, lang: Lang, enabled: Boolean, onHire: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.PanelDark)
            .border(2.dp, Palette.Stroke, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(workerEmoji(c.female, c.skin), fontSize = 28.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(c.name, fontWeight = FontWeight.Bold, color = Palette.Cream)
                Hint(Staff.title(deptId, c.female).get(lang).replaceFirstChar { it.uppercase() } + " · " + c.studies.get(lang))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TraitChip(c.trait, lang)
            Hint(
                if (c.yearsExperience == 0) stringResource(R.string.candidate_new_graduate)
                else stringResource(R.string.candidate_experience, c.yearsExperience),
            )
        }
        Text(c.trait.description.get(lang), style = MaterialTheme.typography.bodySmall, color = Palette.Cream)
        Hint(stringResource(R.string.candidate_salary, moneyShort(c.salary, lang), moneyShort(engine.employerCost(c.salary), lang)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelText(stringResource(R.string.candidate_output, Fmt.decimal2(c.trait.productivity, lang)), size = 14.sp, color = Palette.Mint, modifier = Modifier.weight(1f))
            PriceButton(stringResource(R.string.hire_this), null, onClick = onHire, enabled = enabled, color = Palette.Gold)
        }
    }
}

@Composable
private fun WorkerDialog(vm: GameViewModel, engine: GameEngine, lang: Lang, deptId: String, w: Worker, onClose: () -> Unit) {
    val day = engine.state.day
    var dismissing by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Palette.Panel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(workerEmoji(w.female, w.skin), fontSize = 30.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    PixelText(w.name, size = 18.sp, color = Palette.Gold, maxLines = 2)
                    Hint(Staff.title(deptId, w.female).get(lang).replaceFirstChar { it.uppercase() } + " · " + Departments.get(deptId).name.get(lang))
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TraitChip(w.trait, lang)
                Text(w.trait.description.get(lang), style = MaterialTheme.typography.bodyMedium, color = Palette.Cream)
                Hint(w.studies.get(lang))
                HorizontalRule()
                InfoLine(stringResource(R.string.worker_hired_on), Fmt.dateShort(GameDate(w.hireDay), lang))
                InfoLine(stringResource(R.string.worker_seniority), durationText(w.serviceDays(day), lang))
                InfoLine(
                    stringResource(R.string.worker_contract),
                    w.contractEnd?.let { stringResource(R.string.worker_contract_temporary, Fmt.dateShort(GameDate(it), lang)) }
                        ?: stringResource(R.string.contract_permanent),
                )
                InfoLine(stringResource(R.string.worker_salary), moneyShort(w.salary, lang) + " · " + stringResource(R.string.worker_cost, moneyShort(engine.employerCost(w.salary), lang)))
                InfoLine(stringResource(R.string.worker_output), "×" + Fmt.decimal2(output(w, day), lang))
                if (w.seniorityBonus(day) > 0) Hint(stringResource(R.string.worker_seniority_bonus, Math.round(w.seniorityBonus(day) * 100).toInt()), Palette.Mint)
                HorizontalRule()
                InfoLine(stringResource(R.string.worker_vacation), stringResource(R.string.worker_vacation_days, w.vacationLeft, w.vacationGranted))
                when {
                    w.onVacation(day) -> Hint(stringResource(R.string.worker_on_vacation, Fmt.dateShort(GameDate(w.vacationUntil), lang)), Palette.Gold)
                    w.vacationScheduled(day) -> Hint(stringResource(R.string.worker_vacation_planned, Fmt.dateShort(GameDate(w.vacationFrom), lang), Fmt.dateShort(GameDate(w.vacationUntil - 1), lang)), Palette.Gold)
                    else -> Unit
                }
                Hint(stringResource(R.string.worker_vacation_hint))
                PriceButton(
                    stringResource(R.string.worker_vacation_btn, minOf(Staff.VACATION_BLOCK, w.vacationLeft)), null,
                    onClick = { vm.sendOnVacation(deptId, w.id) },
                    enabled = engine.canSendOnVacation(deptId, w.id),
                    modifier = Modifier.fillMaxWidth(),
                    color = Palette.Gold,
                )
                PriceButton(
                    stringResource(R.string.worker_dismiss_btn), null,
                    onClick = { dismissing = true },
                    modifier = Modifier.fillMaxWidth(),
                    color = Palette.Red,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
    if (dismissing) {
        DismissDialog(vm, engine, lang, deptId, w, onDone = {
            dismissing = false
            onClose()
        }) { dismissing = false }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Cream, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HorizontalRule() {
    androidx.compose.material3.HorizontalDivider(color = Palette.Stroke)
}

@Composable
private fun DismissDialog(vm: GameViewModel, engine: GameEngine, lang: Lang, deptId: String, w: Worker, onDone: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Palette.Panel,
        title = { PixelText(stringResource(R.string.dismiss_title, w.name), size = 17.sp, color = Palette.Gold, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint(stringResource(R.string.dismiss_service, durationText(w.serviceDays(engine.state.day), lang), moneyShort(Staff.dailySalary(w.salary), lang)))
                for (kind in listOf(DismissalKind.OBJECTIVE, DismissalKind.UNFAIR)) {
                    val q = engine.dismissalQuote(deptId, w.id, kind) ?: continue
                    val allowed = engine.canDismiss(deptId, w.id, kind)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Palette.PanelDark)
                            .border(2.dp, Palette.Stroke, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            stringResource(if (kind == DismissalKind.OBJECTIVE) R.string.dismiss_objective else R.string.dismiss_unfair),
                            fontWeight = FontWeight.Bold, color = Palette.Cream,
                        )
                        Hint(stringResource(if (kind == DismissalKind.OBJECTIVE) R.string.dismiss_objective_rule else R.string.dismiss_unfair_rule))
                        AmountRow(stringResource(R.string.dismiss_severance), q.severance, lang, bold = true)
                        if (q.capped) Hint(stringResource(R.string.dismiss_capped))
                        AmountRow(stringResource(R.string.dismiss_settlement, q.vacationDays), q.vacationPay, lang)
                        if (q.noticePay > 0) AmountRow(stringResource(R.string.dismiss_notice), q.noticePay, lang)
                        if (kind == DismissalKind.OBJECTIVE && !engine.canDismissObjective()) {
                            Hint(stringResource(R.string.dismiss_objective_locked), Palette.Red)
                        }
                        PriceButton(
                            stringResource(R.string.dismiss_confirm), moneyShort(q.total, lang),
                            onClick = {
                                vm.dismiss(deptId, w.id, kind)
                                onDone()
                            },
                            enabled = allowed,
                            modifier = Modifier.fillMaxWidth(),
                            color = Palette.Red,
                        )
                    }
                }
                Hint(stringResource(R.string.dismiss_note))
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
