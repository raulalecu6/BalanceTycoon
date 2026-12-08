package com.alecu.balancetycoon.core.game

import com.alecu.balancetycoon.core.i18n.L

/** Modo de juego: el sencillo deja lo esencial y automatiza el resto; el experto es el juego completo. */
enum class GameMode { SIMPLE, EXPERT }

/** Mejora de un departamento en un solo paso (modo sencillo): la más barata entre formación y equipos. */
enum class Improvement { TRAINING, EQUIPMENT }

/** Objetivo guiado de los primeros minutos: enseña a jugar sin un tutorial aparte. */
class Goal(
    val id: String,
    val emoji: String,
    val text: L,
    /** Dónde se hace, para que el jugador no tenga que buscarlo. */
    val where: L,
    val reward: Long,
    val done: (GameEngine) -> Boolean,
)

object Goals {
    val all: List<Goal> = listOf(
        Goal(
            "tocar", "👆", L("Tramita tu primer expediente", "Handle your first file"),
            L("Toca la planta Fiscal de la torre: el jefe trabaja mientras no haya plantilla.", "Tap the Tax floor in the tower: the boss works while there is no staff."),
            2, { it.dept("fiscal").completedCycles >= 1 },
        ),
        Goal(
            "clientes", "➕", L("Consigue más clientes", "Get more clients"),
            L("Pulsa «+1» en Fiscal: cada cliente nuevo sube lo que facturas por expediente.", "Press «+1» on Tax: each new client raises what you bill per file."),
            2, { it.dept("fiscal").level >= 2 },
        ),
        Goal(
            "contratar", "🧑‍💼", L("Contrata a tu primer trabajador", "Hire your first employee"),
            L("Con alguien en plantilla, Fiscal trabaja solo y no hace falta tocar.", "With someone on staff, Tax works on its own and you no longer need to tap."),
            3, { it.workersTotal() >= 1 },
        ),
        Goal(
            "consulta", "📂", L("Responde la consulta de un cliente", "Answer a client's question"),
            L("En la pestaña Clientes. Si dudas, usa la pista.", "In the Clients tab. If in doubt, use the hint."),
            3, { it.state.casesCorrect + it.state.casesWrong >= 1 },
        ),
        Goal(
            "diez", "📈", L("Llega a 10 clientes en Fiscal", "Reach 10 clients in Tax"),
            L("Más clientes, más honorarios. A los 25, los expedientes van el doble de rápido.", "More clients, more fees. At 25, files go twice as fast."),
            3, { it.dept("fiscal").level >= 10 },
        ),
        Goal(
            "laboral", "👥", L("Abre el departamento Laboral", "Open the Payroll department"),
            L("Aparece en la lista de departamentos cuando tienes bastante dinero.", "It appears in the department list once you have enough money."),
            5, { it.dept("laboral").level >= 1 },
        ),
        Goal(
            "mejorar", "⭐", L("Mejora un departamento", "Improve a department"),
            L("Formación o mejores ordenadores: todos los expedientes rinden más.", "Training or better computers: every file earns more."),
            5, { e -> e.state.depts.values.any { it.training >= 1 || it.equipmentTier >= 1 } },
        ),
        Goal(
            "practica", "🎓", L("Aprueba un tema del modo práctica", "Pass a practice topic"),
            L("En la pestaña Práctica: 6 aciertos de 8 te dan un diploma (+5% de facturación).", "In the Practice tab: 6 out of 8 earns a certificate (+5% billing)."),
            5, { it.diplomas() >= 1 },
        ),
        Goal(
            "reputacion", "⭐", L("Llega a 75 de reputación", "Reach 75 reputation"),
            L("Las consultas bien resueltas suben la reputación y traen clientes que pagan más.", "Correct answers raise reputation and bring clients who pay more."),
            5, { it.state.reputation >= 75 },
        ),
        Goal(
            "mudanza", "🏢", L("Múdate a la oficina de la plaza", "Move to the office on the square"),
            L("Con el botón 🏢 de arriba: más plantas y más puestos.", "With the 🏢 button at the top: more floors and more desks."),
            10, { it.state.officeIndex >= 1 },
        ),
    )
}
