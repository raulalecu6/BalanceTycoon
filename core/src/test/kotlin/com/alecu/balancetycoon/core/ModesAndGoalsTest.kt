package com.alecu.balancetycoon.core

import com.alecu.balancetycoon.core.accounting.EntryBuilder
import com.alecu.balancetycoon.core.accounting.Reports
import com.alecu.balancetycoon.core.calendar.GameDate
import com.alecu.balancetycoon.core.game.Cases
import com.alecu.balancetycoon.core.game.EntryCases
import com.alecu.balancetycoon.core.game.GameEngine
import com.alecu.balancetycoon.core.game.GameMode
import com.alecu.balancetycoon.core.game.Goals
import com.alecu.balancetycoon.core.game.Improvement
import com.alecu.balancetycoon.core.game.PendingCase
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.money.Money
import com.alecu.balancetycoon.core.save.Json
import com.alecu.balancetycoon.core.save.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModesAndGoalsTest {

    private fun injectCash(e: GameEngine, euros: Long) {
        val c = Money.euros(euros)
        e.state.ledger.post(e.date(), L("Ampliación de capital (test)", "Capital increase (test)"), EntryBuilder().debit("572", c).credit("100", c))
    }

    private fun quizCase(e: GameEngine, id: Int, fee: Long = Money.euros(100L)): PendingCase {
        val pc = PendingCase(id, "b_iva_total", e.state.day, fee, 0, listOf(0, 1, 2, 3))
        e.state.cases.add(pc)
        return pc
    }

    @Test
    fun partidaNuevaPreguntaElModo() {
        val e = GameEngine.newGame(2026)
        assertFalse(e.state.modeChosen)
        assertEquals(0, e.state.goalsDone)
        e.setMode(GameMode.SIMPLE)
        assertTrue(e.state.modeChosen)
        assertTrue(e.simple)
    }

    @Test
    fun modoSencilloSinImprevistosNiPerdidasDeReputacion() {
        val e = GameEngine.newGame(2026, seed = 4L)
        e.setMode(GameMode.SIMPLE)
        injectCash(e, 20_000L)
        e.hire("fiscal")
        e.hire("fiscal")
        e.advance(GameEngine.DAY_SECONDS * 150)
        assertTrue("Sin imprevistos en el modo sencillo", e.state.incidents.isEmpty())
        assertTrue("Sin clientes VIP", e.state.cases.none { it.vip })
        e.state.reputation = 3_000
        e.state.cases.clear()
        val pc = quizCase(e, 500)
        val r = e.answerCase(pc.id, 1)!!
        assertFalse(r.correct)
        assertEquals(0L, r.reputationChange)
        assertEquals(3_000L, e.state.reputation)
    }

    @Test
    fun fallarNoRestaConLosPrimerosClientesPeroSiDespues() {
        val e = GameEngine.newGame(2026)
        e.setMode(GameMode.EXPERT)
        e.state.reputation = 10
        val r1 = e.answerCase(quizCase(e, 501).id, 2)!!
        assertEquals("Autónomos: fallar no quita reputación", 0L, r1.reputationChange)
        e.state.reputation = 400
        val r2 = e.answerCase(quizCase(e, 502).id, 2)!!
        assertEquals("Pymes: fallar sí quita reputación", -GameEngine.REP_WRONG, r2.reputationChange)
    }

    @Test
    fun pistasTachanDosOpcionesYCuestanEnElModoExperto() {
        val e = GameEngine.newGame(2026)
        e.setMode(GameMode.EXPERT)
        val pc = quizCase(e, 7, fee = Money.euros(200L))
        assertTrue(e.hintHiddenOptions(pc).isEmpty())
        assertTrue(e.useHint(pc.id))
        assertFalse("Solo una pista por consulta", e.useHint(pc.id))
        val hidden = e.hintHiddenOptions(pc)
        assertEquals(2, hidden.size)
        assertFalse("Nunca se tacha la correcta", 0 in hidden)
        val r = e.answerCase(pc.id, 0)!!
        assertTrue(r.correct)
        assertEquals("Con pista se cobra la mitad en el modo experto", Money.euros(100L), r.fee)

        e.setMode(GameMode.SIMPLE)
        val pc2 = quizCase(e, 8, fee = Money.euros(200L))
        e.useHint(pc2.id)
        assertEquals("En el modo sencillo la pista es gratis", Money.euros(200L), e.answerCase(pc2.id, 0)!!.fee)

        // En un asiento, la pista enseña las cuentas del debe.
        val t = EntryCases.get("eb_caja_banco")
        val entry = PendingCase(9, t.id, e.state.day, Money.euros(50L), 0, t.candidates.indices.toList(), Money.euros(100L))
        e.state.cases.add(entry)
        e.useHint(entry.id)
        val lines = e.entryLines(entry)
        assertEquals(e.hintLines(entry), lines.withIndex().filter { it.value.debit }.map { it.index }.toSet())
    }

    @Test
    fun objetivosGuiadosDeLosPrimerosMinutos() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 5_000L)
        assertEquals("tocar", e.currentGoal()!!.id)
        assertFalse(e.checkGoals())
        assertTrue(e.tapDept("fiscal"))
        e.advance(e.cycleSeconds("fiscal") + 0.1)
        val rep = e.state.reputation
        assertTrue(e.checkGoals())
        assertEquals(1, e.state.goalsDone)
        assertEquals(rep + Goals.all[0].reward, e.state.reputation)
        assertTrue(e.buyLevels("fiscal", 1))
        assertTrue(e.hire("fiscal"))
        assertTrue("Se encadenan los objetivos ya cumplidos", e.checkGoals())
        assertEquals("consulta", e.currentGoal()!!.id)
        assertTrue(e.state.events.any { it.text.es.contains("Objetivo cumplido") })
    }

    @Test
    fun mejorarEnUnPaso() {
        val e = GameEngine.newGame(2026)
        injectCash(e, 50_000L)
        assertEquals("Sin plantilla solo se pueden mejorar los equipos", Improvement.EQUIPMENT, e.nextImprovement("fiscal"))
        e.hire("fiscal")
        val next = e.nextImprovement("fiscal")!!
        val cost = e.improvementCost("fiscal")
        val expected = if (e.trainingCost("fiscal") <= cost) Improvement.TRAINING else Improvement.EQUIPMENT
        assertEquals("Elige la mejora más barata", expected, next)
        assertTrue(e.improve("fiscal"))
        assertTrue(e.dept("fiscal").training + e.dept("fiscal").equipmentTier >= 1)
        assertNull("Sin departamento abierto no hay mejora", e.nextImprovement("laboral"))
    }

    @Test
    fun enElModoSencilloLaJuntaDecideSola() {
        val e = GameEngine.newGame(2026)
        e.setMode(GameMode.SIMPLE)
        val big = Money.euros(200_000L)
        e.state.ledger.post(e.date(), L("Ingreso (test)", "Income (test)"), EntryBuilder().debit("572", big).credit("705", big))
        e.advance(GameEngine.DAY_SECONDS * (GameDate.of(2027, 1, 2).epochDay - e.state.day))
        assertNull(e.state.pendingDistribution)
        assertTrue("Todo el beneficio a reservas", e.state.ledger.natural("113") + e.state.ledger.natural("112") > 0)
        assertEquals(0L, e.state.ledger.natural("526"))
        assertTrue(Reports.balanceSheet(e.state.ledger).balanced)
    }

    @Test
    fun guardadoDelModoYCompatibilidad() {
        val e = GameEngine.newGame(2026, seed = 3L)
        e.setMode(GameMode.SIMPLE)
        e.state.goalsDone = 4
        val pc = quizCase(e, 77)
        e.useHint(pc.id)
        val r = SaveCodec.decode(SaveCodec.encode(e.state))
        assertEquals(GameMode.SIMPLE, r.mode)
        assertTrue(r.modeChosen)
        assertEquals(4, r.goalsDone)
        assertTrue(r.cases.first { it.id == 77 }.hinted)

        @Suppress("UNCHECKED_CAST")
        val m = Json.parse(SaveCodec.encode(e.state)) as MutableMap<String, Any?>
        m["v"] = 4L
        for (k in listOf("mode", "modeChosen", "goalsDone")) m.remove(k)
        val old = SaveCodec.decode(Json.write(m))
        assertEquals("Las partidas anteriores siguen en el modo experto", GameMode.EXPERT, old.mode)
        assertTrue(old.modeChosen)
        assertEquals(Goals.all.size, old.goalsDone)
    }

    @Test
    fun hayConsultasBasicasParaEmpezar() {
        val quiz = Cases.all.filter { it.minTier == 0 }
        val entries = EntryCases.all.filter { it.minTier == 0 }
        assertTrue(quiz.count { it.id.startsWith("b_") } >= 8)
        assertTrue("Los asientos del primer nivel tienen como mucho tres líneas", entries.all { it.lines.size <= 3 })
        assertTrue(entries.count { it.lines.size == 2 } >= 3)
    }

    @Test
    fun cadaLecturaDelEstadoAvisaALaInterfaz() {
        val e = GameEngine.newGame(2026, seed = 7L)
        var reads = 0
        e.onRead = { reads++ }
        e.state.day
        e.cash()
        assertTrue("Leer el estado, directamente o a través del motor, avisa a la interfaz", reads >= 2)
        e.onRead = null
        val before = reads
        e.advance(GameEngine.DAY_SECONDS)
        assertEquals("Sin interfaz conectada no se avisa a nadie", before, reads)
    }
}
