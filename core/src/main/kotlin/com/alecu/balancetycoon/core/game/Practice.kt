package com.alecu.balancetycoon.core.game

import com.alecu.balancetycoon.core.format.Fmt
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.i18n.Lang
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round
import kotlin.random.Random

/**
 * Pregunta del modo práctica. En el catálogo la opción correcta es siempre la primera; la sesión
 * las baraja y guarda en [correct] dónde ha quedado.
 */
class PracticeQuestion(val text: L, val options: List<L>, val correct: Int, val explanation: L)

/** Módulos del ciclo de Administración y Finanzas y departamentos de la gestoría que mejoran con sus diplomas. */
enum class PracticeModule(val id: String, val emoji: String, val label: L, val depts: List<String>) {
    ACCOUNTING("cyf", "📒", L("Contabilidad y Fiscalidad", "Accounting and Tax"), listOf("contable", "fiscal")),
    FINANCE("gf", "💶", L("Gestión Financiera", "Financial Management"), listOf("consultoria", "patrimonios")),
    HR("grh", "👥", L("Gestión de Recursos Humanos", "Human Resources Management"), listOf("laboral")),
    LEGAL("doc", "⚖️", L("Documentación jurídica y empresarial", "Legal and Business Documents"), listOf("mercantil")),
}

class PracticeTopic(
    val id: String,
    val module: PracticeModule,
    val emoji: String,
    val label: L,
    val fixed: List<PracticeQuestion>,
    val generators: List<(Random) -> PracticeQuestion>,
)

/**
 * Modo práctica: sesiones de [SESSION] preguntas por tema. Aprobar un tema por primera vez
 * ([PASS] aciertos o más) da un diploma que sube un [BONUS] los ingresos de los departamentos del módulo.
 * Los ejercicios de cálculo siguen el esquema datos → fórmula → solución.
 */
object Practice {
    const val SESSION = 8
    const val PASS = 6
    const val BONUS = 0.05

    // ───────────────────────────── Utilidades ─────────────────────────────

    private fun q(text: L, correct: L, w1: L, w2: L, w3: L, explanation: L) =
        PracticeQuestion(text, listOf(correct, w1, w2, w3), 0, explanation)

    private fun l(es: String, en: String) = L(es, en)

    private fun cents(euros: Double): Long = Math.round(euros * 100.0)

    private fun money(c: Long, lang: Lang) = Fmt.money(c, lang, compact = false)

    /** Número con [digits] decimales como máximo, sin ceros finales: 4,25 · 0,375. */
    private fun num(x: Double, digits: Int, lang: Lang): String {
        val factor = 10.0.pow(digits)
        val r = round(x * factor) / factor
        var s = String.format(java.util.Locale.ROOT, "%.${digits}f", r)
        if (s.contains('.')) s = s.trimEnd('0').trimEnd('.')
        val parts = s.split('.')
        val intPart = Fmt.integer(parts[0].toLong(), lang)
        return if (parts.size == 1) intPart else intPart + (if (lang == Lang.ES) "," else ".") + parts[1]
    }

    /** Porcentaje a partir de un tanto por uno: 0,0425 → 4,25%. */
    private fun pct(rate: Double, lang: Lang, digits: Int = 2) = num(rate * 100.0, digits, lang) + "%"

    private fun both(f: (Lang) -> String) = L(f(Lang.ES), f(Lang.EN))

    /** Opciones de importe distintas entre sí: la correcta y tres erróneas (se completan si coinciden). */
    private fun moneyOptions(correct: Long, wrongs: List<Long>, label: (Long, Lang) -> String = { c, lang -> money(c, lang) }): List<L> {
        val values = mutableListOf(correct)
        for (w in wrongs + listOf(cents(correct * 1.1 / 100.0), cents(correct * 0.9 / 100.0), cents(correct * 1.25 / 100.0), cents(correct * 0.8 / 100.0))) {
            if (values.size == 4) break
            if (w > 0 && values.none { abs(it - w) < 1 }) values.add(w)
        }
        return values.map { v -> L(label(v, Lang.ES), label(v, Lang.EN)) }
    }

    private fun rateOptions(correct: Double, wrongs: List<Double>, digits: Int = 2): List<L> {
        val values = mutableListOf(correct)
        val step = 10.0.pow(-digits) / 100.0
        val seen = mutableSetOf(pct(correct, Lang.ES, digits))
        for (w in wrongs + listOf(correct + 10 * step, correct - 10 * step, correct + 25 * step, correct + 50 * step)) {
            if (values.size == 4) break
            if (w > 0 && seen.add(pct(w, Lang.ES, digits))) values.add(w)
        }
        return values.map { v -> both { pct(v, it, digits) } }
    }

    private fun pick(r: Random, from: Int, to: Int) = from + r.nextInt(to - from + 1)

    // ───────────────────────────── Contabilidad y Fiscalidad ─────────────────────────────

    private val pgc = listOf(
        q(l("¿En qué grupo del PGC están las cuentas de compras y gastos?", "Which PGC group holds purchases and expenses?"),
            l("Grupo 6", "Group 6"), l("Grupo 7", "Group 7"), l("Grupo 4", "Group 4"), l("Grupo 2", "Group 2"),
            l("Grupo 6: compras y gastos. El 7 recoge ventas e ingresos; el 4, acreedores y deudores por operaciones comerciales; el 2, el activo no corriente.",
                "Group 6: purchases and expenses. Group 7 holds sales and income; group 4, trade payables and receivables; group 2, non-current assets.")),
        q(l("La cuenta 430 «Clientes» es…", "Account 430 «Customers» is…"),
            l("Un activo corriente: un derecho de cobro", "A current asset: a right to collect"),
            l("Un pasivo corriente", "A current liability"), l("Parte del patrimonio neto", "Part of equity"), l("Un ingreso del grupo 7", "Group 7 income"),
            l("Lo que nos deben los clientes por ventas es un derecho de cobro a corto plazo, así que va en el activo corriente.",
                "What customers owe us for sales is a short-term right to collect, so it is a current asset.")),
        q(l("¿Qué cuenta recoge el IVA que la empresa paga a sus proveedores?", "Which account holds the VAT the company pays to its suppliers?"),
            l("472 H. P., IVA soportado", "472 Input VAT"), l("477 H. P., IVA repercutido", "477 Output VAT"),
            l("4750 H. P., acreedora por IVA", "4750 VAT payable"), l("4700 H. P., deudora por IVA", "4700 VAT receivable"),
            l("El IVA de las compras es soportado (472). El 477 es el que cobramos a los clientes; el 4750 y el 4700 recogen el resultado de la liquidación.",
                "VAT on purchases is input VAT (472). 477 is the VAT we charge customers; 4750 and 4700 hold the settlement result.")),
        q(l("¿Qué principio obliga a imputar gastos e ingresos cuando ocurren, aunque no se hayan pagado o cobrado?", "Which principle requires recording income and expenses when they occur, even if not yet paid or collected?"),
            l("Devengo", "Accrual"), l("Prudencia", "Prudence"), l("Empresa en funcionamiento", "Going concern"), l("No compensación", "No offsetting"),
            l("Principio de devengo (marco conceptual del PGC): los efectos de las operaciones se registran cuando ocurren, no cuando se cobran o pagan.",
                "Accrual principle (PGC conceptual framework): transactions are recorded when they occur, not when cash moves.")),
        q(l("¿Qué estado NO es obligatorio en las cuentas anuales del PGC de PYMES?", "Which statement is NOT mandatory in SME (PGC PYMES) annual accounts?"),
            l("El estado de flujos de efectivo", "The cash flow statement"), l("La memoria", "The notes"), l("El balance", "The balance sheet"),
            l("La cuenta de pérdidas y ganancias", "The income statement"),
            l("Con el PGC de PYMES, las cuentas anuales son el balance, la cuenta de pérdidas y ganancias, el estado de cambios en el patrimonio neto y la memoria. El estado de flujos de efectivo es voluntario.",
                "Under PGC PYMES the annual accounts are the balance sheet, income statement, statement of changes in equity and notes. The cash flow statement is optional.")),
        q(l("La cuenta 129 «Resultado del ejercicio» forma parte de…", "Account 129 «Profit or loss for the year» belongs to…"),
            l("El patrimonio neto", "Equity"), l("El pasivo corriente", "Current liabilities"), l("El activo no corriente", "Non-current assets"),
            l("Los ingresos del grupo 7", "Group 7 income"),
            l("El resultado es de los socios hasta que se reparte: figura en los fondos propios, dentro del patrimonio neto.",
                "The result belongs to the shareholders until it is distributed: it sits in equity.")),
        q(l("¿En qué cuenta se registra un préstamo bancario que se devolverá dentro de cinco años?", "Where is a bank loan repayable in five years recorded?"),
            l("170 Deudas a largo plazo con entidades de crédito", "170 Long-term bank borrowings"),
            l("520 Deudas a corto plazo con entidades de crédito", "520 Short-term bank borrowings"), l("400 Proveedores", "400 Suppliers"),
            l("572 Bancos", "572 Bank"),
            l("Vence a más de un año, así que es una deuda a largo plazo (170). La parte que venza en los próximos doce meses se reclasifica a la 520 al cierre.",
                "It is due in more than a year, so it is long-term (170). The part due within twelve months is reclassified to 520 at year end.")),
        q(l("Un ordenador para la oficina se contabiliza en…", "An office computer is recorded in…"),
            l("217 Equipos para procesos de información", "217 IT equipment"), l("216 Mobiliario", "216 Furniture"),
            l("600 Compras de mercaderías", "600 Purchases of goods"), l("629 Otros servicios", "629 Other services"),
            l("Es inmovilizado material porque se va a usar varios años; su subgrupo es el 217.", "It is property, plant and equipment used for several years: subgroup 217.")),
        q(l("Según el principio de prudencia…", "Under the prudence principle…"),
            l("Solo se registran los beneficios obtenidos al cierre, pero los riesgos se tienen en cuenta en cuanto se conocen",
                "Only profits earned by year end are recorded, but risks are recognised as soon as they are known"),
            l("Los beneficios previstos se registran antes de producirse", "Expected profits are recorded before they happen"),
            l("Las deudas y los créditos pueden compensarse", "Debts and receivables may be offset"),
            l("Los criterios contables pueden cambiar cada año", "Accounting policies may change every year"),
            l("La prudencia impide anticipar beneficios, pero obliga a reflejar los riesgos y las pérdidas en cuanto se conocen.",
                "Prudence forbids anticipating profits, but requires recognising risks and losses as soon as they are known.")),
        q(l("¿Qué cuenta recoge el sueldo bruto de los trabajadores?", "Which account holds employees' gross wages?"),
            l("640 Sueldos y salarios", "640 Wages and salaries"), l("642 Seguridad Social a cargo de la empresa", "642 Employer social security"),
            l("465 Remuneraciones pendientes de pago", "465 Wages payable"), l("476 Organismos de la Seguridad Social, acreedores", "476 Social security payable"),
            l("El bruto va a la 640. La cuota de la empresa, a la 642; lo que se debe a la Seguridad Social, a la 476, y el líquido pendiente, a la 465.",
                "Gross pay goes to 640. The employer's contribution to 642; what is owed to Social Security to 476, and the net pay due to 465.")),
    )

    private val vatFixed = listOf(
        q(l("¿Cuál es el tipo general del IVA en España?", "What is Spain's standard VAT rate?"),
            l("21%", "21%"), l("10%", "10%"), l("18%", "18%"), l("16%", "16%"),
            l("General 21%; reducido 10% (hostelería, transporte de viajeros…); superreducido 4% (pan, leche, frutas y verduras, libros…).",
                "Standard 21%; reduced 10% (hospitality, passenger transport…); super-reduced 4% (bread, milk, fruit and vegetables, books…).")),
        q(l("¿A qué tipo de IVA tributan las frutas y verduras frescas?", "What VAT rate applies to fresh fruit and vegetables?"),
            l("4%", "4%"), l("10%", "10%"), l("21%", "21%"), l("0%", "0%"),
            l("Son alimentos básicos: tipo superreducido del 4% (art. 91.Dos LIVA).", "They are basic foods: super-reduced 4% rate (art. 91.Two LIVA).")),
        q(l("Los seguros y la enseñanza reglada…", "Insurance and regulated education are…"),
            l("Están exentos de IVA", "Exempt from VAT"), l("Tributan al 4%", "Taxed at 4%"), l("Tributan al 10%", "Taxed at 10%"),
            l("Tributan al 21%", "Taxed at 21%"),
            l("Son operaciones exentas (art. 20 LIVA): no se repercute IVA y, en general, el IVA soportado para hacerlas no se puede deducir.",
                "They are exempt (art. 20 LIVA): no VAT is charged and, generally, the input VAT on them cannot be deducted.")),
        q(l("¿Hasta cuándo se presenta el IVA del cuarto trimestre (modelo 303)?", "When is the fourth-quarter VAT return (form 303) due?"),
            l("Hasta el 30 de enero", "By 30 January"), l("Hasta el 20 de enero", "By 20 January"), l("Hasta el 31 de diciembre", "By 31 December"),
            l("Hasta el 20 de febrero", "By 20 February"),
            l("Los tres primeros trimestres se presentan del 1 al 20 del mes siguiente; el cuarto, hasta el 30 de enero, junto con el resumen anual (modelo 390).",
                "The first three quarters are filed from the 1st to the 20th of the following month; the fourth, by 30 January, together with the annual summary (form 390).")),
    )

    private fun genVatSettlement(r: Random): PracticeQuestion {
        val sales = 500L * pick(r, 20, 160)
        var buys = 500L * pick(r, 10, 120)
        if (buys == sales) buys += 500
        val out = sales * 0.21
        val inp = buys * 0.21
        val res = out - inp
        val payable = res > 0
        fun label(c: Long, lang: Lang, pay: Boolean) = money(c, lang) + (if (lang == Lang.ES) (if (pay) " a ingresar" else " a compensar") else (if (pay) " payable" else " to carry forward"))
        val correct = cents(abs(res))
        val candidates = listOf(
            correct to payable, correct to !payable, cents(out) to true, cents((sales + buys) * 0.21) to true,
            cents(inp) to true, cents(abs(res) * 1.1) to payable,
        )
        val options = candidates.distinct().take(4).map { (c, pay) -> both { label(c, it, pay) } }
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "En el trimestre, una empresa ha vendido por ${money(cents(sales.toDouble()), lang)} y ha comprado por ${money(cents(buys.toDouble()), lang)} (bases imponibles, todo al 21%). ¿Cuál es el resultado de la liquidación del IVA (modelo 303)?"
                else "This quarter a company sold ${money(cents(sales.toDouble()), lang)} and bought ${money(cents(buys.toDouble()), lang)} (tax bases, all at 21%). What is the VAT return result (form 303)?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: IVA repercutido = ${money(cents(sales.toDouble()), lang)} · 21% = ${money(cents(out), lang)}; IVA soportado = ${money(cents(buys.toDouble()), lang)} · 21% = ${money(cents(inp), lang)}. Fórmula: resultado = repercutido − soportado. Solución: ${money(cents(res), lang)}, ${if (payable) "a ingresar" else "a compensar en los trimestres siguientes (o a devolver en el último)"}."
                else "Data: output VAT = ${money(cents(sales.toDouble()), lang)} · 21% = ${money(cents(out), lang)}; input VAT = ${money(cents(buys.toDouble()), lang)} · 21% = ${money(cents(inp), lang)}. Formula: result = output − input. Solution: ${money(cents(res), lang)}, ${if (payable) "payable" else "carried forward to later quarters (or refunded in the last one)"}."
            },
        )
    }

    private fun genVatBase(r: Random): PracticeQuestion {
        val rates = listOf(0.21 to l("material de oficina", "office supplies"), 0.10 to l("una comida en un restaurante", "a restaurant meal"), 0.04 to l("fruta y verdura", "fruit and vegetables"))
        val (rate, product) = rates[r.nextInt(rates.size)]
        val base = 10L * pick(r, 5, 300)
        val total = cents(base * (1 + rate))
        val correct = cents(base.toDouble())
        val other = if (rate == 0.21) 0.10 else 0.21
        val options = moneyOptions(correct, listOf(cents(total / 100.0 * (1 - rate)), cents(total / 100.0 / (1 + other)), cents(total / 100.0 - base * 0.21)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un ticket de ${product.es} marca ${money(total, lang)} con el IVA del ${pct(rate, lang, 0)} incluido. ¿Cuál es la base imponible?"
                else "A receipt for ${product.en} shows ${money(total, lang)} including ${pct(rate, lang, 0)} VAT. What is the tax base?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: total = ${money(total, lang)}; tipo = ${pct(rate, lang, 0)}. Fórmula: base = total / (1 + tipo). Solución: ${money(total, lang)} / ${num(1 + rate, 2, lang)} = ${money(correct, lang)}. Ojo: restar el ${pct(rate, lang, 0)} al total da una cifra menor, porque el IVA se calcula sobre la base, no sobre el total."
                else "Data: total = ${money(total, lang)}; rate = ${pct(rate, lang, 0)}. Formula: base = total / (1 + rate). Solution: ${money(total, lang)} / ${num(1 + rate, 2, lang)} = ${money(correct, lang)}. Note: taking ${pct(rate, lang, 0)} off the total gives too little, because VAT is charged on the base, not on the total."
            },
        )
    }

    private fun genVatDiscount(r: Random): PracticeQuestion {
        val price = 50L * pick(r, 4, 80)
        val d = listOf(0.05, 0.10, 0.15)[r.nextInt(3)]
        val base = price * (1 - d)
        val total = base * 1.21
        val options = moneyOptions(cents(total), listOf(cents(price * 1.21), cents(base + price * 0.21), cents(price * 1.21 - price * d)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Una factura de ${money(cents(price.toDouble()), lang)} de material de oficina lleva un descuento comercial del ${pct(d, lang, 0)} en la propia factura. IVA del 21%. ¿Cuál es el total?"
                else "An invoice for ${money(cents(price.toDouble()), lang)} of office supplies includes a ${pct(d, lang, 0)} trade discount on the invoice itself. VAT 21%. What is the total?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Los descuentos que figuran en la factura reducen la base imponible (art. 78.Tres LIVA). Base = ${money(cents(price.toDouble()), lang)} − ${pct(d, lang, 0)} = ${money(cents(base), lang)}; IVA = ${money(cents(base * 0.21), lang)}; total = ${money(cents(total), lang)}."
                else "Discounts shown on the invoice reduce the tax base (art. 78.Three LIVA). Base = ${money(cents(price.toDouble()), lang)} − ${pct(d, lang, 0)} = ${money(cents(base), lang)}; VAT = ${money(cents(base * 0.21), lang)}; total = ${money(cents(total), lang)}."
            },
        )
    }

    private val fixedAssetsFixed = listOf(
        q(l("¿Qué cuenta recoge la amortización acumulada de los ordenadores?", "Which account holds accumulated depreciation of computers?"),
            l("2817", "2817"), l("681", "681"), l("217", "217"), l("2816", "2816"),
            l("2817 Amortización acumulada de equipos para procesos de información. Se resta en el activo del valor de la 217; la 681 es el gasto de cada año.",
                "2817 Accumulated depreciation of IT equipment. It is deducted from 217 on the balance sheet; 681 is each year's expense.")),
        q(l("La amortización de cada ejercicio del inmovilizado material se carga en…", "Each year's depreciation of property, plant and equipment is charged to…"),
            l("681 Amortización del inmovilizado material", "681 Depreciation of PP&E"), l("2817 Amortización acumulada", "2817 Accumulated depreciation"),
            l("671 Pérdidas procedentes del inmovilizado material", "671 Losses on PP&E"), l("680 Amortización del inmovilizado intangible", "680 Amortisation of intangibles"),
            l("Asiento: 681 al debe y 281x al haber. La 680 es para el intangible (aplicaciones informáticas, patentes…).",
                "Entry: debit 681, credit 281x. 680 is for intangibles (software, patents…).")),
        q(l("El valor neto contable de un inmovilizado es…", "The carrying amount of an asset is…"),
            l("El precio de adquisición menos la amortización acumulada y los deterioros", "Cost less accumulated depreciation and impairment"),
            l("Lo que se pagaría hoy por él en el mercado", "What it would cost today on the market"),
            l("El precio de adquisición más el IVA", "Cost plus VAT"), l("La cuota de amortización anual", "The annual depreciation charge"),
            l("Es lo que queda por amortizar según la contabilidad: coste − amortización acumulada − deterioros.", "It is what remains to be depreciated per the books: cost − accumulated depreciation − impairment.")),
    )

    private fun genStraightLine(r: Random): PracticeQuestion {
        val price = 500L * pick(r, 4, 80)
        val residual = price * pick(r, 0, 2) * 5 / 100
        val life = pick(r, 4, 10)
        val quota = (price - residual).toDouble() / life
        val options = moneyOptions(cents(quota), listOf(cents(price.toDouble() / life), cents((price - residual).toDouble() / (life - 1)), cents((price + residual).toDouble() / life), cents((price - residual).toDouble() / (life + 1))))
        return PracticeQuestion(
            both { lang ->
                val res = if (residual == 0L) (if (lang == Lang.ES) "sin valor residual" else "no residual value") else (if (lang == Lang.ES) "con un valor residual de ${money(cents(residual.toDouble()), lang)}" else "with a residual value of ${money(cents(residual.toDouble()), lang)}")
                if (lang == Lang.ES) "Una furgoneta de reparto costó ${money(cents(price.toDouble()), lang)}, tiene una vida útil de $life años y está $res. ¿Cuál es la cuota de amortización lineal anual?".replace("está sin", "se amortiza sin").replace("está con", "se amortiza con")
                else "A delivery van cost ${money(cents(price.toDouble()), lang)}, has a useful life of $life years, $res. What is the annual straight-line depreciation?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: precio = ${money(cents(price.toDouble()), lang)}; valor residual = ${money(cents(residual.toDouble()), lang)}; vida útil = $life años. Fórmula: cuota = (precio − valor residual) / vida útil. Solución: ${money(cents((price - residual).toDouble()), lang)} / $life = ${money(cents(quota), lang)}."
                else "Data: cost = ${money(cents(price.toDouble()), lang)}; residual value = ${money(cents(residual.toDouble()), lang)}; useful life = $life years. Formula: charge = (cost − residual value) / useful life. Solution: ${money(cents((price - residual).toDouble()), lang)} / $life = ${money(cents(quota), lang)}."
            },
        )
    }

    private val MONTHS = listOf(
        l("enero", "January"), l("febrero", "February"), l("marzo", "March"), l("abril", "April"), l("mayo", "May"), l("junio", "June"),
        l("julio", "July"), l("agosto", "August"), l("septiembre", "September"), l("octubre", "October"), l("noviembre", "November"), l("diciembre", "December"),
    )

    private fun genFirstYear(r: Random): PracticeQuestion {
        val price = 100L * pick(r, 8, 40)
        val month = pick(r, 2, 11)
        val annual = price / 4.0
        val months = 13 - month
        val first = annual * months / 12
        val options = moneyOptions(cents(first), listOf(cents(annual), cents(annual * (12 - month) / 12), cents(annual * month / 12)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "El 1 de ${MONTHS[month - 1].es} se compra un ordenador por ${money(cents(price.toDouble()), lang)}, con 4 años de vida útil y sin valor residual. ¿Cuánto se amortiza en el primer ejercicio (cierra el 31 de diciembre)?"
                else "On 1 ${MONTHS[month - 1].en} a computer is bought for ${money(cents(price.toDouble()), lang)}, 4-year useful life, no residual value. How much is depreciated in the first year (ending 31 December)?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: cuota anual = ${money(cents(price.toDouble()), lang)} / 4 = ${money(cents(annual), lang)}; meses de uso en el ejercicio = $months. Fórmula: amortización = cuota anual · meses / 12. Solución: ${money(cents(annual), lang)} · $months / 12 = ${money(cents(first), lang)}."
                else "Data: annual charge = ${money(cents(price.toDouble()), lang)} / 4 = ${money(cents(annual), lang)}; months in use this year = $months. Formula: depreciation = annual charge · months / 12. Solution: ${money(cents(annual), lang)} · $months / 12 = ${money(cents(first), lang)}."
            },
        )
    }

    private fun genDisposal(r: Random): PracticeQuestion {
        val price = 1000L * pick(r, 5, 40)
        val life = pick(r, 5, 10)
        val used = pick(r, 1, life - 1)
        val acc = price.toDouble() * used / life
        val nbv = price - acc
        var sale = Math.round(nbv * (0.6 + r.nextDouble() * 0.8) / 100.0) * 100.0
        if (abs(sale - nbv) < 1) sale += 300
        val result = sale - nbv
        val gain = result > 0
        fun label(c: Long, lang: Lang, isGain: Boolean, account: String) =
            money(c, lang) + (if (lang == Lang.ES) (if (isGain) " de beneficio" else " de pérdida") else (if (isGain) " gain" else " loss")) + " ($account)"
        val noDep = sale - price
        val options = listOf(
            both { label(cents(abs(result)), it, gain, if (gain) "771" else "671") },
            both { label(cents(abs(result)), it, !gain, if (gain) "671" else "771") },
            both { label(cents(abs(noDep)), it, noDep > 0, if (noDep > 0) "771" else "671") },
            both { label(cents(abs(result)), it, gain, if (gain) "778" else "678") },
        )
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Se vende por ${money(cents(sale), lang)} una máquina que costó ${money(cents(price.toDouble()), lang)} y que lleva amortizados ${money(cents(acc), lang)} ($used de sus $life años de vida útil). ¿Qué resultado produce la venta?"
                else "A machine that cost ${money(cents(price.toDouble()), lang)}, with ${money(cents(acc), lang)} depreciated ($used of its $life years), is sold for ${money(cents(sale), lang)}. What is the result?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: valor neto contable = ${money(cents(price.toDouble()), lang)} − ${money(cents(acc), lang)} = ${money(cents(nbv), lang)}. Fórmula: resultado = precio de venta − VNC. Solución: ${money(cents(sale), lang)} − ${money(cents(nbv), lang)} = ${money(cents(result), lang)}: ${if (gain) "beneficio en la 771 (Beneficios procedentes del inmovilizado material)" else "pérdida en la 671 (Pérdidas procedentes del inmovilizado material)"}."
                else "Data: carrying amount = ${money(cents(price.toDouble()), lang)} − ${money(cents(acc), lang)} = ${money(cents(nbv), lang)}. Formula: result = sale price − carrying amount. Solution: ${money(cents(sale), lang)} − ${money(cents(nbv), lang)} = ${money(cents(result), lang)}: ${if (gain) "gain in 771 (Gains on PP&E)" else "loss in 671 (Losses on PP&E)"}."
            },
        )
    }

    // ───────────────────────────── Gestión Financiera ─────────────────────────────

    private fun rate(r: Random, fromBp: Int, toBp: Int, stepBp: Int): Double = (fromBp + stepBp * r.nextInt((toBp - fromBp) / stepBp + 1)) / 10_000.0

    private val capitalFixed = listOf(
        q(l("En capitalización simple, los intereses de cada periodo…", "In simple interest, each period's interest…"),
            l("Se calculan siempre sobre el capital inicial", "Is always calculated on the initial capital"),
            l("Se calculan sobre el capital más los intereses acumulados", "Is calculated on capital plus accumulated interest"),
            l("Van disminuyendo con el tiempo", "Decreases over time"), l("Se pagan por adelantado", "Is paid in advance"),
            l("En simple, los intereses no se acumulan al capital: I = C0 · i · n. En compuesta sí se acumulan y generan nuevos intereses.",
                "In simple interest, interest is not added to the capital: I = C0 · i · n. In compound interest it is, and earns more interest.")),
        q(l("¿Para qué sirve la TAE?", "What is the APR (TAE) for?"),
            l("Para comparar ofertas: incluye la frecuencia de pago de intereses y las comisiones", "To compare offers: it includes interest frequency and fees"),
            l("Es siempre igual al TIN", "It always equals the nominal rate"), l("Solo se usa en capitalización simple", "It is only used in simple interest"),
            l("Es el tipo mensual multiplicado por 12", "It is the monthly rate times 12"),
            l("El TIN es el tipo nominal; la TAE es el coste o rendimiento efectivo anual, con la capitalización dentro del año y los gastos según la normativa del Banco de España.",
                "The nominal rate (TIN) ignores compounding; the APR (TAE) is the effective annual cost or return, including compounding and fees under Bank of Spain rules.")),
        q(l("¿Cuántos días tiene el «año comercial»?", "How many days does the «commercial year» have?"),
            l("360", "360"), l("365", "365"), l("366", "366"), l("12 meses de 31 días", "12 months of 31 days"),
            l("El año comercial tiene 360 días (12 meses de 30); el civil, 365 (o 366). El enunciado debe decir cuál se usa.",
                "The commercial year has 360 days (12 months of 30); the calendar year, 365 (or 366). The problem should say which one.")),
    )

    private fun genSimple(r: Random): PracticeQuestion {
        val c0 = 500L * pick(r, 4, 60)
        val i = rate(r, 200, 600, 25)
        val t = 30 * pick(r, 2, 11)
        val cn = c0 * (1 + i * t / 360.0)
        val options = moneyOptions(cents(cn), listOf(cents(c0 * (1 + i * t / 365.0)), cents(c0 * (1 + i).pow(t / 360.0)), cents(c0 * i * t / 360.0)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un cliente invierte ${money(cents(c0.toDouble()), lang)} al ${pct(i, lang)} de interés simple anual durante $t días (año comercial de 360 días). ¿Qué capital retira al final?"
                else "A client invests ${money(cents(c0.toDouble()), lang)} at ${pct(i, lang)} simple annual interest for $t days (360-day commercial year). How much do they withdraw at the end?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: C0 = ${money(cents(c0.toDouble()), lang)}; i = ${num(i, 4, lang)}; t = $t días. Fórmula: Cn = C0 · (1 + i · t / 360). Solución: ${money(cents(c0.toDouble()), lang)} · (1 + ${num(i, 4, lang)} · $t / 360) = ${money(cents(cn), lang)}."
                else "Data: C0 = ${money(cents(c0.toDouble()), lang)}; i = ${num(i, 4, lang)}; t = $t days. Formula: Cn = C0 · (1 + i · t / 360). Solution: ${money(cents(c0.toDouble()), lang)} · (1 + ${num(i, 4, lang)} · $t / 360) = ${money(cents(cn), lang)}."
            },
        )
    }

    private fun genCompound(r: Random): PracticeQuestion {
        val c0 = 1000L * pick(r, 1, 50)
        val i = rate(r, 200, 600, 25)
        val n = pick(r, 2, 10)
        val cn = c0 * (1 + i).pow(n)
        val options = moneyOptions(cents(cn), listOf(cents(c0 * (1 + i * n)), cents(c0 * (1 + i).pow(n - 1)), cents(c0 * (1 + i).pow(n + 1))))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Se depositan ${money(cents(c0.toDouble()), lang)} al ${pct(i, lang)} de interés compuesto anual durante $n años. ¿Qué capital habrá al final?"
                else "${money(cents(c0.toDouble()), lang)} is deposited at ${pct(i, lang)} compound annual interest for $n years. How much will there be at the end?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: C0 = ${money(cents(c0.toDouble()), lang)}; i = ${num(i, 4, lang)}; n = $n. Fórmula: Cn = C0 · (1 + i)^n. Solución: ${money(cents(c0.toDouble()), lang)} · ${num(1 + i, 4, lang)}^$n = ${money(cents(cn), lang)}."
                else "Data: C0 = ${money(cents(c0.toDouble()), lang)}; i = ${num(i, 4, lang)}; n = $n. Formula: Cn = C0 · (1 + i)^n. Solution: ${money(cents(c0.toDouble()), lang)} · ${num(1 + i, 4, lang)}^$n = ${money(cents(cn), lang)}."
            },
        )
    }

    private fun genApr(r: Random): PracticeQuestion {
        val j = rate(r, 200, 700, 25)
        val (m, freq) = listOf(12 to l("mensual", "monthly"), 4 to l("trimestral", "quarterly"), 2 to l("semestral", "half-yearly"))[r.nextInt(3)]
        val tae = (1 + j / m).pow(m) - 1
        val otherM = if (m == 12) 2 else 12
        val options = rateOptions(tae, listOf(j, j / m, (1 + j / otherM).pow(otherM) - 1))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un depósito ofrece un TIN del ${pct(j, lang)} con liquidación ${freq.es} de intereses y sin comisiones. ¿Cuál es su TAE?"
                else "A deposit offers a ${pct(j, lang)} nominal rate with ${freq.en} interest and no fees. What is its APR?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: j($m) = ${num(j, 4, lang)}; m = $m. Fórmula: i = (1 + j(m) / m)^m − 1. Solución: (1 + ${num(j, 4, lang)} / $m)^$m − 1 = ${pct(tae, lang)}. El tipo de cada periodo es j/m = ${pct(j / m, lang, 4)}."
                else "Data: j($m) = ${num(j, 4, lang)}; m = $m. Formula: i = (1 + j(m) / m)^m − 1. Solution: (1 + ${num(j, 4, lang)} / $m)^$m − 1 = ${pct(tae, lang)}. The rate per period is j/m = ${pct(j / m, lang, 4)}."
            },
        )
    }

    private fun genPresentValue(r: Random): PracticeQuestion {
        val cn = 1000L * pick(r, 5, 80)
        val i = rate(r, 200, 600, 25)
        val n = pick(r, 2, 10)
        val c0 = cn / (1 + i).pow(n)
        val options = moneyOptions(cents(c0), listOf(cents(cn * (1 - i * n)), cents(cn / (1 + i * n)), cents(cn / (1 + i).pow(n - 1))))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "¿Cuánto hay que invertir hoy al ${pct(i, lang)} de interés compuesto anual para tener ${money(cents(cn.toDouble()), lang)} dentro de $n años?"
                else "How much must be invested today at ${pct(i, lang)} compound annual interest to have ${money(cents(cn.toDouble()), lang)} in $n years?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: Cn = ${money(cents(cn.toDouble()), lang)}; i = ${num(i, 4, lang)}; n = $n. Fórmula: C0 = Cn · (1 + i)^−n. Solución: ${money(cents(cn.toDouble()), lang)} / ${num(1 + i, 4, lang)}^$n = ${money(cents(c0), lang)}."
                else "Data: Cn = ${money(cents(cn.toDouble()), lang)}; i = ${num(i, 4, lang)}; n = $n. Formula: C0 = Cn · (1 + i)^−n. Solution: ${money(cents(cn.toDouble()), lang)} / ${num(1 + i, 4, lang)}^$n = ${money(cents(c0), lang)}."
            },
        )
    }

    private val discountFixed = listOf(
        q(l("En una renta prepagable, los capitales vencen…", "In an annuity due, payments fall due…"),
            l("Al principio de cada periodo", "At the start of each period"), l("Al final de cada periodo", "At the end of each period"),
            l("Todos al final de la renta", "All at the end of the annuity"), l("Solo el primero y el último", "Only the first and last"),
            l("Prepagable: al principio de cada periodo (como un alquiler). Pospagable: al final (como la cuota de un préstamo). La prepagable vale la pospagable · (1 + i).",
                "Annuity due: at the start of each period (like rent). Ordinary annuity: at the end (like a loan payment). The annuity due is worth the ordinary one · (1 + i).")),
        q(l("En el descuento comercial, el descuento se calcula sobre…", "In bank (commercial) discount, the discount is calculated on…"),
            l("El nominal del efecto", "The face value of the bill"), l("El efectivo que se recibe", "The cash received"),
            l("El nominal más los intereses", "The face value plus interest"), l("La comisión del banco", "The bank's fee"),
            l("Descuento comercial: D = N · d · t. El descuento racional se calcula sobre el efectivo y es algo menor.",
                "Bank discount: D = N · d · t. True (rational) discount is calculated on the cash value and is slightly smaller.")),
    )

    private fun genBankDiscount(r: Random): PracticeQuestion {
        val n = 100L * pick(r, 10, 120)
        val d = rate(r, 300, 900, 50)
        val t = 15 * pick(r, 2, 8)
        val c = rate(r, 20, 60, 10)
        val disc = n * d * t / 360.0
        val fee = n * c
        val e = n - disc - fee
        val options = moneyOptions(cents(e), listOf(cents(n - disc), cents(n - n * d * t / 365.0 - fee), cents(n - n * d - fee)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Se descuenta en el banco una letra de ${money(cents(n.toDouble()), lang)} de nominal que vence dentro de $t días. Tipo de descuento: ${pct(d, lang)} anual (año comercial); comisión: ${pct(c, lang)} del nominal. ¿Qué efectivo se recibe?"
                else "A bill with a face value of ${money(cents(n.toDouble()), lang)} due in $t days is discounted at the bank. Discount rate: ${pct(d, lang)} a year (commercial year); fee: ${pct(c, lang)} of face value. How much cash is received?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: N = ${money(cents(n.toDouble()), lang)}; d = ${num(d, 4, lang)}; t = $t días; comisión = ${pct(c, lang)}. Fórmulas: D = N · d · t / 360; E = N − D − comisión. Solución: D = ${money(cents(disc), lang)}; comisión = ${money(cents(fee), lang)}; E = ${money(cents(e), lang)}."
                else "Data: N = ${money(cents(n.toDouble()), lang)}; d = ${num(d, 4, lang)}; t = $t days; fee = ${pct(c, lang)}. Formulas: D = N · d · t / 360; E = N − D − fee. Solution: D = ${money(cents(disc), lang)}; fee = ${money(cents(fee), lang)}; E = ${money(cents(e), lang)}."
            },
        )
    }

    private fun genAnnuityPv(r: Random): PracticeQuestion {
        val c = 100L * pick(r, 5, 50)
        val n = pick(r, 4, 12)
        val i = rate(r, 200, 600, 50)
        val v0 = c * (1 - (1 + i).pow(-n)) / i
        val vn = c * ((1 + i).pow(n) - 1) / i
        val options = moneyOptions(cents(v0), listOf(cents(v0 * (1 + i)), cents((c * n).toDouble()), cents(vn)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "¿Cuál es el valor actual de una renta de ${money(cents(c.toDouble()), lang)} anuales pospagables durante $n años, al ${pct(i, lang)} de interés compuesto?"
                else "What is the present value of an ordinary annuity of ${money(cents(c.toDouble()), lang)} a year for $n years at ${pct(i, lang)} compound interest?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: C = ${money(cents(c.toDouble()), lang)}; n = $n; i = ${num(i, 4, lang)}. Fórmula: V0 = C · [1 − (1 + i)^−n] / i. Solución: V0 = ${money(cents(v0), lang)}. Si fuera prepagable, se multiplicaría por (1 + i)."
                else "Data: C = ${money(cents(c.toDouble()), lang)}; n = $n; i = ${num(i, 4, lang)}. Formula: V0 = C · [1 − (1 + i)^−n] / i. Solution: V0 = ${money(cents(v0), lang)}. For an annuity due, multiply by (1 + i)."
            },
        )
    }

    private fun genAnnuityFv(r: Random): PracticeQuestion {
        val c = 100L * pick(r, 5, 50)
        val n = pick(r, 4, 12)
        val i = rate(r, 200, 600, 50)
        val vn = c * ((1 + i).pow(n) - 1) / i
        val options = moneyOptions(cents(vn), listOf(cents((c * n).toDouble()), cents(vn * (1 + i)), cents(c * (1 + i).pow(n))))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un cliente ahorra ${money(cents(c.toDouble()), lang)} al final de cada año durante $n años al ${pct(i, lang)} de interés compuesto. ¿Cuánto tendrá al final?"
                else "A client saves ${money(cents(c.toDouble()), lang)} at the end of each year for $n years at ${pct(i, lang)} compound interest. How much will they have at the end?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: C = ${money(cents(c.toDouble()), lang)}; n = $n; i = ${num(i, 4, lang)}. Fórmula: Vn = C · [(1 + i)^n − 1] / i. Solución: Vn = ${money(cents(vn), lang)}."
                else "Data: C = ${money(cents(c.toDouble()), lang)}; n = $n; i = ${num(i, 4, lang)}. Formula: Vn = C · [(1 + i)^n − 1] / i. Solution: Vn = ${money(cents(vn), lang)}."
            },
        )
    }

    private val creditFixed = listOf(
        q(l("En una cuenta de crédito, los intereses deudores se pagan…", "In a credit line, debit interest is paid…"),
            l("Solo por el dinero dispuesto", "Only on the amount drawn"), l("Por todo el límite concedido", "On the whole limit"),
            l("Por el saldo no dispuesto", "On the undrawn balance"), l("No se pagan intereses, solo comisiones", "No interest, only fees"),
            l("Esa es su ventaja frente a un préstamo: se pagan intereses por lo utilizado y, en su caso, una comisión de no disponibilidad por lo que no se usa.",
                "That is its advantage over a loan: interest is paid on what is used and, where applicable, a commitment fee on the unused part.")),
        q(l("En el sistema de amortización francés…", "In the French (annuity) amortisation system…"),
            l("La cuota es constante y al principio casi toda es de intereses", "The payment is constant and early on it is mostly interest"),
            l("Se devuelve la misma cantidad de capital cada mes", "The same amount of principal is repaid each month"),
            l("Todo el capital se devuelve al final", "All the principal is repaid at the end"), l("La cuota sube cada año", "The payment rises every year"),
            l("La cuota es fija; los intereses se calculan sobre el capital pendiente, así que con el tiempo bajan y sube la parte que amortiza capital. Amortización constante es el sistema lineal; todo al final, el americano.",
                "The payment is fixed; interest is charged on the outstanding balance, so it falls over time while the principal part rises. Constant principal is the linear system; all at the end is the bullet (American) system.")),
        q(l("¿Qué es un descubierto en una cuenta corriente?", "What is an overdraft on a current account?"),
            l("Que el saldo queda en negativo sin un crédito pactado", "The balance goes negative without an agreed credit line"),
            l("Que la cuenta no tiene movimientos", "The account has no movements"), l("Que el banco paga intereses al cliente", "The bank pays interest to the customer"),
            l("Que se supera el límite de una cuenta de crédito", "The limit of a credit line is exceeded"),
            l("El banco cobra intereses y comisión por el descubierto. Superar el límite de una cuenta de crédito se llama «excedido».",
                "The bank charges interest and a fee on overdrafts. Going over a credit line limit is called an «excess».")),
    )

    private fun genLoan(r: Random): PracticeQuestion {
        val c0 = 1000L * pick(r, 6, 60)
        val tin = rate(r, 300, 800, 25)
        val years = pick(r, 2, 8)
        val i = tin / 12
        val n = years * 12
        val a = c0 * i / (1 - (1 + i).pow(-n))
        val annual = c0 * tin / (1 - (1 + tin).pow(-years))
        val options = moneyOptions(cents(a), listOf(cents(c0.toDouble() / n + c0 * i), cents(annual / 12), cents(c0.toDouble() / n)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un préstamo de ${money(cents(c0.toDouble()), lang)} se amortiza por el sistema francés en $years años, con cuotas mensuales y un TIN del ${pct(tin, lang)}. ¿Cuál es la cuota mensual?"
                else "A ${money(cents(c0.toDouble()), lang)} loan is repaid with the French system over $years years, in monthly payments at a ${pct(tin, lang)} nominal rate. What is the monthly payment?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: C0 = ${money(cents(c0.toDouble()), lang)}; i12 = ${pct(tin, lang)} / 12 = ${pct(i, lang, 4)}; n = $n meses. Fórmula: a = C0 · i12 / [1 − (1 + i12)^−n]. Solución: a = ${money(cents(a), lang)}."
                else "Data: C0 = ${money(cents(c0.toDouble()), lang)}; i12 = ${pct(tin, lang)} / 12 = ${pct(i, lang, 4)}; n = $n months. Formula: a = C0 · i12 / [1 − (1 + i12)^−n]. Solution: a = ${money(cents(a), lang)}."
            },
        )
    }

    private fun genCreditLine(r: Random): PracticeQuestion {
        val limit = 5000L * pick(r, 2, 12)
        val drawn = Math.round(limit * (0.3 + 0.05 * pick(r, 0, 12)) / 500.0) * 500L
        val i = rate(r, 400, 900, 50)
        val c = rate(r, 10, 50, 5)
        val interest = drawn * i * 90 / 360.0
        val fee = (limit - drawn) * c
        val total = interest + fee
        val options = moneyOptions(cents(total), listOf(cents(limit * i * 90 / 360.0 + fee), cents(interest), cents(interest + limit * c)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Una empresa tiene una cuenta de crédito con un límite de ${money(cents(limit.toDouble()), lang)}. En el trimestre (90 días) su saldo medio dispuesto ha sido de ${money(cents(drawn.toDouble()), lang)}. Tipo deudor: ${pct(i, lang)} anual (año comercial); comisión de no disponibilidad: ${pct(c, lang)} sobre el saldo medio no dispuesto. ¿Cuánto le cobra el banco en la liquidación?"
                else "A company has a credit line with a ${money(cents(limit.toDouble()), lang)} limit. Over the quarter (90 days) its average drawn balance was ${money(cents(drawn.toDouble()), lang)}. Debit rate: ${pct(i, lang)} a year (commercial year); commitment fee: ${pct(c, lang)} on the average undrawn balance. How much does the bank charge?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: dispuesto = ${money(cents(drawn.toDouble()), lang)}; no dispuesto = ${money(cents(limit.toDouble()), lang)} − ${money(cents(drawn.toDouble()), lang)} = ${money(cents((limit - drawn).toDouble()), lang)}. Fórmulas: intereses = dispuesto · i · 90 / 360; comisión = no dispuesto · ${pct(c, lang)}. Solución: ${money(cents(interest), lang)} + ${money(cents(fee), lang)} = ${money(cents(total), lang)}."
                else "Data: drawn = ${money(cents(drawn.toDouble()), lang)}; undrawn = ${money(cents(limit.toDouble()), lang)} − ${money(cents(drawn.toDouble()), lang)} = ${money(cents((limit - drawn).toDouble()), lang)}. Formulas: interest = drawn · i · 90 / 360; fee = undrawn · ${pct(c, lang)}. Solution: ${money(cents(interest), lang)} + ${money(cents(fee), lang)} = ${money(cents(total), lang)}."
            },
        )
    }

    private fun genCurrentAccount(r: Random): PracticeQuestion {
        val s = 500L * pick(r, 2, 40)
        val i = rate(r, 50, 300, 25)
        val days = if (r.nextBoolean()) 90 else 180
        val gross = s * i * days / 365.0
        val net = gross * 0.81
        val options = moneyOptions(cents(net), listOf(cents(gross), cents(s * i * days / 360.0 * 0.81), cents(gross * 0.79)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Una cuenta corriente remunerada ha tenido un saldo medio de ${money(cents(s.toDouble()), lang)} durante $days días, al ${pct(i, lang)} anual (año civil de 365 días). El banco retiene el 19% de IRPF. ¿Qué intereses netos se abonan?"
                else "An interest-bearing current account had an average balance of ${money(cents(s.toDouble()), lang)} for $days days at ${pct(i, lang)} a year (365-day year). The bank withholds 19% income tax. What net interest is credited?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: saldo medio = ${money(cents(s.toDouble()), lang)}; i = ${num(i, 4, lang)}; t = $days días. Fórmulas: intereses brutos = S · i · t / 365; retención = 19% de los brutos. Solución: brutos = ${money(cents(gross), lang)}; netos = ${money(cents(gross), lang)} · 0,81 = ${money(cents(net), lang)}."
                else "Data: average balance = ${money(cents(s.toDouble()), lang)}; i = ${num(i, 4, lang)}; t = $days days. Formulas: gross interest = S · i · t / 365; withholding = 19% of gross. Solution: gross = ${money(cents(gross), lang)}; net = ${money(cents(gross), lang)} · 0.81 = ${money(cents(net), lang)}."
            },
        )
    }

    // ───────────────────────────── Gestión de Recursos Humanos ─────────────────────────────

    private val contracts = listOf(
        q(l("Sin convenio que lo amplíe, ¿cuánto puede durar un contrato temporal por circunstancias de la producción?", "Without a collective agreement extending it, how long can a temporary contract for production needs last?"),
            l("6 meses", "6 months"), l("1 año", "1 year"), l("2 años", "2 years"), l("3 años", "3 years"),
            l("Art. 15.2 ET (tras la reforma de 2021): hasta 6 meses, ampliables a 1 año por convenio sectorial.", "Art. 15.2 ET (after the 2021 reform): up to 6 months, extendable to 1 year by sector agreement.")),
        q(l("¿Cuál es la jornada máxima ordinaria según el art. 34.1 del Estatuto de los Trabajadores?", "What is the maximum ordinary working time under art. 34.1 of the Workers' Statute?"),
            l("40 horas semanales de promedio en cómputo anual", "40 hours a week on an annual average"), l("37,5 horas semanales", "37.5 hours a week"),
            l("45 horas semanales", "45 hours a week"), l("8 horas diarias sin excepción", "8 hours a day, no exceptions"),
            l("40 horas de trabajo efectivo de promedio en cómputo anual, con un máximo de 9 horas ordinarias al día salvo convenio. La reducción a 37,5 horas se debatió en 2025, pero no se aprobó.",
                "40 hours of actual work on an annual average, with at most 9 ordinary hours a day unless agreed otherwise. A cut to 37.5 hours was debated in 2025 but not passed.")),
        q(l("¿Cuánto descanso mínimo debe haber entre el final de una jornada y el comienzo de la siguiente?", "What is the minimum rest between the end of one working day and the start of the next?"),
            l("12 horas", "12 hours"), l("8 horas", "8 hours"), l("10 horas", "10 hours"), l("24 horas", "24 hours"),
            l("Art. 34.3 ET: al menos 12 horas entre jornadas.", "Art. 34.3 ET: at least 12 hours between working days.")),
        q(l("¿Cuál es el descanso semanal mínimo?", "What is the minimum weekly rest?"),
            l("Día y medio ininterrumpido", "A day and a half uninterrupted"), l("Un día", "One day"), l("Dos días", "Two days"),
            l("Medio día", "Half a day"),
            l("Art. 37.1 ET: día y medio ininterrumpido (normalmente la tarde del sábado o la mañana del lunes y el domingo completo); dos días para los menores de 18 años.",
                "Art. 37.1 ET: a day and a half uninterrupted (usually Saturday afternoon or Monday morning plus all of Sunday); two days for under-18s.")),
        q(l("Sin convenio, el periodo de prueba de un técnico titulado no puede superar…", "Without a collective agreement, the probation period of a qualified technician cannot exceed…"),
            l("6 meses", "6 months"), l("2 meses", "2 months"), l("1 mes", "1 month"), l("1 año", "1 year"),
            l("Art. 14.1 ET: 6 meses para técnicos titulados y 2 meses para el resto (3 en empresas de menos de 25 trabajadores).",
                "Art. 14.1 ET: 6 months for qualified technicians and 2 months for others (3 in firms with fewer than 25 staff).")),
        q(l("Para trabajos de temporada que se repiten cada año, como la vendimia, la ley prevé…", "For seasonal work repeated every year, such as the grape harvest, the law provides…"),
            l("El contrato fijo discontinuo", "The permanent seasonal contract (fijo discontinuo)"),
            l("El contrato temporal por circunstancias de la producción", "The temporary contract for production needs"),
            l("El contrato de obra y servicio", "The project-based contract"), l("El contrato formativo", "The training contract"),
            l("Art. 16 ET: fijo discontinuo para trabajos de temporada o intermitentes. El contrato de obra y servicio desapareció con la reforma de 2021.",
                "Art. 16 ET: fijo discontinuo for seasonal or intermittent work. The project-based contract was abolished by the 2021 reform.")),
        q(l("¿Cuántas pagas extraordinarias al año corresponden como mínimo?", "How many extra payments a year are due at minimum?"),
            l("Dos", "Two"), l("Una", "One"), l("Tres", "Three"), l("Ninguna: depende del convenio", "None: it depends on the agreement"),
            l("Art. 31 ET: dos al año, una en Navidad y otra cuando fije el convenio, que puede acordar prorratearlas en las doce mensualidades.",
                "Art. 31 ET: two a year, one at Christmas and another when the agreement says; it may prorate them over the twelve months.")),
        q(l("¿Cuántas horas extraordinarias se pueden hacer como máximo al año?", "What is the maximum number of overtime hours a year?"),
            l("80", "80"), l("100", "100"), l("40", "40"), l("Sin límite si se pagan", "Unlimited if paid"),
            l("Art. 35.2 ET: 80 horas al año; no cuentan las compensadas con descanso en los cuatro meses siguientes.", "Art. 35.2 ET: 80 hours a year; hours compensated with time off within four months do not count.")),
        q(l("¿Quién fija cada año el salario mínimo interprofesional?", "Who sets the minimum wage each year?"),
            l("El Gobierno, tras consultar a sindicatos y empresarios", "The Government, after consulting unions and employers"),
            l("Cada convenio colectivo", "Each collective agreement"), l("El Banco de España", "The Bank of Spain"), l("Cada empresa", "Each company"),
            l("Art. 27 ET: lo fija el Gobierno cada año, consultadas las organizaciones sindicales y empresariales más representativas.",
                "Art. 27 ET: the Government sets it every year after consulting the main unions and employer organisations.")),
    )

    private val payrollFixed = listOf(
        q(l("¿Qué tipo de contingencias comunes paga el trabajador?", "What common-contingencies rate does the employee pay?"),
            l("4,70%", "4.70%"), l("23,60%", "23.60%"), l("1,55%", "1.55%"), l("6,50%", "6.50%"),
            l("Contingencias comunes: 28,30% en total, 23,60% la empresa y 4,70% el trabajador. El 6,50% es la suma de todo lo que paga el trabajador con contrato indefinido en 2026.",
                "Common contingencies: 28.30% in total, 23.60% employer and 4.70% employee. 6.50% is everything a permanent employee pays in 2026.")),
        q(l("¿Cuánto es el MEI (mecanismo de equidad intergeneracional) en 2026?", "What is the MEI (intergenerational equity mechanism) in 2026?"),
            l("0,90%: 0,75% la empresa y 0,15% el trabajador", "0.90%: 0.75% employer and 0.15% employee"),
            l("0,60%: 0,50% la empresa y 0,10% el trabajador", "0.60%: 0.50% employer and 0.10% employee"),
            l("1,20%: 1% la empresa y 0,20% el trabajador", "1.20%: 1% employer and 0.20% employee"), l("No existe en 2026", "It does not exist in 2026"),
            l("El MEI empezó en 2023 con un 0,6% y sube una décima cada año hasta el 1,2% en 2029: en 2026 es el 0,9%.",
                "The MEI started in 2023 at 0.6% and rises by 0.1 points a year to 1.2% in 2029: 0.9% in 2026.")),
        q(l("Las horas extraordinarias…", "Overtime pay…"),
            l("No entran en la base de contingencias comunes, pero sí en la de profesionales, y cotizan aparte", "Is excluded from the common base but included in the professional base, and is contributed separately"),
            l("Entran en todas las bases igual que el salario", "Is included in every base like salary"), l("No cotizan nunca", "Is never subject to contributions"),
            l("Solo pagan IRPF", "Only pays income tax"),
            l("La base de contingencias profesionales es la de comunes más las horas extra, que además tienen su propia cotización adicional.",
                "The professional contingencies base is the common base plus overtime, which also has its own additional contribution.")),
    )

    private fun genBase(r: Random): PracticeQuestion {
        val b = 50L * pick(r, 26, 48)
        val plus = 25L * pick(r, 4, 20)
        val base = b + plus + 2.0 * b / 12
        val options = moneyOptions(cents(base), listOf(cents((b + plus).toDouble()), cents(b + plus + 2.0 * (b + plus) / 12), cents(b + plus + b / 12.0)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un trabajador cobra al mes ${money(cents(b.toDouble()), lang)} de salario base y ${money(cents(plus.toDouble()), lang)} de plus de convenio. Tiene dos pagas extra al año de un salario base cada una, que se cobran en junio y diciembre. Sin horas extra, ¿cuál es su base de cotización por contingencias comunes?"
                else "An employee earns ${money(cents(b.toDouble()), lang)} base salary and a ${money(cents(plus.toDouble()), lang)} agreement bonus a month. There are two extra payments a year of one base salary each, paid in June and December. With no overtime, what is the common-contingencies contribution base?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: remuneración del mes = ${money(cents((b + plus).toDouble()), lang)}; pagas extra = 2 · ${money(cents(b.toDouble()), lang)}. Fórmula: base = remuneración mensual + prorrata de pagas extra (importe anual / 12). Solución: ${money(cents((b + plus).toDouble()), lang)} + ${money(cents(2.0 * b / 12), lang)} = ${money(cents(base), lang)}."
                else "Data: monthly pay = ${money(cents((b + plus).toDouble()), lang)}; extra payments = 2 · ${money(cents(b.toDouble()), lang)}. Formula: base = monthly pay + share of extra payments (annual amount / 12). Solution: ${money(cents((b + plus).toDouble()), lang)} + ${money(cents(2.0 * b / 12), lang)} = ${money(cents(base), lang)}."
            },
        )
    }

    private fun genEmployeeSs(r: Random): PracticeQuestion {
        val base = 10L * pick(r, 150, 350)
        val temporary = r.nextInt(3) == 0
        val rateOk = if (temporary) 0.0655 else 0.0650
        val rateOther = if (temporary) 0.0650 else 0.0655
        val options = moneyOptions(cents(base * rateOk), listOf(cents(base * 0.047), cents(base * rateOther), cents(base * (rateOk - 0.0015))))
        return PracticeQuestion(
            both { lang ->
                val kind = if (lang == Lang.ES) (if (temporary) "temporal" else "indefinido") else (if (temporary) "temporary" else "permanent")
                if (lang == Lang.ES) "La base de cotización de un trabajador con contrato $kind es de ${money(cents(base.toDouble()), lang)} y no ha hecho horas extra. ¿Cuánto se le descuenta por Seguridad Social en 2026?"
                else "An employee on a $kind contract has a contribution base of ${money(cents(base.toDouble()), lang)} and no overtime. How much is deducted for Social Security in 2026?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Tipos del trabajador en 2026: contingencias comunes 4,70%; desempleo 1,55% (indefinido) o 1,60% (temporal); formación profesional 0,10%; MEI 0,15%. Total: ${pct(rateOk, lang)}. Solución: ${money(cents(base.toDouble()), lang)} · ${pct(rateOk, lang)} = ${money(cents(base * rateOk), lang)}."
                else "Employee rates in 2026: common contingencies 4.70%; unemployment 1.55% (permanent) or 1.60% (temporary); training 0.10%; MEI 0.15%. Total: ${pct(rateOk, lang)}. Solution: ${money(cents(base.toDouble()), lang)} · ${pct(rateOk, lang)} = ${money(cents(base * rateOk), lang)}."
            },
        )
    }

    private fun genNetPay(r: Random): PracticeQuestion {
        val t = 10L * pick(r, 140, 320)
        val irpf = pick(r, 8, 18) / 100.0
        val ss = t * 0.065
        val tax = t * irpf
        val net = t - ss - tax
        val options = moneyOptions(cents(net), listOf(cents(t - tax), cents(t - ss), cents(t - ss - (t - ss) * irpf)))
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un trabajador indefinido tiene un total devengado de ${money(cents(t.toDouble()), lang)} al mes, con las pagas extra prorrateadas y sin horas extra. Su retención de IRPF es del ${pct(irpf, lang, 0)}. ¿Qué líquido percibe?"
                else "A permanent employee has total monthly earnings of ${money(cents(t.toDouble()), lang)}, with extra payments prorated and no overtime. Income tax withholding is ${pct(irpf, lang, 0)}. What is the net pay?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: la base de cotización coincide con el devengado. Deducciones: Seguridad Social = ${money(cents(t.toDouble()), lang)} · 6,50% = ${money(cents(ss), lang)}; IRPF = ${money(cents(t.toDouble()), lang)} · ${pct(irpf, lang, 0)} = ${money(cents(tax), lang)}. Fórmula: líquido = devengado − deducciones. Solución: ${money(cents(net), lang)}. El IRPF se calcula sobre el devengado, no sobre lo que queda tras la Seguridad Social."
                else "Data: the contribution base equals total earnings. Deductions: Social Security = ${money(cents(t.toDouble()), lang)} · 6.50% = ${money(cents(ss), lang)}; income tax = ${money(cents(t.toDouble()), lang)} · ${pct(irpf, lang, 0)} = ${money(cents(tax), lang)}. Formula: net = earnings − deductions. Solution: ${money(cents(net), lang)}. Income tax is applied to total earnings, not to what is left after Social Security."
            },
        )
    }

    private val endingFixed = listOf(
        q(l("¿Cuántos días de vacaciones al año fija como mínimo el Estatuto de los Trabajadores?", "What is the minimum annual holiday under the Workers' Statute?"),
            l("30 días naturales", "30 calendar days"), l("22 días laborables", "22 working days"), l("15 días naturales", "15 calendar days"),
            l("1 mes y medio", "One and a half months"),
            l("Art. 38 ET: 30 días naturales al año como mínimo; el convenio puede mejorarlo y expresarlo en días laborables.",
                "Art. 38 ET: at least 30 calendar days a year; agreements may improve this and express it in working days.")),
        q(l("¿Se pueden cambiar las vacaciones por dinero?", "Can holidays be exchanged for money?"),
            l("No, salvo las no disfrutadas al terminar el contrato", "No, except those not taken when the contract ends"),
            l("Sí, si lo pide el trabajador", "Yes, if the employee asks"), l("Sí, si lo decide la empresa", "Yes, if the company decides"),
            l("Solo las de agosto", "Only August's"),
            l("Art. 38.1 ET: no son sustituibles por compensación económica. Al terminar la relación, las generadas y no disfrutadas se pagan en el finiquito.",
                "Art. 38.1 ET: they cannot be replaced by money. When employment ends, accrued untaken days are paid in the final settlement.")),
        q(l("¿Qué indemnización corresponde por un despido objetivo procedente?", "What severance applies to a fair objective dismissal?"),
            l("20 días por año, hasta 12 mensualidades", "20 days per year, up to 12 months' pay"),
            l("33 días por año, hasta 24 mensualidades", "33 days per year, up to 24 months' pay"),
            l("12 días por año", "12 days per year"), l("Ninguna", "None"),
            l("Art. 53.1.b ET: 20 días por año de servicio, prorrateando por meses, con un máximo de 12 mensualidades, y 15 días de preaviso.",
                "Art. 53.1.b ET: 20 days per year of service, prorated by months, up to 12 months' pay, plus 15 days' notice.")),
        q(l("Si el despido se declara improcedente, la empresa puede…", "If a dismissal is ruled unfair, the company may…"),
            l("Readmitir al trabajador o pagarle 33 días por año (tope 24 mensualidades)", "Reinstate the employee or pay 33 days per year (cap 24 months)"),
            l("Solo readmitirlo", "Only reinstate them"), l("Pagar 20 días por año", "Pay 20 days per year"), l("No hacer nada", "Do nothing"),
            l("Art. 56.1 ET: la empresa elige en cinco días entre readmitir o indemnizar con 33 días por año de servicio, con un tope de 24 mensualidades.",
                "Art. 56.1 ET: within five days the company chooses between reinstatement or 33 days' pay per year of service, capped at 24 months.")),
        q(l("¿Cuánto preaviso hay que dar en un despido objetivo?", "How much notice is required for an objective dismissal?"),
            l("15 días", "15 days"), l("30 días", "30 days"), l("Ninguno", "None"), l("1 semana", "1 week"),
            l("Art. 53.1.c ET: 15 días; si no se dan, se pagan los salarios de ese periodo.", "Art. 53.1.c ET: 15 days; if not given, the wages for that period are paid.")),
        q(l("¿Qué plazo tiene el trabajador para impugnar un despido?", "How long does an employee have to challenge a dismissal?"),
            l("20 días hábiles", "20 working days"), l("30 días naturales", "30 calendar days"), l("2 meses", "2 months"), l("1 año", "1 year"),
            l("Art. 59.3 ET: 20 días hábiles desde el despido; es un plazo de caducidad.", "Art. 59.3 ET: 20 working days from the dismissal; the deadline cannot be extended.")),
    )

    private fun genSeverance(r: Random): PracticeQuestion {
        val annual = 500L * pick(r, 36, 80)
        val kinds = listOf(
            Triple(20, l("Despido objetivo", "Objective dismissal"), l("20 días por año", "20 days per year")),
            Triple(33, l("Despido improcedente", "Unfair dismissal"), l("33 días por año", "33 days per year")),
            Triple(12, l("Fin de un contrato temporal", "End of a temporary contract"), l("12 días por año", "12 days per year")),
        )
        val k = r.nextInt(3)
        val (days, label, ruleText) = kinds[k]
        val years = if (days == 12) 0 else pick(r, 1, 9)
        val months = if (days == 12) pick(r, 3, 6) else pick(r, 0, 11)
        val service = years + months / 12.0
        val daily = Math.round(annual / 365.0 * 100.0) / 100.0
        val amount = daily * days * service
        val wrong = kinds.filter { it.first != days }.map { cents(daily * it.first * service) } + cents(annual / 12.0 * service)
        val options = moneyOptions(cents(amount), wrong)
        return PracticeQuestion(
            both { lang ->
                val time = if (lang == Lang.ES) (if (years > 0) "$years ${if (years == 1) "año" else "años"} y $months ${if (months == 1) "mes" else "meses"}" else "$months meses")
                else (if (years > 0) "$years ${if (years == 1) "year" else "years"} and $months ${if (months == 1) "month" else "months"}" else "$months months")
                if (lang == Lang.ES) "${label.es}: el trabajador cobraba ${money(cents(annual.toDouble()), lang)} brutos al año (pagas incluidas) y lleva $time en la empresa. ¿Qué indemnización le corresponde? (Salario diario = salario anual / 365; los periodos de menos de un año se prorratean por meses.)"
                else "${label.en}: the employee earned ${money(cents(annual.toDouble()), lang)} gross a year (extra payments included) and has worked $time at the company. What severance is due? (Daily wage = annual wage / 365; periods under a year are prorated by months.)"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: salario diario = ${money(cents(annual.toDouble()), lang)} / 365 = ${money(cents(daily), lang)}; antigüedad = ${num(service, 4, lang)} años. Fórmula: indemnización = salario diario · ${ruleText.es}. Solución: ${money(cents(daily), lang)} · $days · ${num(service, 4, lang)} = ${money(cents(amount), lang)}."
                else "Data: daily wage = ${money(cents(annual.toDouble()), lang)} / 365 = ${money(cents(daily), lang)}; service = ${num(service, 4, lang)} years. Formula: severance = daily wage · ${ruleText.en}. Solution: ${money(cents(daily), lang)} · $days · ${num(service, 4, lang)} = ${money(cents(amount), lang)}."
            },
        )
    }

    private fun genVacationAccrual(r: Random): PracticeQuestion {
        val m = pick(r, 1, 11)
        val ok = 2.5 * m
        val values = mutableListOf(ok)
        for (w in listOf(22.0 * m / 12, 3.0 * m, 2.0 * m, ok + 1, ok - 1)) {
            if (values.size == 4) break
            if (w > 0 && values.none { abs(it - w) < 0.05 }) values.add(w)
        }
        val options = values.map { v -> both { lang -> num(v, 1, lang) + if (lang == Lang.ES) " días naturales" else " calendar days" } }
        return PracticeQuestion(
            both { lang ->
                if (lang == Lang.ES) "Un trabajador deja la empresa tras $m ${if (m == 1) "mes" else "meses"} trabajados este año sin haber cogido vacaciones. Su convenio no mejora el Estatuto. ¿Cuántos días de vacaciones ha generado (que se le pagarán en el finiquito)?"
                else "An employee leaves after $m ${if (m == 1) "month" else "months"} worked this year without taking any holiday. The agreement does not improve the Statute. How many holiday days have they accrued (to be paid in the final settlement)?"
            },
            options, 0,
            both { lang ->
                if (lang == Lang.ES) "Datos: 30 días naturales al año; $m meses trabajados. Fórmula: días = 30 · meses / 12 (2,5 días por mes). Solución: 30 · $m / 12 = ${num(ok, 1, lang)} días."
                else "Data: 30 calendar days a year; $m months worked. Formula: days = 30 · months / 12 (2.5 days per month). Solution: 30 · $m / 12 = ${num(ok, 1, lang)} days."
            },
        )
    }

    // ───────────────────────────── Documentación jurídica y empresarial ─────────────────────────────

    private val companies = listOf(
        q(l("¿Cuál es el capital mínimo de una sociedad limitada desde la Ley Crea y Crece (2022)?", "What is the minimum share capital of an SL since the Crea y Crece Act (2022)?"),
            l("1 €", "€1"), l("3.000 €", "€3,000"), l("60.000 €", "€60,000"), l("6.000 €", "€6,000"),
            l("Art. 4 LSC: 1 €. Mientras no llegue a 3.000 €, debe destinar a reserva legal al menos el 20% del beneficio y, si se liquida, los socios responden de la diferencia hasta 3.000 €.",
                "Art. 4 LSC: €1. Until it reaches €3,000, at least 20% of profit must go to the legal reserve and, on liquidation, partners are liable for the shortfall up to €3,000.")),
        q(l("¿Qué capital mínimo exige una sociedad anónima?", "What minimum share capital does an SA require?"),
            l("60.000 €, desembolsado al menos en un 25%", "€60,000, at least 25% paid up"), l("3.000 €, desembolsado entero", "€3,000, fully paid up"),
            l("1 €", "€1"), l("120.000 €", "€120,000"),
            l("Arts. 4.3 y 79 LSC: 60.000 €, con al menos una cuarta parte del valor de cada acción desembolsada al constituirla.",
                "Arts. 4.3 and 79 LSC: €60,000, with at least a quarter of each share's value paid in on incorporation.")),
        q(l("En una sociedad limitada, los socios responden de las deudas de la sociedad…", "In an SL, partners are liable for the company's debts…"),
            l("Solo hasta lo que aportaron", "Only up to what they contributed"), l("Con todo su patrimonio personal", "With all their personal assets"),
            l("Solo si son administradores", "Only if they are directors"), l("A partes iguales, sin límite", "In equal shares, without limit"),
            l("Responsabilidad limitada: el patrimonio personal de los socios queda a salvo (salvo el caso del capital inferior a 3.000 € o de responsabilidad de los administradores).",
                "Limited liability: partners' personal assets are protected (except the under-€3,000 capital case or directors' liability).")),
        q(l("El capital de una sociedad limitada se divide en…", "An SL's share capital is divided into…"),
            l("Participaciones sociales", "Participations (participaciones sociales)"), l("Acciones", "Shares (acciones)"),
            l("Obligaciones", "Bonds"), l("Cuotas de socio", "Membership dues"),
            l("SL: participaciones, que no pueden cotizar en bolsa y cuya transmisión está limitada. SA: acciones.",
                "SL: participaciones, which cannot be listed and whose transfer is restricted. SA: acciones (shares).")),
        q(l("¿Cuándo adquiere personalidad jurídica una sociedad de capital?", "When does a capital company acquire legal personality?"),
            l("Al inscribirse la escritura en el Registro Mercantil", "When the deed is registered in the Commercial Registry"),
            l("Al firmar los socios un contrato privado", "When the partners sign a private contract"), l("Al pedir el NIF", "When it applies for a tax ID"),
            l("Al abrir una cuenta bancaria", "When it opens a bank account"),
            l("Art. 33 LSC: con la inscripción de la escritura pública de constitución en el Registro Mercantil.",
                "Art. 33 LSC: upon registration of the public deed of incorporation in the Commercial Registry.")),
        q(l("En una sociedad colectiva, los socios responden de las deudas sociales…", "In a general partnership, partners are liable for the company's debts…"),
            l("Personal, ilimitada y solidariamente", "Personally, without limit, jointly and severally"),
            l("Solo hasta lo aportado", "Only up to their contribution"), l("Solo los comanditarios", "Only the limited partners"),
            l("No responden", "They are not liable"),
            l("Es una sociedad personalista: si la sociedad no paga, los socios responden con todo su patrimonio y cada uno por el total.",
                "It is a partnership: if the company does not pay, partners answer with all their assets, each for the whole debt.")),
        q(l("¿Qué órgano gestiona la sociedad y la representa ante terceros?", "Which body manages the company and represents it?"),
            l("El órgano de administración", "The board / directors"), l("La junta general", "The general meeting"),
            l("El Registro Mercantil", "The Commercial Registry"), l("El auditor", "The auditor"),
            l("Los administradores gestionan y representan (art. 209 LSC). La junta general es el órgano en el que los socios deciden los asuntos de su competencia.",
                "Directors manage and represent the company (art. 209 LSC). The general meeting is where partners decide matters within its remit.")),
        q(l("Una sociedad unipersonal debe hacerlo constar…", "A single-member company must state this…"),
            l("En toda su documentación, correspondencia y facturas", "On all its documents, letters and invoices"),
            l("Solo en la escritura", "Only in the deed"), l("Solo en el Registro Mercantil", "Only in the Commercial Registry"), l("En ningún sitio", "Nowhere"),
            l("Art. 13.2 LSC: mientras sea unipersonal, lo indicará en su documentación, correspondencia, notas de pedido y facturas.",
                "Art. 13.2 LSC: while it is single-member, it must state so on its documents, letters, order forms and invoices.")),
    )

    private val annualAccounts = listOf(
        q(l("¿En qué plazo deben formularse las cuentas anuales?", "Within what period must annual accounts be prepared?"),
            l("3 meses desde el cierre", "3 months from year end"), l("6 meses desde el cierre", "6 months from year end"),
            l("1 mes desde el cierre", "1 month from year end"), l("Antes del cierre", "Before year end"),
            l("Art. 253 LSC: los administradores las formulan en los tres meses siguientes al cierre.", "Art. 253 LSC: directors prepare them within three months after year end.")),
        q(l("¿Hasta cuándo puede la junta aprobar las cuentas de un ejercicio cerrado el 31 de diciembre?", "By when can the meeting approve accounts for a year ending 31 December?"),
            l("Hasta el 30 de junio", "By 30 June"), l("Hasta el 31 de marzo", "By 31 March"), l("Hasta el 31 de julio", "By 31 July"),
            l("Hasta el 31 de diciembre", "By 31 December"),
            l("Art. 164 LSC: la junta ordinaria se reúne en los seis primeros meses de cada ejercicio para aprobar las cuentas del anterior.",
                "Art. 164 LSC: the ordinary meeting is held in the first six months of each year to approve the previous year's accounts.")),
        q(l("¿En qué plazo se depositan las cuentas en el Registro Mercantil?", "Within what period are accounts filed with the Commercial Registry?"),
            l("1 mes desde su aprobación", "1 month from approval"), l("3 meses desde su aprobación", "3 months from approval"),
            l("6 meses desde el cierre", "6 months from year end"), l("No es obligatorio", "It is not mandatory"),
            l("Art. 279 LSC: dentro del mes siguiente a la aprobación. Si no se depositan, el registro se cierra para la sociedad y puede haber multas.",
                "Art. 279 LSC: within the month after approval. If not filed, the registry is closed to the company and fines may apply.")),
        q(l("¿Quién formula las cuentas anuales?", "Who prepares the annual accounts?"),
            l("Los administradores", "The directors"), l("La junta general", "The general meeting"), l("El auditor", "The auditor"),
            l("La Agencia Tributaria", "The Tax Agency"),
            l("Formulan los administradores, aprueba la junta, revisa el auditor (si es obligatorio) y se depositan en el Registro Mercantil.",
                "Directors prepare, the meeting approves, the auditor reviews (if required) and they are filed with the Commercial Registry.")),
        q(l("¿Cuánto beneficio hay que destinar a la reserva legal?", "How much profit must go to the legal reserve?"),
            l("El 10%, hasta que llegue al 20% del capital", "10%, until it reaches 20% of capital"),
            l("El 20%, hasta que llegue al 10% del capital", "20%, until it reaches 10% of capital"), l("El 5%, sin límite", "5%, without limit"),
            l("Nada: es voluntaria", "None: it is voluntary"),
            l("Art. 274 LSC: un 10% del beneficio hasta que la reserva legal alcance al menos el 20% del capital social.",
                "Art. 274 LSC: 10% of profit until the legal reserve reaches at least 20% of share capital.")),
        q(l("¿Se pueden repartir dividendos si el patrimonio neto es menor que el capital social?", "Can dividends be paid if equity is below share capital?"),
            l("No", "No"), l("Sí, siempre que haya beneficio", "Yes, as long as there is profit"), l("Sí, si lo aprueba la junta", "Yes, if the meeting approves"),
            l("Sí, pero solo en las SL", "Yes, but only in SLs"),
            l("Art. 273.2 LSC: solo si el patrimonio neto no es, o no pasa a ser por el reparto, inferior al capital social.",
                "Art. 273.2 LSC: only if equity is not, and would not become because of the distribution, lower than share capital.")),
        q(l("¿Qué libros obliga a llevar el Código de Comercio a todo empresario?", "Which books does the Commercial Code require of every business?"),
            l("El libro de inventarios y cuentas anuales y el libro diario", "The inventory and annual accounts book and the journal"),
            l("Solo el libro mayor", "Only the ledger"), l("El libro de actas y el de socios", "The minutes book and members' register"),
            l("Ninguno, si se usa un programa", "None, if software is used"),
            l("Art. 25 C. de c.: inventarios y cuentas anuales, y diario. Las sociedades llevan además el libro de actas y el registro de socios o de acciones nominativas.",
                "Art. 25 Commercial Code: inventory and annual accounts, and journal. Companies also keep a minutes book and a register of members or registered shares.")),
        q(l("¿Cómo y cuándo se legalizan hoy los libros obligatorios?", "How and when are the mandatory books legalised today?"),
            l("Por vía telemática, en los 4 meses siguientes al cierre", "Online, within 4 months after year end"),
            l("En papel, antes de empezar a usarlos", "On paper, before starting to use them"), l("Ante notario, cada mes", "Before a notary, every month"),
            l("No hace falta legalizarlos", "They need not be legalised"),
            l("Art. 18 de la Ley 14/2013: telemáticamente en el Registro Mercantil, dentro de los cuatro meses siguientes al cierre del ejercicio.",
                "Art. 18 Law 14/2013: online at the Commercial Registry, within four months after year end.")),
    )

    private val documents = listOf(
        q(l("¿Cuánto tiempo deben conservarse los libros y documentos contables según el Código de Comercio?", "How long must accounting books and documents be kept under the Commercial Code?"),
            l("6 años desde el último asiento", "6 years from the last entry"), l("4 años", "4 years"), l("10 años", "10 years"),
            l("Hasta que se apruebe la contabilidad", "Until the accounts are approved"),
            l("Art. 30 C. de c.: seis años desde el último asiento. A efectos fiscales, la prescripción general es de cuatro años (art. 66 LGT).",
                "Art. 30 Commercial Code: six years from the last entry. For tax purposes, the general limitation period is four years (art. 66 LGT).")),
        q(l("¿En cuánto tiempo prescribe, en general, el derecho de Hacienda a liquidar un impuesto?", "In general, how long does the Tax Agency have to assess a tax?"),
            l("4 años", "4 years"), l("6 años", "6 years"), l("10 años", "10 years"), l("1 año", "1 year"),
            l("Art. 66 LGT: cuatro años desde que acaba el plazo de presentación de la declaración.", "Art. 66 LGT: four years from the end of the filing period.")),
        q(l("¿Qué dato NO es obligatorio en una factura completa?", "Which item is NOT required on a full invoice?"),
            l("La firma del emisor", "The issuer's signature"), l("El número y la serie", "The number and series"),
            l("El NIF del emisor y del destinatario", "The tax IDs of issuer and recipient"), l("El tipo y la cuota de IVA", "The VAT rate and amount"),
            l("Art. 6 RD 1619/2012: número y serie, fecha, datos y NIF de las partes, descripción, base, tipo y cuota, entre otros. La firma no es obligatoria.",
                "Art. 6 RD 1619/2012: number and series, date, parties' details and tax IDs, description, base, rate and VAT amount, among others. A signature is not required.")),
        q(l("En general, ¿hasta qué importe se puede expedir una factura simplificada (tique)?", "Generally, up to what amount can a simplified invoice (receipt) be issued?"),
            l("400 €, IVA incluido", "€400, VAT included"), l("3.000 € en cualquier caso", "€3,000 in all cases"), l("100 €", "€100"),
            l("No hay límite", "No limit"),
            l("Art. 4 RD 1619/2012: 400 € en general; 3.000 € en ventas al por menor y otros sectores (hostelería, transporte…). También vale para rectificar facturas.",
                "Art. 4 RD 1619/2012: €400 in general; €3,000 for retail and some sectors (hospitality, transport…). It is also allowed for corrective invoices.")),
        q(l("Cuando el cliente es empresario, ¿hasta cuándo hay que expedir la factura?", "When the customer is a business, by when must the invoice be issued?"),
            l("Antes del día 16 del mes siguiente", "Before the 16th of the following month"), l("En el momento de la venta, siempre", "Always at the time of sale"),
            l("Antes de que acabe el trimestre", "Before the quarter ends"), l("En el plazo de un año", "Within a year"),
            l("Art. 11 RD 1619/2012: antes del día 16 del mes siguiente a aquel en que se devengó el IVA.",
                "Art. 11 RD 1619/2012: before the 16th of the month after the VAT became chargeable.")),
        q(l("¿Cuándo se emite una factura rectificativa?", "When is a corrective invoice issued?"),
            l("Cuando la original tiene errores o cambia la base, por ejemplo, por una devolución", "When the original has errors or the base changes, e.g. a return"),
            l("Cada vez que el cliente paga", "Each time the customer pays"), l("Para anular el IVA de cualquier venta", "To cancel VAT on any sale"),
            l("Solo al final del año", "Only at year end"),
            l("Art. 15 RD 1619/2012: errores, requisitos que faltan, devoluciones, descuentos posteriores, impagos… Se numera en una serie propia.",
                "Art. 15 RD 1619/2012: errors, missing details, returns, later discounts, bad debts… It uses its own number series.")),
        q(l("¿Qué documento acredita que se ha entregado la mercancía?", "Which document proves that goods were delivered?"),
            l("El albarán", "The delivery note"), l("El pedido", "The purchase order"), l("El presupuesto", "The quotation"), l("El recibo", "The receipt"),
            l("El albarán acompaña a la mercancía y el cliente lo firma al recibirla; después se factura.", "The delivery note travels with the goods and the customer signs it on receipt; the invoice follows.")),
        q(l("En un pagaré, ¿quién se compromete a pagar?", "In a promissory note, who promises to pay?"),
            l("Quien lo firma (el firmante)", "The person who signs it (the maker)"), l("El banco del beneficiario", "The payee's bank"),
            l("Un tercero llamado librado", "A third party called the drawee"), l("El tenedor", "The holder"),
            l("En el pagaré, el firmante promete pagar. En la letra de cambio, el librador ordena pagar al librado, que se obliga si la acepta.",
                "In a promissory note, the maker promises to pay. In a bill of exchange, the drawer orders the drawee to pay, who is bound once they accept it.")),
    )

    // ───────────────────────────── Catálogo ─────────────────────────────

    val topics: List<PracticeTopic> = listOf(
        PracticeTopic("cyf_pgc", PracticeModule.ACCOUNTING, "📚", l("El PGC y sus cuentas", "The chart of accounts"), pgc, emptyList()),
        PracticeTopic("cyf_iva", PracticeModule.ACCOUNTING, "🧾", l("IVA", "VAT"), vatFixed, listOf(::genVatSettlement, ::genVatBase, ::genVatDiscount)),
        PracticeTopic("cyf_inmov", PracticeModule.ACCOUNTING, "🚐", l("Inmovilizado y amortización", "Fixed assets and depreciation"), fixedAssetsFixed, listOf(::genStraightLine, ::genFirstYear, ::genDisposal)),
        PracticeTopic("gf_cap", PracticeModule.FINANCE, "📈", l("Capitalización simple y compuesta", "Simple and compound interest"), capitalFixed, listOf(::genSimple, ::genCompound, ::genApr, ::genPresentValue)),
        PracticeTopic("gf_desc", PracticeModule.FINANCE, "🏦", l("Descuento y rentas", "Discounting and annuities"), discountFixed, listOf(::genBankDiscount, ::genAnnuityPv, ::genAnnuityFv)),
        PracticeTopic("gf_cred", PracticeModule.FINANCE, "💳", l("Cuentas de crédito y préstamos", "Credit lines and loans"), creditFixed, listOf(::genLoan, ::genCreditLine, ::genCurrentAccount)),
        PracticeTopic("grh_contratos", PracticeModule.HR, "📝", l("Contratos y jornada", "Contracts and working time"), contracts, emptyList()),
        PracticeTopic("grh_nomina", PracticeModule.HR, "💰", l("La nómina", "The payslip"), payrollFixed, listOf(::genBase, ::genEmployeeSs, ::genNetPay)),
        PracticeTopic("grh_extincion", PracticeModule.HR, "🚪", l("Vacaciones y despidos", "Holidays and dismissals"), endingFixed, listOf(::genSeverance, ::genVacationAccrual)),
        PracticeTopic("doc_sociedades", PracticeModule.LEGAL, "🏢", l("Sociedades mercantiles", "Companies"), companies, emptyList()),
        PracticeTopic("doc_cuentas", PracticeModule.LEGAL, "📅", l("Cuentas anuales y plazos", "Annual accounts and deadlines"), annualAccounts, emptyList()),
        PracticeTopic("doc_documentos", PracticeModule.LEGAL, "📄", l("Facturas y documentos", "Invoices and documents"), documents, emptyList()),
    )

    fun topic(id: String): PracticeTopic? = topics.firstOrNull { it.id == id }

    fun topicsOf(module: PracticeModule): List<PracticeTopic> = topics.filter { it.module == module }

    /** Sesión de [SESSION] preguntas: hasta tres fijas y el resto de cálculo, con las opciones barajadas. */
    fun session(topicId: String, random: Random): List<PracticeQuestion> {
        val t = topic(topicId) ?: return emptyList()
        val chosen = mutableListOf<PracticeQuestion>()
        val fixed = t.fixed.shuffled(random)
        if (t.generators.isEmpty()) {
            chosen += fixed.take(SESSION)
        } else {
            chosen += fixed.take(minOf(3, fixed.size))
            var k = 0
            val gens = t.generators.shuffled(random)
            while (chosen.size < SESSION) chosen += gens[k++ % gens.size](random)
        }
        return chosen.shuffled(random).map { shuffle(it, random) }
    }

    private fun shuffle(q: PracticeQuestion, random: Random): PracticeQuestion {
        val order = q.options.indices.shuffled(random)
        return PracticeQuestion(q.text, order.map { q.options[it] }, order.indexOf(q.correct), q.explanation)
    }
}
