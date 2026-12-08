package com.alecu.balancetycoon.core

import com.alecu.balancetycoon.core.accounting.EntryBuilder
import com.alecu.balancetycoon.core.accounting.Reports
import com.alecu.balancetycoon.core.calendar.GameDate
import com.alecu.balancetycoon.core.game.Departments
import com.alecu.balancetycoon.core.game.DismissalKind
import com.alecu.balancetycoon.core.game.GameEngine
import com.alecu.balancetycoon.core.game.PendingCase
import com.alecu.balancetycoon.core.game.Practice
import com.alecu.balancetycoon.core.game.Staff
import com.alecu.balancetycoon.core.game.Trait
import com.alecu.balancetycoon.core.game.Worker
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.i18n.Lang
import com.alecu.balancetycoon.core.money.Money
import com.alecu.balancetycoon.core.save.Json
import com.alecu.balancetycoon.core.save.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StaffAndPracticeTest {

    private fun injectCash(e: GameEngine, euros: Long) {
        val c = Money.euros(euros)
        e.state.ledger.post(e.date(), L("Ampliación de capital (test)", "Capital increase (test)"), EntryBuilder().debit("572", c).credit("100", c))
    }

    private fun assertBooksBalance(e: GameEngine, where: String) {
        val bs = Reports.balanceSheet(e.state.ledger)
        assertTrue("El balance no cuadra ($where)", bs.balanced)
        assertTrue("Banco negativo ($where)", e.cash() >= 0)
    }

    /** Mete un trabajador con un perfil concreto, contratado [daysAgo] días antes. */
    private fun addWorker(e: GameEngine, dept: String, trait: Trait, salary: Long = Departments.get(dept).salary, daysAgo: Long = 0): Worker {
        val w = Worker(e.state.nextWorkerId++, "Prueba", "Test", true, 0, 0, trait, salary, e.state.day - daysAgo, null, L("x", "x"))
        w.vacationGranted = Staff.proratedVacation(e.state.day)
        w.vacationLeft = w.vacationGranted
        e.dept(dept).staff.add(w)
        e.dept(dept).computers = maxOf(e.dept(dept).computers, e.dept(dept).workers)
        return w
    }

    @Test
    fun candidatosConNombrePerfilYSueldo() {
        val e = GameEngine.newGame(2026, seed = 11L)
        injectCash(e, 20_000L)
        val c1 = e.candidates("fiscal")
        assertEquals(Staff.CANDIDATES, c1.size)
        assertEquals("Los currículos no cambian hasta contratar o cambiar de mes", c1.map { it.name }, e.candidates("fiscal").map { it.name })
        for (c in c1) {
            assertEquals(Staff.roundTo10(Money.times(Departments.get("fiscal").salary, c.trait.salaryFactor)), c.salary)
            assertTrue(c.name.isNotBlank())
        }
        assertTrue(e.hire("fiscal", 1, temporary = false))
        val w = e.dept("fiscal").staff.single()
        assertEquals(c1[1].name, w.name)
        assertEquals(c1[1].trait, w.trait)
        assertEquals(c1[1].salary, w.salary)
        assertEquals("Contratado el 1 de enero: 30 días de vacaciones", 30, w.vacationGranted)
        assertNotEquals("Tras contratar llegan currículos nuevos", c1.map { it.name }, e.candidates("fiscal").map { it.name })
        assertTrue(e.state.events.last().text.es.contains(w.name))
    }

    @Test
    fun vacacionesDelJugadorYAutomaticas() {
        val e = GameEngine.newGame(2026, seed = 3L)
        injectCash(e, 50_000L)
        val a = addWorker(e, "fiscal", Trait.STEADY)
        val b = addWorker(e, "fiscal", Trait.FAST)
        assertEquals(2.2, e.staffPower("fiscal"), 1e-9)

        assertTrue(e.sendOnVacation("fiscal", a.id))
        assertEquals(15, a.vacationLeft)
        assertTrue(a.onVacation(e.state.day))
        assertEquals("Solo rinde quien está trabajando", 1.2, e.staffPower("fiscal"), 1e-9)
        assertFalse("No se pueden encadenar dos bloques", e.sendOnVacation("fiscal", a.id))

        // El 1 de agosto se reparten 15 días a quien los tenga pendientes.
        e.advance(GameEngine.DAY_SECONDS * (GameDate.of(2026, 8, 2).epochDay - e.state.day))
        assertEquals(0, a.vacationLeft)
        assertEquals(15, b.vacationLeft)
        // El 1 de diciembre se programan los días que queden.
        e.advance(GameEngine.DAY_SECONDS * (GameDate.of(2026, 12, 2).epochDay - e.state.day))
        assertEquals(0, b.vacationLeft)
        assertTrue(b.onVacation(e.state.day))
        // Año nuevo: 30 días otra vez.
        e.advance(GameEngine.DAY_SECONDS * (GameDate.of(2027, 1, 2).epochDay - e.state.day))
        assertEquals(30, a.vacationLeft)
        assertBooksBalance(e, "vacaciones")
    }

    @Test
    fun indemnizacionesSegunElEstatuto() {
        val e = GameEngine.newGame(2026)
        val w = addWorker(e, "fiscal", Trait.STEADY, salary = Money.euros(1_500L), daysAgo = 730)
        val daily = Money.euros(1_500L) * 12 / 365
        val unfair = Staff.quote(w, DismissalKind.UNFAIR, e.state.day)
        assertEquals(daily, unfair.dailySalary)
        assertEquals("33 días por año durante dos años", Money.times(daily, 66.0), unfair.severance)
        val objective = Staff.quote(w, DismissalKind.OBJECTIVE, e.state.day)
        assertEquals("20 días por año durante dos años", Money.times(daily, 40.0), objective.severance)
        assertEquals("15 días de preaviso", daily * 15, objective.noticePay)
        assertEquals(0L, unfair.noticePay)
        // Tope: 12 mensualidades en el objetivo.
        val old = addWorker(e, "fiscal", Trait.STEADY, salary = Money.euros(1_500L), daysAgo = 365L * 30)
        val capped = Staff.quote(old, DismissalKind.OBJECTIVE, e.state.day)
        assertTrue(capped.capped)
        assertEquals(Money.euros(1_500L) * 12, capped.severance)
    }

    @Test
    fun despidoImprocedenteSeContabiliza() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 50_000L)
        assertTrue(e.hire("fiscal", 0, temporary = false))
        e.advance(GameEngine.DAY_SECONDS * 100)
        val w = e.dept("fiscal").staff.single()
        val q = e.dismissalQuote("fiscal", w.id, DismissalKind.UNFAIR)!!
        assertTrue(q.severance > 0)
        assertTrue("Ha generado vacaciones que no ha disfrutado", q.vacationDays > 0)
        assertTrue(e.dismiss("fiscal", w.id, DismissalKind.UNFAIR))
        assertEquals(0, e.dept("fiscal").workers)
        assertEquals(q.severance, e.state.ledger.natural("641"))
        assertEquals(q.settlementGross, e.state.settlementGross)
        assertEquals("El ordenador se queda en su puesto", 1, e.dept("fiscal").computers)
        assertEquals("Recontratar no compra otro ordenador", 0L, e.hireCashNeeded("fiscal"))
        val before = e.state.ledger.natural("640")
        e.advance(GameEngine.DAY_SECONDS * 31)
        assertTrue("El finiquito va con la nómina", e.state.ledger.natural("640") - before >= q.settlementGross)
        assertEquals(0L, e.state.settlementGross)
        assertBooksBalance(e, "despido")
    }

    @Test
    fun despidoObjetivoSoloConPerdidas() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 50_000L)
        val w = addWorker(e, "fiscal", Trait.STEADY)
        // Al empezar hay pérdidas (gastos de apertura sin apenas ingresos): hay causa económica.
        assertTrue(Reports.pyg(e.state.ledger).netResult < 0)
        assertTrue(e.canDismiss("fiscal", w.id, DismissalKind.OBJECTIVE))
        // Con beneficios, no.
        val big = Money.euros(1_000_000L)
        e.state.ledger.post(e.date(), L("Ingreso (test)", "Income (test)"), EntryBuilder().debit("572", big).credit("705", big))
        assertFalse(e.canDismissObjective())
        assertFalse(e.canDismiss("fiscal", w.id, DismissalKind.OBJECTIVE))
        assertTrue(e.canDismiss("fiscal", w.id, DismissalKind.UNFAIR))
    }

    @Test
    fun contratoTemporalTerminaSoloConDoceDiasPorAnio() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 50_000L)
        assertTrue(e.hire("fiscal", 0, temporary = true))
        val w = e.dept("fiscal").staff.single()
        assertEquals(e.state.day + Staff.TEMPORARY_DAYS, w.contractEnd)
        e.advance(GameEngine.DAY_SECONDS * (Staff.TEMPORARY_DAYS + 2))
        assertTrue(e.dept("fiscal").staff.none { it.id == w.id })
        val expected = Money.times(Staff.dailySalary(w.salary), 12 * (Staff.TEMPORARY_DAYS + 1) / 365.0)
        assertEquals(expected, e.state.ledger.natural("641"))
        assertBooksBalance(e, "temporal")
    }

    @Test
    fun juniorCreceYAntiguedad() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 50_000L)
        val w = addWorker(e, "fiscal", Trait.JUNIOR, salary = Money.times(Departments.get("fiscal").salary, 0.8))
        assertEquals(0.75, w.productivity(e.state.day), 1e-9)
        e.advance(GameEngine.DAY_SECONDS * 366)
        assertEquals(Trait.STEADY, w.trait)
        assertEquals(Departments.get("fiscal").salary, w.salary)
        assertEquals("+4 % por un año de antigüedad", 1.04, w.productivity(GameDate.of(2027, 3, 1).epochDay), 1e-9)
        assertEquals(Staff.SENIORITY_CAP, w.seniorityBonus(e.state.day + 365L * 20), 1e-9)
    }

    @Test
    fun perfilesQueCambianLasConsultas() {
        val e = GameEngine.newGame(2026)
        assertEquals(GameEngine.VIP_DAYS, e.vipDays("fiscal"))
        addWorker(e, "fiscal", Trait.PEOPLE)
        assertEquals(GameEngine.VIP_DAYS + 2, e.vipDays("fiscal"))
        addWorker(e, "fiscal", Trait.METICULOUS)
        e.state.nextIncidentDay = Long.MAX_VALUE
        e.state.nextCaseDay = Long.MAX_VALUE
        e.state.cases.clear()
        val fee = Money.euros(1_000L)
        e.state.cases.add(PendingCase(900, "f_reparacion", e.state.day, fee, 0, listOf(0, 1, 2, 3)))
        val before = e.state.ledger.natural("705")
        e.advance(GameEngine.DAY_SECONDS * (GameEngine.CASE_AUTO_DAYS + 1))
        assertTrue(e.state.cases.isEmpty())
        val billed = e.state.ledger.natural("705") - before
        assertTrue("Con alguien meticuloso, la consulta se cobra al 75 % ($billed)", billed >= fee * 3 / 4)
    }

    @Test
    fun sesionesDePracticaBienFormadas() {
        val r = Random(2026)
        for (t in Practice.topics) {
            assertTrue("${t.id}: hace falta material para una sesión", t.fixed.size >= Practice.SESSION || t.generators.isNotEmpty())
            repeat(25) {
                val s = Practice.session(t.id, r)
                assertEquals(Practice.SESSION, s.size)
                for (q in s) {
                    assertEquals("${t.id}: ${q.text.es}", 4, q.options.size)
                    assertTrue(q.correct in 0..3)
                    for (lang in Lang.entries) {
                        val texts = q.options.map { it.get(lang) }
                        assertEquals("${t.id}: opciones repetidas en ${q.text.get(lang)} → $texts", 4, texts.toSet().size)
                        assertTrue(q.explanation.get(lang).isNotBlank())
                        assertFalse("${t.id}: número mal formateado en ${q.text.get(lang)}", q.text.get(lang).contains("NaN") || q.text.get(lang).contains("Infinity"))
                    }
                }
            }
        }
        // Cada generador, muchas veces y con semillas distintas.
        for (t in Practice.topics) for (g in t.generators) repeat(300) { i ->
            val q = g(Random(i * 31L + 7))
            assertEquals("${t.id}: ${q.text.es} → ${q.options.map { it.es }}", 4, q.options.map { it.es }.toSet().size)
            assertEquals("${t.id}: ${q.text.en} → ${q.options.map { it.en }}", 4, q.options.map { it.en }.toSet().size)
        }
    }

    @Test
    fun diplomasDelModoPractica() {
        val e = GameEngine.newGame(2026)
        assertEquals(1.0, e.practiceMultiplier("contable"), 1e-9)
        assertFalse(e.recordPractice("cyf_iva", 5))
        assertEquals(5, e.practiceBest("cyf_iva"))
        assertTrue("Primer aprobado: diploma", e.recordPractice("cyf_iva", 7))
        assertFalse("El diploma solo se da una vez", e.recordPractice("cyf_iva", 8))
        assertEquals(8, e.practiceBest("cyf_iva"))
        assertEquals(1.05, e.practiceMultiplier("contable"), 1e-9)
        assertEquals(1.05, e.practiceMultiplier("fiscal"), 1e-9)
        assertEquals(1.0, e.practiceMultiplier("laboral"), 1e-9)
        assertTrue(e.recordPractice("grh_nomina", 6))
        assertEquals(1.05, e.practiceMultiplier("laboral"), 1e-9)
        assertEquals(2, e.diplomas())
        // Los diplomas sobreviven al traspaso de la gestoría.
        e.state.officeIndex = 2
        e.state.lifetimeSales = Money.euros(5_000_000L)
        val next = e.prestige("Nueva, S.L.")!!
        assertEquals(2, next.diplomas())
        assertEquals(1.05, next.practiceMultiplier("laboral"), 1e-9)
    }

    @Test
    fun guardadoDeLaPlantillaYDeLaPractica() {
        val e = GameEngine.newGame(2026, seed = 5L)
        injectCash(e, 50_000L)
        assertTrue(e.hire("fiscal", 2, temporary = true))
        val w = e.dept("fiscal").staff.single()
        e.sendOnVacation("fiscal", w.id)
        e.recordPractice("doc_cuentas", 7)
        e.advance(GameEngine.DAY_SECONDS * 3)
        val restored = SaveCodec.decode(SaveCodec.encode(e.state))
        val r = restored.depts.getValue("fiscal").staff.single()
        assertEquals(w.name, r.name)
        assertEquals(w.trait, r.trait)
        assertEquals(w.salary, r.salary)
        assertEquals(w.contractEnd, r.contractEnd)
        assertEquals(w.vacationLeft, r.vacationLeft)
        assertEquals(w.vacationUntil, r.vacationUntil)
        assertEquals(w.studies, r.studies)
        assertEquals(7, restored.practiceBest["doc_cuentas"])
        assertEquals(e.state.seedBase, restored.seedBase)
        assertEquals(e.dept("fiscal").payrollAccrued, restored.depts.getValue("fiscal").payrollAccrued)
    }

    @Test
    fun partidaDeLaVersion3ConTrabajadoresSinNombre() {
        val e = GameEngine.newGame(2026, seed = 9L)
        injectCash(e, 50_000L)
        e.hire("fiscal")
        e.hire("fiscal")
        e.advance(GameEngine.DAY_SECONDS * 4)
        @Suppress("UNCHECKED_CAST")
        val m = Json.parse(SaveCodec.encode(e.state)) as MutableMap<String, Any?>
        m["v"] = 3L
        for (k in listOf("nextWorkerId", "seedBase", "settlement", "practice")) m.remove(k)
        @Suppress("UNCHECKED_CAST")
        val depts = (m["depts"] as List<Any?>).map { (it as Map<String, Any?>).toMutableMap() }
        for (d in depts) {
            val n = (d.remove("staff") as List<*>).size
            d["workers"] = n.toLong()
            d.remove("computers")
            d.remove("hires")
            d["workerDays"] = 4L * n
            d.remove("payroll")
        }
        m["depts"] = depts
        val restored = SaveCodec.decode(Json.write(m))
        val staff = restored.depts.getValue("fiscal").staff
        assertEquals(2, staff.size)
        assertTrue(staff.all { it.trait == Trait.STEADY && it.firstName.isNotBlank() })
        assertEquals(2, staff.map { it.id }.toSet().size)
        assertEquals(2, restored.depts.getValue("fiscal").computers)
        assertEquals(4L * 2 * Departments.get("fiscal").salary, restored.depts.getValue("fiscal").payrollAccrued)
        assertTrue(restored.nextWorkerId > staff.maxOf { it.id })
    }
}
