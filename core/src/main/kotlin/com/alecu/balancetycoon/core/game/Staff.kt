package com.alecu.balancetycoon.core.game

import com.alecu.balancetycoon.core.calendar.GameDate
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.money.Money
import kotlin.math.min
import kotlin.random.Random

/** Perfil de un trabajador: cambia cuánto rinde, cuánto cobra y, en algunos casos, cómo trata a los clientes. */
enum class Trait(
    val id: String,
    val emoji: String,
    val label: L,
    val description: L,
    /** Rendimiento frente a un trabajador cumplidor (1,0). */
    val productivity: Double,
    /** Sueldo frente al de referencia del puesto. */
    val salaryFactor: Double,
) {
    STEADY(
        "cumplidor", "🙂", L("Cumplidor/a", "Reliable"),
        L("Hace su trabajo sin sorpresas.", "Does the job, no surprises."),
        1.0, 1.0,
    ),
    FAST(
        "agil", "⚡", L("Ágil", "Quick"),
        L("Tramita un 20% más rápido, pero pide algo más de sueldo.", "Works 20% faster, but asks for a higher salary."),
        1.2, 1.1,
    ),
    VETERAN(
        "veterano", "🎖️", L("Veterano/a", "Veteran"),
        L("Mucha experiencia: rinde un 35% más, aunque es caro.", "Lots of experience: 35% more output, but expensive."),
        1.35, 1.4,
    ),
    JUNIOR(
        "junior", "🌱", L("Junior", "Junior"),
        L("Recién titulado: rinde menos y cobra menos. Al año deja de ser junior.", "Just graduated: lower output and pay. Stops being junior after a year."),
        0.75, 0.8,
    ),
    METICULOUS(
        "meticuloso", "🔍", L("Meticuloso/a", "Meticulous"),
        L("Las consultas que resuelve su equipo se cobran al 75% (no al 50%) y dan +1 de reputación.", "Cases solved by the team are billed at 75% (not 50%) and give +1 reputation."),
        1.0, 1.05,
    ),
    PEOPLE(
        "trato", "🤝", L("Don de gentes", "People person"),
        L("Los clientes VIP de su departamento esperan 2 días más.", "VIP clients of the department wait 2 more days."),
        1.0, 1.05,
    );

    companion object {
        fun byId(id: String): Trait = entries.firstOrNull { it.id == id } ?: STEADY
    }
}

/** Trabajador de la gestoría. Las fechas son días de época. */
class Worker(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val female: Boolean,
    val skin: Int,
    val hair: Int,
    var trait: Trait,
    /** Sueldo bruto mensual con las pagas extra prorrateadas (12 pagos al año). */
    var salary: Long,
    val hireDay: Long,
    /** Último día del contrato temporal (null = indefinido). */
    val contractEnd: Long?,
    val studies: L,
) {
    /** Días de vacaciones concedidos este año y los que quedan por disfrutar o programar. */
    var vacationGranted: Int = 0
    var vacationLeft: Int = 0
    /** Vacaciones programadas: del día [vacationFrom] (incluido) al [vacationUntil] (excluido). */
    var vacationFrom: Long = 0
    var vacationUntil: Long = 0

    val name: String get() = "$firstName $lastName"
    val temporary: Boolean get() = contractEnd != null

    fun onVacation(day: Long): Boolean = day in vacationFrom until vacationUntil
    fun vacationScheduled(day: Long): Boolean = vacationUntil > day

    fun serviceDays(day: Long): Long = (day - hireDay).coerceAtLeast(0)

    /** Plus de antigüedad en la gestoría: +4% por año completo, hasta +20%. */
    fun seniorityBonus(day: Long): Double = min(Staff.SENIORITY_CAP, (serviceDays(day) / 365) * Staff.SENIORITY_STEP)

    /** Rendimiento de hoy (0 si está de vacaciones). */
    fun productivity(day: Long): Double = if (onVacation(day)) 0.0 else trait.productivity * (1.0 + seniorityBonus(day))
}

/** Currículo de una persona que se presenta a un puesto. */
class Candidate(
    val firstName: String,
    val lastName: String,
    val female: Boolean,
    val skin: Int,
    val hair: Int,
    val trait: Trait,
    val salary: Long,
    val yearsExperience: Int,
    val studies: L,
) {
    val name: String get() = "$firstName $lastName"
}

enum class DismissalKind(
    /** Días de salario por año de servicio. */
    val daysPerYear: Int,
    /** Tope de la indemnización en mensualidades (0 = sin tope en el juego). */
    val capMonths: Int,
    /** Días de preaviso que se pagan si no se avisa con antelación. */
    val noticeDays: Int,
) {
    /** Despido objetivo por causas económicas, técnicas, organizativas o de producción (arts. 52 y 53 ET). */
    OBJECTIVE(20, 12, 15),

    /** Despido improcedente reconocido por la empresa (art. 56 ET). */
    UNFAIR(33, 24, 0),

    /** Fin de un contrato temporal (art. 49.1.c ET). */
    TEMPORARY_END(12, 0, 0),
}

/** Lo que cuesta que un trabajador se vaya: indemnización y finiquito. */
class DismissalQuote(
    val kind: DismissalKind,
    val serviceDays: Long,
    val dailySalary: Long,
    /** Indemnización: exenta de IRPF y sin cotizar en la cuantía legal (641). */
    val severance: Long,
    val capped: Boolean,
    /** Vacaciones generadas y no disfrutadas: se pagan en el finiquito como salario (640). */
    val vacationDays: Int,
    val vacationPay: Long,
    /** Preaviso no concedido: también se paga como salario (640). */
    val noticePay: Long,
) {
    val settlementGross: Long get() = vacationPay + noticePay
    val total: Long get() = severance + settlementGross
}

/** Nombres, estudios y reglas de la plantilla. */
object Staff {
    const val VACATION_DAYS = 30
    const val VACATION_BLOCK = 15
    const val TEMPORARY_DAYS = 182L
    const val JUNIOR_DAYS = 365L
    const val SENIORITY_STEP = 0.04
    const val SENIORITY_CAP = 0.20
    const val CANDIDATES = 3

    private val FEMALE = listOf(
        "Lucía", "María", "Carmen", "Laura", "Marta", "Ana", "Paula", "Sara", "Elena", "Cristina", "Irene", "Alba",
        "Raquel", "Noelia", "Rocío", "Beatriz", "Silvia", "Patricia", "Sonia", "Nuria", "Ioana", "Andreea", "Fátima", "Valentina",
    )
    private val MALE = listOf(
        "Javier", "Antonio", "Manuel", "José", "David", "Daniel", "Carlos", "Pablo", "Sergio", "Alejandro", "Álvaro", "Jesús",
        "Miguel", "Rubén", "Adrián", "Iván", "Francisco", "Alberto", "Jorge", "Andrei", "Mihai", "Youssef", "Mateo", "Hugo",
    )
    private val SURNAMES = listOf(
        "García", "Martínez", "López", "Sánchez", "Fernández", "Gómez", "Moreno", "Jiménez", "Díaz", "Romero", "Navarro",
        "Torres", "Ruiz", "Serrano", "Molina", "Ortega", "Delgado", "Castro", "Lozano", "Cano", "Cuesta", "Lara", "Peinado",
        "Olmedo", "Mata", "Carretero", "Lucas", "Ortiz", "Cepeda", "Popescu", "Ionescu", "El Amrani", "Herrera", "Rubio",
    )

    private val STUDIES: Map<String, List<L>> = mapOf(
        "fiscal" to listOf(
            L("Grado en ADE", "Business degree"),
            L("Ciclo de Administración y Finanzas", "Vocational diploma in Administration and Finance"),
            L("Máster en Asesoría Fiscal", "Master's in Tax Advisory"),
        ),
        "laboral" to listOf(
            L("Grado en Relaciones Laborales", "Degree in Labour Relations"),
            L("Ciclo de Administración y Finanzas", "Vocational diploma in Administration and Finance"),
            L("Máster en Recursos Humanos", "Master's in Human Resources"),
        ),
        "contable" to listOf(
            L("Grado en ADE", "Business degree"),
            L("Ciclo de Administración y Finanzas", "Vocational diploma in Administration and Finance"),
            L("Grado en Economía", "Economics degree"),
        ),
        "mercantil" to listOf(
            L("Grado en Derecho", "Law degree"),
            L("Máster de Acceso a la Abogacía", "Master's for the Bar"),
            L("Doble grado en Derecho y ADE", "Double degree in Law and Business"),
        ),
        "consultoria" to listOf(
            L("Grado en ADE", "Business degree"),
            L("Grado en Economía", "Economics degree"),
            L("MBA", "MBA"),
        ),
        "patrimonios" to listOf(
            L("Grado en Finanzas y Contabilidad", "Degree in Finance and Accounting"),
            L("Certificación de asesor financiero (EFA)", "Financial adviser certification (EFA)"),
            L("Grado en Economía", "Economics degree"),
        ),
    )

    /** Puesto con el género gramatical de la persona (en inglés no cambia). */
    fun title(deptId: String, female: Boolean): L = when (deptId) {
        "fiscal" -> L(if (female) "técnica fiscal" else "técnico fiscal", "tax clerk")
        "laboral" -> L(if (female) "graduada social" else "graduado social", "payroll specialist")
        "contable" -> L("contable", "accountant")
        "mercantil" -> L(if (female) "abogada mercantilista" else "abogado mercantilista", "corporate lawyer")
        "consultoria" -> L(if (female) "consultora" else "consultor", "consultant")
        else -> L(if (female) "asesora patrimonial" else "asesor patrimonial", "wealth adviser")
    }

    /** Probabilidad de cada perfil entre los candidatos (sobre 100). */
    private val TRAIT_WEIGHTS = listOf(
        Trait.STEADY to 26, Trait.FAST to 20, Trait.JUNIOR to 20, Trait.METICULOUS to 12, Trait.PEOPLE to 12, Trait.VETERAN to 10,
    )

    /** Candidatos del mes para un departamento. Son siempre los mismos hasta que cambia el mes o se contrata a alguien. */
    fun candidates(seedBase: Long, deptId: String, monthIndex: Int, round: Int, baseSalary: Long): List<Candidate> {
        val rnd = Random(seedBase xor (deptId.hashCode().toLong() shl 20) xor (monthIndex.toLong() * 7919L) xor (round.toLong() * 104_729L))
        val used = mutableSetOf<String>()
        return List(CANDIDATES) {
            var c: Candidate
            do {
                c = randomCandidate(rnd, deptId, baseSalary)
            } while (!used.add(c.firstName))
            c
        }
    }

    private fun randomCandidate(rnd: Random, deptId: String, baseSalary: Long): Candidate {
        val female = rnd.nextBoolean()
        val first = (if (female) FEMALE else MALE)[rnd.nextInt(if (female) FEMALE.size else MALE.size)]
        val last = SURNAMES[rnd.nextInt(SURNAMES.size)]
        var roll = rnd.nextInt(100)
        var trait = Trait.STEADY
        for ((t, w) in TRAIT_WEIGHTS) {
            if (roll < w) { trait = t; break }
            roll -= w
        }
        val years = when (trait) {
            Trait.JUNIOR -> 0
            Trait.VETERAN -> 12 + rnd.nextInt(14)
            Trait.FAST -> 1 + rnd.nextInt(5)
            else -> 2 + rnd.nextInt(7)
        }
        val studies = STUDIES[deptId] ?: STUDIES.getValue("contable")
        return Candidate(
            firstName = first,
            lastName = last,
            female = female,
            skin = rnd.nextInt(5),
            hair = rnd.nextInt(6),
            trait = trait,
            salary = roundTo10(Money.times(baseSalary, trait.salaryFactor)),
            yearsExperience = years,
            studies = studies[rnd.nextInt(studies.size)],
        )
    }

    /** Trabajador de una partida de la versión 0.3, que solo guardaba cuántos había: nombre al azar y perfil cumplidor. */
    fun legacyWorker(id: Int, deptId: String, day: Long, baseSalary: Long): Worker {
        val rnd = Random(id * 7_919L + deptId.hashCode())
        val c = randomCandidate(rnd, deptId, baseSalary)
        val w = Worker(id, c.firstName, c.lastName, c.female, c.skin, c.hair, Trait.STEADY, baseSalary, day, null, c.studies)
        w.vacationGranted = proratedVacation(day)
        w.vacationLeft = w.vacationGranted
        return w
    }

    /** Redondea un sueldo a decenas de euros. */
    fun roundTo10(cents: Long): Long = (cents + 500) / 1000 * 1000

    /** Días de vacaciones que corresponden por el resto del año desde [day] (2,5 días por mes trabajado). */
    fun proratedVacation(day: Long): Int {
        val d = GameDate(day)
        val start = GameDate.of(d.year, 1, 1).epochDay
        val end = GameDate.of(d.year + 1, 1, 1).epochDay
        val remaining = end - day
        return Math.round(VACATION_DAYS * remaining.toDouble() / (end - start)).toInt()
    }

    /** Días de vacaciones generados este año hasta [day] incluido. */
    fun accruedVacation(w: Worker, day: Long): Int {
        val d = GameDate(day)
        val yearStart = GameDate.of(d.year, 1, 1).epochDay
        val yearLength = GameDate.of(d.year + 1, 1, 1).epochDay - yearStart
        val from = maxOf(yearStart, w.hireDay)
        val worked = (day - from + 1).coerceAtLeast(0)
        return Math.floor(VACATION_DAYS * worked.toDouble() / yearLength).toInt()
    }

    /** Salario diario para las indemnizaciones: sueldo anual (12 pagos prorrateados) entre 365. */
    fun dailySalary(monthly: Long): Long = monthly * 12 / 365

    fun quote(w: Worker, kind: DismissalKind, day: Long): DismissalQuote {
        val service = w.serviceDays(day)
        val daily = dailySalary(w.salary)
        val raw = Money.times(daily, kind.daysPerYear * service / 365.0)
        val cap = if (kind.capMonths > 0) w.salary * kind.capMonths else Long.MAX_VALUE
        val severance = min(raw, cap)
        val taken = w.vacationGranted - w.vacationLeft
        val pending = (accruedVacation(w, day) - taken).coerceAtLeast(0)
        return DismissalQuote(
            kind = kind,
            serviceDays = service,
            dailySalary = daily,
            severance = severance,
            capped = raw > cap,
            vacationDays = pending,
            vacationPay = daily * pending,
            noticePay = daily * kind.noticeDays,
        )
    }
}
