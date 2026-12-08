package com.alecu.balancetycoon.core.save

import com.alecu.balancetycoon.core.accounting.EntryLine
import com.alecu.balancetycoon.core.accounting.JournalEntry
import com.alecu.balancetycoon.core.calendar.GameDate
import com.alecu.balancetycoon.core.game.Cases
import com.alecu.balancetycoon.core.game.DeptState
import com.alecu.balancetycoon.core.game.Departments
import com.alecu.balancetycoon.core.game.EntryCases
import com.alecu.balancetycoon.core.game.EventKind
import com.alecu.balancetycoon.core.game.Incident
import com.alecu.balancetycoon.core.game.IncidentKind
import com.alecu.balancetycoon.core.game.GameEvent
import com.alecu.balancetycoon.core.game.GameMode
import com.alecu.balancetycoon.core.game.Goals
import com.alecu.balancetycoon.core.game.GameState
import com.alecu.balancetycoon.core.game.Obligation
import com.alecu.balancetycoon.core.game.ObligationKind
import com.alecu.balancetycoon.core.game.PaidBy
import com.alecu.balancetycoon.core.game.PendingCase
import com.alecu.balancetycoon.core.game.PendingDistribution
import com.alecu.balancetycoon.core.game.PendingFlow
import com.alecu.balancetycoon.core.game.Practice
import com.alecu.balancetycoon.core.game.Staff
import com.alecu.balancetycoon.core.game.Trait
import com.alecu.balancetycoon.core.game.Worker
import com.alecu.balancetycoon.core.game.YearSummary
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.tax.CorporateTaxRegime

/** La partida guardada es de una versión anterior incompatible (el prototipo 0.1 de las tiendas). */
class IncompatibleSaveException(message: String) : Exception(message)

/**
 * Convierte la partida en JSON y viceversa. El campo "v" es la versión del formato:
 * si en el futuro cambia, aquí se migrarán las partidas antiguas.
 * La versión 1 era el prototipo de tiendas y no se puede convertir en una gestoría.
 * La versión 3 añade las consultas de asiento, los clientes VIP, los imprevistos y el prestigio;
 * las partidas de la versión 2 se cargan con esos datos vacíos.
 */
object SaveCodec {
    const val FORMAT_VERSION = 5L

    fun encode(s: GameState): String {
        val led = s.ledger
        val m = LinkedHashMap<String, Any?>()
        m["v"] = FORMAT_VERSION
        m["startYear"] = s.startYear.toLong()
        m["company"] = s.companyName
        m["mode"] = s.mode.name
        m["modeChosen"] = s.modeChosen
        m["goalsDone"] = s.goalsDone.toLong()
        m["day"] = s.day
        m["secondsIntoDay"] = s.secondsIntoDay
        m["playSeconds"] = s.playSeconds
        m["ledger"] = mapOf(
            "year" to led.year.toLong(),
            "next" to led.nextNumber.toLong(),
            "posted" to led.totalPosted,
            "totals" to led.allTotals().entries.associate { it.key to listOf(it.value[0], it.value[1]) },
            "recent" to led.recent.map { e ->
                mapOf(
                    "n" to e.number.toLong(), "y" to e.year.toLong(), "d" to e.date.epochDay,
                    "es" to e.concept.es, "en" to e.concept.en,
                    "l" to e.lines.map { listOf(it.account, it.debit, it.credit) },
                )
            },
        )
        m["depts"] = s.depts.values.map { d ->
            mapOf(
                "id" to d.id, "level" to d.level.toLong(), "training" to d.training.toLong(),
                "staff" to d.staff.map { encodeWorker(it) }, "computers" to d.computers.toLong(), "hires" to d.hires.toLong(),
                "equip" to d.equipmentTier.toLong(), "running" to d.running, "progress" to d.progress,
                "eqGross" to d.equipmentGross, "eqDep" to d.equipmentDepreciation,
                "todayRev" to d.todayRevenue, "todayCycles" to d.todayCycles,
                "payroll" to d.payrollAccrued, "lifetime" to d.lifetimeRevenue, "cycles" to d.completedCycles,
            )
        }
        m["flows"] = s.flows.map { listOf(it.dueDay, it.account, it.amount) }
        m["obligations"] = s.obligations.map { o ->
            mapOf(
                "id" to o.id.toLong(), "kind" to o.kind.name, "es" to o.label.es, "en" to o.label.en,
                "acc" to o.account, "amount" to o.amount, "created" to o.createdDay, "due" to o.dueDay,
                "paidDay" to o.paidDay, "paidBy" to o.paidBy?.name, "surcharge" to o.surcharge, "fee" to o.fee,
            )
        }
        m["nextObligationId"] = s.nextObligationId.toLong()
        m["office"] = s.officeIndex.toLong()
        m["fitOut"] = listOf(s.fitOutGross, s.fitOutDepreciation)
        m["software"] = listOf(s.softwareTier.toLong(), s.softwareGross, s.softwareDepreciation)
        m["reputation"] = s.reputation
        m["bestTier"] = s.bestTier.toLong()
        m["cases"] = s.cases.map { c ->
            mapOf(
                "id" to c.id.toLong(), "t" to c.templateId, "day" to c.arrivalDay, "fee" to c.fee, "tier" to c.tier.toLong(),
                "order" to c.order.map { it.toLong() }, "base" to c.base, "vip" to c.vip, "hinted" to c.hinted,
            )
        }
        m["nextCaseId"] = s.nextCaseId.toLong()
        m["nextCaseDay"] = s.nextCaseDay
        m["recentCases"] = s.recentCases.toList()
        m["streak"] = s.streak.toLong()
        m["bestStreak"] = s.bestStreak.toLong()
        m["casesStats"] = listOf(s.casesCorrect.toLong(), s.casesWrong.toLong(), s.casesAuto.toLong(), s.vipLost.toLong())
        m["incidents"] = s.incidents.map {
            mapOf(
                "id" to it.id.toLong(), "kind" to it.kind.name, "dept" to it.dept, "start" to it.startDay, "end" to it.endDay,
                "cost" to it.cost, "reward" to it.reward,
            )
        }
        m["nextIncidentId"] = s.nextIncidentId.toLong()
        m["nextIncidentDay"] = s.nextIncidentDay
        m["experience"] = s.experience.toLong()
        m["prestigeCount"] = s.prestigeCount.toLong()
        m["nextWorkerId"] = s.nextWorkerId.toLong()
        m["seedBase"] = s.seedBase
        m["settlement"] = s.settlementGross
        m["practice"] = s.practiceBest.mapValues { it.value.toLong() }
        m["boostUntil"] = s.boostUntil
        m["rng"] = s.rngState
        m["prevIncn"] = s.prevYearIncn
        m["pendingLosses"] = s.pendingLosses
        m["firstPositiveBaseYear"] = s.firstPositiveBaseYear.toLong()
        m["nonDeductible"] = s.nonDeductible
        m["wh"] = listOf(s.wh111, s.wh115, s.wh123)
        m["pendingDistribution"] = s.pendingDistribution?.let { mapOf("year" to it.year.toLong(), "result" to it.result) }
        m["lastYear"] = s.lastYear?.let {
            mapOf(
                "year" to it.year.toLong(), "revenue" to it.revenue, "net" to it.netResult, "tax" to it.incomeTax,
                "assets" to it.totalAssets, "equity" to it.equity, "regime" to it.regime?.name,
                "base" to it.taxableBase, "offset" to it.lossesOffset,
            )
        }
        m["creditDaySum"] = s.creditDaySum
        m["sales30"] = s.salesLast30.toList()
        m["todaySales"] = s.todaySales
        m["lifetimeSales"] = s.lifetimeSales
        m["ownerWealth"] = s.ownerWealth
        m["events"] = s.events.map { mapOf("seq" to it.seq, "day" to it.day, "es" to it.text.es, "en" to it.text.en, "k" to it.kind.name) }
        m["eventSeq"] = s.eventSeq
        m["savedAt"] = s.lastSavedMillis
        return Json.write(m)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(text: String): GameState {
        val m = Json.parse(text) as Map<String, Any?>
        val version = m.long("v")
        require(version <= FORMAT_VERSION) { "La partida es de una versión más nueva del juego ($version)" }
        if (version < 2) throw IncompatibleSaveException("Partida del prototipo de tiendas (versión $version)")

        val s = GameState(m.int("startYear"))
        s.companyName = m["company"] as String
        // Las partidas anteriores a la 0.5 siguen en el modo experto y no repiten los objetivos guiados.
        s.mode = (m["mode"] as String?)?.let { GameMode.valueOf(it) } ?: GameMode.EXPERT
        s.modeChosen = (m["modeChosen"] as Boolean?) ?: true
        s.goalsDone = m.longOr("goalsDone", Goals.all.size.toLong()).toInt()
        s.day = m.long("day")
        s.secondsIntoDay = m.double("secondsIntoDay")
        s.playSeconds = m.double("playSeconds")

        val led = m["ledger"] as Map<String, Any?>
        s.ledger.year = led.int("year")
        s.ledger.restoreCounters(led.int("next"), led.long("posted"))
        for ((code, v) in led["totals"] as Map<String, Any?>) {
            val pair = v as List<Any?>
            s.ledger.restoreTotals(code, (pair[0] as Number).toLong(), (pair[1] as Number).toLong())
        }
        for (e in led["recent"] as List<Any?>) {
            val em = e as Map<String, Any?>
            val lines = (em["l"] as List<Any?>).map {
                val l = it as List<Any?>
                EntryLine(l[0] as String, (l[1] as Number).toLong(), (l[2] as Number).toLong())
            }
            s.ledger.restoreEntry(JournalEntry(em.int("n"), em.int("y"), GameDate(em.long("d")), L(em["es"] as String, em["en"] as String), lines))
        }

        // Se crean todos los departamentos del catálogo (por si una versión nueva añade alguno) y se rellenan los guardados.
        for (def in Departments.all) s.depts[def.id] = DeptState(def.id)
        for (x in m["depts"] as List<Any?>) {
            val dm = x as Map<String, Any?>
            val d = s.depts[dm["id"] as String] ?: continue
            d.level = dm.int("level")
            val def = Departments.get(d.id)
            val staff = dm["staff"] as List<Any?>?
            if (staff != null) {
                for (w in staff) d.staff.add(decodeWorker(w as Map<String, Any?>))
            } else {
                // Partida de la 0.3: solo había un número de trabajadores; se les pone nombre y perfil cumplidor.
                repeat(dm.int("workers")) { d.staff.add(Staff.legacyWorker(s.nextWorkerId++, d.id, s.day, def.salary)) }
            }
            d.computers = dm.longOr("computers", if (d.level > 0) maxOf(1, d.workers).toLong() else 0L).toInt()
            d.hires = dm.longOr("hires", 0L).toInt()
            d.training = dm.int("training")
            d.equipmentTier = dm.int("equip")
            d.running = dm["running"] as Boolean
            d.progress = dm.double("progress")
            d.equipmentGross = dm.long("eqGross")
            d.equipmentDepreciation = dm.long("eqDep")
            d.todayRevenue = dm.long("todayRev")
            d.todayCycles = dm.long("todayCycles")
            d.payrollAccrued = dm.longOr("payroll", dm.longOr("workerDays", 0L) * def.salary)
            d.lifetimeRevenue = dm.long("lifetime")
            d.completedCycles = dm.long("cycles")
        }
        for (x in m["flows"] as List<Any?>) {
            val f = x as List<Any?>
            s.flows.add(PendingFlow((f[0] as Number).toLong(), f[1] as String, (f[2] as Number).toLong()))
        }
        for (x in m["obligations"] as List<Any?>) {
            val om = x as Map<String, Any?>
            val o = Obligation(
                om.int("id"), ObligationKind.valueOf(om["kind"] as String), L(om["es"] as String, om["en"] as String),
                om["acc"] as String, om.long("amount"), om.long("created"), om.long("due"),
            )
            o.paidDay = (om["paidDay"] as Number?)?.toLong()
            o.paidBy = (om["paidBy"] as String?)?.let { PaidBy.valueOf(it) }
            o.surcharge = om.long("surcharge")
            o.fee = om.long("fee")
            s.obligations.add(o)
        }
        s.nextObligationId = m.int("nextObligationId")
        s.officeIndex = m.int("office")
        val fit = m["fitOut"] as List<Any?>
        s.fitOutGross = (fit[0] as Number).toLong()
        s.fitOutDepreciation = (fit[1] as Number).toLong()
        val sw = m["software"] as List<Any?>
        s.softwareTier = (sw[0] as Number).toInt()
        s.softwareGross = (sw[1] as Number).toLong()
        s.softwareDepreciation = (sw[2] as Number).toLong()
        s.reputation = m.long("reputation")
        s.bestTier = m.int("bestTier")
        for (x in m["cases"] as List<Any?>) {
            val cm = x as Map<String, Any?>
            val id = cm["t"] as String
            val entry = EntryCases.find(id)
            if (Cases.find(id) == null && entry == null) continue // consulta retirada en una versión nueva
            val order = (cm["order"] as List<Any?>).map { (it as Number).toInt() }
            if (entry != null && order.sorted() != entry.candidates.indices.toList()) continue // plantilla cambiada
            val pc = PendingCase(
                cm.int("id"), id, cm.long("day"), cm.long("fee"), cm.int("tier"), order,
                cm.longOr("base", 0L), (cm["vip"] as Boolean?) ?: false,
            )
            pc.hinted = (cm["hinted"] as Boolean?) ?: false
            s.cases.add(pc)
        }
        s.nextCaseId = m.int("nextCaseId")
        s.nextCaseDay = m.long("nextCaseDay")
        for (x in m["recentCases"] as List<Any?>) s.recentCases.addLast(x as String)
        s.streak = m.int("streak")
        s.bestStreak = m.int("bestStreak")
        val cs = m["casesStats"] as List<Any?>
        s.casesCorrect = (cs[0] as Number).toInt()
        s.casesWrong = (cs[1] as Number).toInt()
        s.casesAuto = (cs[2] as Number).toInt()
        s.vipLost = (cs.getOrNull(3) as Number?)?.toInt() ?: 0
        for (x in (m["incidents"] as List<Any?>?).orEmpty()) {
            val im = x as Map<String, Any?>
            val dept = im["dept"] as String?
            if (dept != null && dept !in s.depts) continue
            s.incidents.add(
                Incident(im.int("id"), IncidentKind.valueOf(im["kind"] as String), dept, im.long("start"), im.long("end"), im.long("cost"), im.long("reward")),
            )
        }
        s.nextIncidentId = m.longOr("nextIncidentId", 1L).toInt()
        s.nextIncidentDay = m.longOr("nextIncidentDay", s.day + 25)
        s.experience = m.longOr("experience", 0L).toInt()
        s.prestigeCount = m.longOr("prestigeCount", 0L).toInt()
        s.nextWorkerId = maxOf(s.nextWorkerId, m.longOr("nextWorkerId", 1L).toInt())
        s.seedBase = m.longOr("seedBase", m.long("rng") * 31L + s.startYear)
        s.settlementGross = m.longOr("settlement", 0L)
        (m["practice"] as Map<String, Any?>?)?.forEach { (k, v) -> if (Practice.topic(k) != null) s.practiceBest[k] = (v as Number).toInt() }
        s.boostUntil = m.double("boostUntil")
        s.rngState = m.long("rng")
        s.prevYearIncn = m.long("prevIncn")
        s.pendingLosses = m.long("pendingLosses")
        s.firstPositiveBaseYear = m.int("firstPositiveBaseYear")
        s.nonDeductible = m.long("nonDeductible")
        val wh = m["wh"] as List<Any?>
        s.wh111 = (wh[0] as Number).toLong()
        s.wh115 = (wh[1] as Number).toLong()
        s.wh123 = (wh[2] as Number).toLong()
        s.pendingDistribution = (m["pendingDistribution"] as Map<String, Any?>?)?.let { PendingDistribution(it.int("year"), it.long("result")) }
        s.lastYear = (m["lastYear"] as Map<String, Any?>?)?.let {
            YearSummary(
                it.int("year"), it.long("revenue"), it.long("net"), it.long("tax"), it.long("assets"), it.long("equity"),
                (it["regime"] as String?)?.let { r -> CorporateTaxRegime.valueOf(r) }, it.long("base"), it.long("offset"),
            )
        }
        s.creditDaySum = m.long("creditDaySum")
        val sales30 = m["sales30"] as List<Any?>
        for (i in 0 until minOf(30, sales30.size)) s.salesLast30[i] = (sales30[i] as Number).toLong()
        s.todaySales = m.long("todaySales")
        s.lifetimeSales = m.long("lifetimeSales")
        s.ownerWealth = m.long("ownerWealth")
        for (x in m["events"] as List<Any?>) {
            val em = x as Map<String, Any?>
            s.events.addLast(GameEvent(em.long("seq"), em.long("day"), L(em["es"] as String, em["en"] as String), EventKind.valueOf(em["k"] as String)))
        }
        s.eventSeq = m.long("eventSeq")
        s.lastSavedMillis = m.long("savedAt")
        return s
    }

    private fun encodeWorker(w: Worker): Map<String, Any?> = mapOf(
        "id" to w.id.toLong(), "first" to w.firstName, "last" to w.lastName, "f" to w.female,
        "skin" to w.skin.toLong(), "hair" to w.hair.toLong(), "trait" to w.trait.id, "salary" to w.salary,
        "hired" to w.hireDay, "end" to w.contractEnd, "stEs" to w.studies.es, "stEn" to w.studies.en,
        "vac" to listOf(w.vacationGranted.toLong(), w.vacationLeft.toLong(), w.vacationFrom, w.vacationUntil),
    )

    private fun decodeWorker(m: Map<String, Any?>): Worker {
        val w = Worker(
            id = m.int("id"),
            firstName = m["first"] as String,
            lastName = m["last"] as String,
            female = m["f"] as Boolean,
            skin = m.int("skin"),
            hair = m.int("hair"),
            trait = Trait.byId(m["trait"] as String),
            salary = m.long("salary"),
            hireDay = m.long("hired"),
            contractEnd = (m["end"] as Number?)?.toLong(),
            studies = L(m["stEs"] as String, m["stEn"] as String),
        )
        val v = m["vac"] as List<Any?>
        w.vacationGranted = (v[0] as Number).toInt()
        w.vacationLeft = (v[1] as Number).toInt()
        w.vacationFrom = (v[2] as Number).toLong()
        w.vacationUntil = (v[3] as Number).toLong()
        return w
    }

    private fun Map<String, Any?>.long(key: String): Long = (this[key] as Number).toLong()
    private fun Map<String, Any?>.longOr(key: String, default: Long): Long = (this[key] as Number?)?.toLong() ?: default
    private fun Map<String, Any?>.int(key: String): Int = (this[key] as Number).toInt()
    private fun Map<String, Any?>.double(key: String): Double = (this[key] as Number).toDouble()
}
