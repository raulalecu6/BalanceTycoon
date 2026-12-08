package com.alecu.balancetycoon.core.game

import com.alecu.balancetycoon.core.format.Fmt
import com.alecu.balancetycoon.core.i18n.L
import com.alecu.balancetycoon.core.i18n.Lang
import com.alecu.balancetycoon.core.money.Money

/**
 * Línea de una consulta de asiento: lado, cuenta correcta e importe en puntos básicos de la
 * base (10000 = la base). La línea [REMAINDER] es la que cuadra el asiento.
 */
class EntryLineSpec(val debit: Boolean, val account: String, val bp: Int) {
    companion object {
        const val REMAINDER = -1
    }
}

/** Línea de un asiento ya calculado. */
data class EntryLine(val debit: Boolean, val account: String, val amount: Long)

/**
 * Consulta de asiento completo: el cliente describe una operación y el jugador asigna la cuenta
 * del PGC a cada línea del debe y del haber. Los importes se generan al azar dentro de un margen
 * acorde con el tamaño del cliente. Es la contabilidad del cliente, no la de la gestoría:
 * resolverla solo genera los honorarios de la consulta.
 */
class EntryCaseTemplate(
    override val id: String,
    override val dept: String,
    override val minTier: Int,
    override val emoji: String,
    override val client: L,
    /** Enunciado; {L0}, {L1}… se sustituyen por el importe de cada línea. */
    val statement: L,
    val lines: List<EntryLineSpec>,
    val distractors: List<String>,
    val explanation: L,
    val minEuros: Long,
    val maxEuros: Long,
    val stepEuros: Long,
) : ClientCase {
    init {
        require(lines.count { it.bp == EntryLineSpec.REMAINDER } == 1) { "El asiento $id necesita una única línea de cuadre" }
        require(lines.map { it.account }.toSet().size == lines.size) { "El asiento $id repite una cuenta" }
        require(distractors.none { d -> lines.any { it.account == d } }) { "Un distractor de $id es una cuenta correcta" }
    }

    /** Cuentas entre las que elige el jugador: las correctas y las de distracción. */
    val candidates: List<String> = (lines.map { it.account } + distractors).distinct()

    fun build(base: Long): List<EntryLine> {
        val fixed = lines.map { if (it.bp == EntryLineSpec.REMAINDER) 0L else Money.pct(base, it.bp) }
        var debits = 0L
        var credits = 0L
        lines.forEachIndexed { i, l ->
            if (l.bp != EntryLineSpec.REMAINDER) {
                if (l.debit) debits += fixed[i] else credits += fixed[i]
            }
        }
        return lines.mapIndexed { i, l ->
            val amount = when {
                l.bp != EntryLineSpec.REMAINDER -> fixed[i]
                l.debit -> credits - debits
                else -> debits - credits
            }
            EntryLine(l.debit, l.account, amount)
        }
    }

    fun statementText(base: Long, lang: Lang): String {
        var text = statement.get(lang)
        build(base).forEachIndexed { i, l -> text = text.replace("{L$i}", Fmt.money(l.amount, lang, compact = false)) }
        return text
    }

    /** Base aleatoria redondeada al paso de la plantilla, a partir de un número en [0, 1). */
    fun pickBase(random: Double): Long {
        val steps = (maxEuros - minEuros) / stepEuros
        val k = (random * (steps + 1)).toLong().coerceIn(0, steps)
        return Money.euros(minEuros + k * stepEuros)
    }
}

object EntryCases {
    private const val R = EntryLineSpec.REMAINDER
    private fun d(account: String, bp: Int = 10_000) = EntryLineSpec(true, account, bp)
    private fun h(account: String, bp: Int = 10_000) = EntryLineSpec(false, account, bp)

    private fun e(
        id: String, dept: String, tier: Int, emoji: String, client: String, clientEn: String,
        st: String, stEn: String, lines: List<EntryLineSpec>, distractors: List<String>,
        ex: String, exEn: String, min: Long, max: Long, step: Long,
    ) = EntryCaseTemplate(id, dept, tier, emoji, L(client, clientEn), L(st, stEn), lines, distractors, L(ex, exEn), min, max, step)

    val all: List<EntryCaseTemplate> = listOf(
        // ───────────── Fiscal ─────────────
        e(
            "ef_venta_credito", "fiscal", 0, "📦", "Distribuciones La Veguilla (autónomo)", "Distribuciones La Veguilla (self-employed)",
            "He vendido mercaderías a una tienda por {L1} más {L2} de IVA. Me pagará a 30 días.",
            "I sold goods to a shop for {L1} plus {L2} VAT. They will pay me in 30 days.",
            listOf(d("430", R), h("700"), h("477", 2100)), listOf("572", "705", "472", "400"),
            "La venta de mercaderías se abona en la 700 y el IVA repercutido en la 477. Como el cliente pagará más adelante, el total de la factura queda como derecho de cobro en la 430 Clientes.",
            "The sale of goods is credited to 700 and the output VAT to 477. As the customer will pay later, the invoice total is a receivable in 430 Customers.",
            500, 4_000, 50,
        ),
        e(
            "ef_compra_fruta", "fiscal", 1, "🍎", "Frutas Hermanos Lara (autónomos)", "Frutas Hermanos Lara (self-employed)",
            "Hemos comprado fruta al mayorista por {L0} más {L1} de IVA (4 %). La pagaremos en 30 días.",
            "We bought fruit from the wholesaler for {L0} plus {L1} VAT (4%). We will pay in 30 days.",
            listOf(d("600"), d("472", 400), h("400", R)), listOf("700", "477", "410", "572"),
            "Las compras de mercaderías van a la 600 y el IVA soportado a la 472 (la fruta fresca tributa al 4 %). La deuda con el mayorista, que es un proveedor de mercaderías, se abona en la 400.",
            "Purchases of goods go to 600 and input VAT to 472 (fresh fruit is taxed at 4%). The debt to the wholesaler, a supplier of goods, is credited to 400.",
            400, 3_000, 10,
        ),
        e(
            "ef_profesional", "fiscal", 1, "⚖️", "Cafetería Los Arcos, S.L.", "Cafetería Los Arcos, S.L.",
            "Un abogado nos factura {L0} más {L1} de IVA, con una retención del 15 % de IRPF ({L2}). Le pagamos el resto por banco.",
            "A lawyer invoices us {L0} plus {L1} VAT, with 15% income tax withholding ({L2}). We pay the rest by bank transfer.",
            listOf(d("623"), d("472", 2100), h("4751", 1500), h("572", R)), listOf("629", "473", "477", "410"),
            "Los servicios de un profesional independiente van a la 623. La retención que practicamos no es un gasto ni un descuento: es una deuda con Hacienda (4751) que ingresaremos con el modelo 111.",
            "Services from an independent professional go to 623. The withholding we apply is neither an expense nor a discount: it is a debt to the Tax Agency (4751) paid with form 111.",
            200, 1_500, 10,
        ),
        e(
            "ef_liquidacion_iva", "fiscal", 1, "🧮", "Panadería La Espiga, S.L.", "Panadería La Espiga, S.L.",
            "Cerramos el trimestre con {L0} de IVA repercutido y {L1} de IVA soportado. Registra la liquidación (modelo 303).",
            "We close the quarter with {L0} of output VAT and {L1} of input VAT. Record the VAT return (form 303).",
            listOf(d("477"), h("472", 6_000), h("4750", R)), listOf("4700", "473", "572", "6300"),
            "Se cancelan las dos cuentas de IVA: se carga la 477 por lo repercutido y se abona la 472 por lo soportado. Como la diferencia sale a ingresar, queda como deuda en la 4750 hasta que se paga a Hacienda.",
            "Both VAT accounts are cleared: 477 is debited for output VAT and 472 credited for input VAT. As the difference is payable, it stays as a debt in 4750 until it is paid.",
            1_000, 8_000, 10,
        ),
        e(
            "ef_venta_caja", "fiscal", 1, "🛒", "Supermercados La Despensa, S.L.", "Supermercados La Despensa, S.L.",
            "Hoy la tienda ha vendido alimentos por {L1} más {L2} de IVA (10 %), cobrados en efectivo.",
            "Today the shop sold food for {L1} plus {L2} VAT (10%), paid in cash.",
            listOf(d("570", R), h("700"), h("477", 1_000)), listOf("572", "705", "472", "430"),
            "El cobro en efectivo entra en la caja (570), no en el banco. La venta de mercaderías va a la 700 y el IVA repercutido, a la 477.",
            "Cash takings go to 570 Cash on hand, not to the bank. The sale of goods goes to 700 and the output VAT to 477.",
            300, 2_500, 10,
        ),
        e(
            "ef_pago_202", "fiscal", 3, "🏗️", "Construcciones Alto Guadiana, S.A.", "Construcciones Alto Guadiana, S.A.",
            "Pagamos por banco el pago fraccionado del Impuesto sobre Sociedades de octubre (modelo 202): {L0}.",
            "We pay by bank the October corporate tax instalment (form 202): {L0}.",
            listOf(d("473"), h("572", R)), listOf("4752", "6300", "631", "4751"),
            "Los pagos fraccionados son anticipos del impuesto: se registran como un derecho frente a Hacienda (473) que se descontará al calcular el impuesto del ejercicio.",
            "Instalments are advance payments of the tax: they are recorded as a receivable from the Tax Agency (473) to be deducted when the year's tax is calculated.",
            20_000, 150_000, 100,
        ),

        // ───────────── Laboral ─────────────
        e(
            "el_nomina", "laboral", 2, "💇", "Peluquería Rizos (autónoma con una empleada)", "Peluquería Rizos (self-employed, one employee)",
            "Nómina de la empleada: sueldo bruto de {L0}. La empresa cotiza {L1}; a la trabajadora se le descuenta el 6,50 % de Seguridad Social y {L3} de IRPF. Se pagará el día 5.",
            "Employee payslip: gross salary {L0}. The employer contributes {L1}; the employee has 6.50% social security and {L3} income tax deducted. It will be paid on the 5th.",
            listOf(d("640"), d("642", 3_215), h("476", 3_865), h("4751", 1_200), h("465", R)), listOf("649", "4750", "572", "410"),
            "El sueldo bruto va a la 640 y la cuota de la empresa a la 642. A la 476 se lleva todo lo que se debe a la Seguridad Social (cuota de la empresa y de la trabajadora), a la 4751 la retención de IRPF y a la 465 el líquido que cobrará la empleada.",
            "Gross salary goes to 640 and the employer's contribution to 642. Account 476 holds everything owed to Social Security (employer and employee shares), 4751 the income tax withheld and 465 the net pay owed to the employee.",
            1_200, 2_400, 10,
        ),
        e(
            "el_pago_ss", "laboral", 0, "⚡", "Electricidad Chispa (autónomo)", "Electricidad Chispa (self-employed)",
            "Pagamos por banco los seguros sociales del mes pasado: {L0}.",
            "We pay last month's social security contributions by bank: {L0}.",
            listOf(d("476"), h("572", R)), listOf("642", "640", "4751", "465"),
            "Al contabilizar la nómina, la deuda con la Seguridad Social quedó en la 476. Al pagarla se carga esa cuenta y se abona el banco; el gasto ya se registró en la 642.",
            "When payroll was booked, the debt to Social Security went to 476. Paying it debits that account and credits the bank; the expense was already recorded in 642.",
            300, 1_500, 1,
        ),
        e(
            "el_pago_nomina", "laboral", 1, "🍺", "Bar El Pozo, S.L.", "Bar El Pozo, S.L.",
            "Pagamos por transferencia la nómina del camarero, que quedó pendiente de pago: {L0}.",
            "We pay the waiter's outstanding net salary by transfer: {L0}.",
            listOf(d("465"), h("572", R)), listOf("640", "476", "4751", "570"),
            "El líquido a percibir quedó en la 465 Remuneraciones pendientes de pago. Al pagarlo se cancela esa deuda; el gasto (640) ya se registró con la nómina.",
            "The net pay was left in 465 Salaries payable. Paying it clears that debt; the expense (640) was recorded with the payroll.",
            900, 1_800, 1,
        ),
        e(
            "el_111", "laboral", 2, "🔩", "Talleres Molino Nuevo, S.L.", "Talleres Molino Nuevo, S.L.",
            "Ingresamos en Hacienda las retenciones del trimestre (modelo 111): {L0}.",
            "We pay the quarter's withholdings to the Tax Agency (form 111): {L0}.",
            listOf(d("4751"), h("572", R)), listOf("4750", "473", "476", "642"),
            "Las retenciones practicadas en nóminas y facturas de profesionales se acumulan en la 4751. Al ingresarlas con el modelo 111 se cancela esa deuda.",
            "Withholdings on payslips and professional invoices accumulate in 4751. Paying them with form 111 clears that debt.",
            1_500, 12_000, 1,
        ),

        // ───────────── Contabilidad ─────────────
        e(
            "ec_ordenador", "contable", 0, "🖥️", "Academia Saber Más (autónomo)", "Academia Saber Más (self-employed)",
            "He comprado un ordenador para la academia por {L0} más {L1} de IVA y lo he pagado por transferencia.",
            "I bought a computer for the academy for {L0} plus {L1} VAT and paid by bank transfer.",
            listOf(d("217"), d("472", 2_100), h("572", R)), listOf("629", "602", "216", "477"),
            "Un ordenador que se usará varios años es inmovilizado material: equipos para procesos de información (217). El IVA soportado deducible va a la 472 y el pago por banco se abona en la 572.",
            "A computer used for several years is a fixed asset: IT equipment (217). Deductible input VAT goes to 472 and the bank payment is credited to 572.",
            600, 1_500, 10,
        ),
        e(
            "ec_alquiler", "contable", 1, "🏬", "Floristería Azahar, S.L.", "Floristería Azahar, S.L.",
            "Pagamos por banco el alquiler del local: {L0} más {L1} de IVA. La inmobiliaria nos ha acreditado que no procede retención.",
            "We pay the shop rent by bank: {L0} plus {L1} VAT. The property company has shown that no withholding applies.",
            listOf(d("621"), d("472", 2_100), h("572", R)), listOf("211", "625", "477", "4751"),
            "El alquiler es un gasto de la 621 y el IVA soportado deducible va a la 472. Normalmente se retendría el 19 % (modelo 115), pero hay excepciones, como la de las inmobiliarias que tributan por el epígrafe 861 del IAE.",
            "Rent is an expense in 621 and deductible input VAT goes to 472. Normally 19% would be withheld (form 115), but there are exceptions, such as property companies registered under heading 861 of the business tax.",
            500, 2_500, 10,
        ),
        e(
            "ec_seguro", "contable", 1, "🖨️", "Copistería Rápida, S.L.", "Copistería Rápida, S.L.",
            "Pagamos por banco la prima anual del seguro del local: {L0}. Los seguros están exentos de IVA.",
            "We pay the shop's annual insurance premium by bank: {L0}. Insurance is VAT-exempt.",
            listOf(d("625"), h("572", R)), listOf("472", "621", "629", "626"),
            "Las primas de seguros van a la 625. Como las operaciones de seguro están exentas de IVA (art. 20.Uno.16.º de la Ley del IVA), no hay IVA soportado.",
            "Insurance premiums go to 625. As insurance is VAT-exempt (art. 20.One.16 of the VAT Act), there is no input VAT.",
            200, 1_200, 1,
        ),
        e(
            "ec_alquiler_particular", "contable", 2, "👓", "Óptica Visión Clara, S.L.", "Óptica Visión Clara, S.L.",
            "Pagamos el alquiler del local a su dueña, una particular: {L0} más {L1} de IVA, con una retención del 19 % ({L2}). El resto va por banco.",
            "We pay the shop rent to its owner, a private individual: {L0} plus {L1} VAT, with 19% withholding ({L2}). The rest goes by bank.",
            listOf(d("621"), d("472", 2_100), h("4751", 1_900), h("572", R)), listOf("473", "211", "410", "477"),
            "El gasto de alquiler (621) se registra por el importe íntegro. La retención del 19 % es una deuda con Hacienda (4751) que se ingresa con el modelo 115.",
            "The rent expense (621) is recorded in full. The 19% withholding is a debt to the Tax Agency (4751) paid with form 115.",
            600, 3_000, 10,
        ),
        e(
            "ec_cobro_cliente", "contable", 2, "🧀", "Quesería Campo de Montiel, S.L.", "Quesería Campo de Montiel, S.L.",
            "Un distribuidor nos paga por transferencia una factura que teníamos pendiente de cobro: {L0}.",
            "A distributor pays by transfer an invoice we had outstanding: {L0}.",
            listOf(d("572"), h("430", R)), listOf("400", "700", "570", "477"),
            "La venta y su IVA se registraron al emitir la factura. Ahora solo se cancela el derecho de cobro (430) y entra el dinero en el banco (572).",
            "The sale and its VAT were recorded when the invoice was issued. Now the receivable (430) is cleared and the money reaches the bank (572).",
            2_000, 30_000, 10,
        ),
        e(
            "ec_amortizacion", "contable", 2, "🚐", "Reparto Rápido Mancha, S.L.", "Reparto Rápido Mancha, S.L.",
            "Registra la amortización anual de la furgoneta de reparto: {L0}.",
            "Record the annual depreciation of the delivery van: {L0}.",
            listOf(d("681"), h("2818", R)), listOf("218", "2817", "629", "6300"),
            "La amortización es un gasto (681) y su contrapartida es la amortización acumulada (2818), que resta del valor de la furgoneta en el balance sin modificar la cuenta 218.",
            "Depreciation is an expense (681) and its counterpart is accumulated depreciation (2818), which is deducted from the van's value in the balance sheet without changing account 218.",
            3_000, 9_000, 10,
        ),

        // ───────────── Mercantil ─────────────
        e(
            "em_constitucion", "mercantil", 2, "🧑‍💼", "Emprendedores Nueva Ruta, S.L.", "Emprendedores Nueva Ruta, S.L.",
            "Constituimos la sociedad con un capital de {L0}, que los socios ingresan en la cuenta del banco.",
            "We incorporate the company with share capital of {L0}, which the partners pay into the bank account.",
            listOf(d("572"), h("100", R)), listOf("113", "170", "129", "570"),
            "Las aportaciones de los socios forman el capital social (100). Como el dinero se ingresa en el banco, se carga la 572.",
            "The partners' contributions form the share capital (100). As the money is paid into the bank, 572 is debited.",
            3_000, 60_000, 1_000,
        ),
        e(
            "em_reparto", "mercantil", 3, "🍇", "Bodegas Llano Dorado, S.L.", "Bodegas Llano Dorado, S.L.",
            "La junta acuerda repartir el beneficio de {L0}: {L1} a reserva legal, {L2} a reservas voluntarias y {L3} en dividendos.",
            "The general meeting appropriates the {L0} profit: {L1} to the legal reserve, {L2} to voluntary reserves and {L3} as dividends.",
            listOf(d("129"), h("112", 1_000), h("113", 4_000), h("526", R)), listOf("100", "121", "572", "6300"),
            "El resultado del ejercicio (129) se cancela y se reparte: reserva legal (112), reservas voluntarias (113) y el dividendo, que hasta su pago es una deuda con los socios (526).",
            "The profit for the year (129) is cleared and appropriated: legal reserve (112), voluntary reserves (113) and the dividend, which is a debt to the partners until paid (526).",
            50_000, 400_000, 1_000,
        ),
        e(
            "em_pago_dividendo", "mercantil", 3, "💶", "Distribuciones Mancha Centro, S.L.", "Distribuciones Mancha Centro, S.L.",
            "Pagamos a los socios el dividendo acordado de {L0}, con una retención del 19 % ({L1}).",
            "We pay the partners the agreed dividend of {L0}, with 19% withholding ({L1}).",
            listOf(d("526"), h("4751", 1_900), h("572", R)), listOf("473", "129", "113", "760"),
            "Se cancela la deuda con los socios (526) por el importe bruto. La retención del 19 % es una deuda con Hacienda (4751, modelo 123) y el banco paga el neto.",
            "The debt to the partners (526) is cleared at the gross amount. The 19% withholding is a debt to the Tax Agency (4751, form 123) and the bank pays the net amount.",
            10_000, 200_000, 100,
        ),
        e(
            "em_perdidas", "mercantil", 4, "📉", "Muebles Ribera del Záncara, S.L.", "Muebles Ribera del Záncara, S.L.",
            "Este ejercicio hemos perdido {L0}. La junta acuerda dejar la pérdida pendiente de compensar con beneficios futuros.",
            "We made a loss of {L0} this year. The general meeting decides to carry it forward against future profits.",
            listOf(d("121"), h("129", R)), listOf("113", "112", "678", "100"),
            "La pérdida está en la 129 con saldo deudor. Al aplicarla se lleva a resultados negativos de ejercicios anteriores (121), que se compensarán con beneficios futuros.",
            "The loss sits in 129 with a debit balance. Appropriating it moves it to prior years' losses (121), to be offset against future profits.",
            30_000, 500_000, 1_000,
        ),

        // ───────────── Consultoría ─────────────
        e(
            "ek_prestamo", "consultoria", 3, "🚜", "Agroservicios Llanura, S.L.", "Agroservicios Llanura, S.L.",
            "El banco nos concede un préstamo de {L0} que devolveremos de una sola vez dentro de cinco años. Nos lo ingresa en la cuenta.",
            "The bank grants us a {L0} loan to be repaid in a single payment in five years. It is paid into our account.",
            listOf(d("572"), h("170", R)), listOf("520", "100", "769", "662"),
            "Como se devuelve en más de un año, es una deuda a largo plazo con entidades de crédito (170). Cuando falte menos de un año para el vencimiento, habrá que reclasificarla a la 520.",
            "As it is repaid after more than a year, it is a long-term bank loan (170). When less than a year remains, it must be reclassified to 520.",
            50_000, 600_000, 1_000,
        ),
        e(
            "ek_intereses", "consultoria", 3, "🏦", "Agroservicios Llanura, S.L.", "Agroservicios Llanura, S.L.",
            "El banco nos cobra en la cuenta {L0} de intereses del préstamo.",
            "The bank charges {L0} of loan interest to our account.",
            listOf(d("662"), h("572", R)), listOf("626", "669", "769", "170"),
            "Los intereses de un préstamo son un gasto financiero de la 662. La 626 recoge las comisiones y otros servicios bancarios, que no son intereses.",
            "Loan interest is a finance cost in 662. Account 626 holds bank fees and other banking services, which are not interest.",
            1_000, 30_000, 1,
        ),
        e(
            "ek_is", "consultoria", 4, "🏢", "Constructora Alto Guadiana, S.A.", "Constructora Alto Guadiana, S.A.",
            "El Impuesto sobre Sociedades del ejercicio es de {L0}. Durante el año ya hemos pagado {L1} a cuenta (modelo 202). Registra el impuesto.",
            "Corporate tax for the year is {L0}. We have already paid {L1} on account during the year (form 202). Record the tax.",
            listOf(d("6300"), h("473", 4_000), h("4752", R)), listOf("4750", "631", "129", "472"),
            "El gasto por el impuesto va a la 6300. Se descuentan los pagos a cuenta ya hechos (473) y lo que queda por pagar es una deuda con Hacienda (4752) que se ingresará con el modelo 200.",
            "The tax expense goes to 6300. Payments on account already made (473) are deducted, and the rest is a debt to the Tax Agency (4752) paid with form 200.",
            100_000, 2_000_000, 1_000,
        ),
        e(
            "ek_reclasificacion", "consultoria", 4, "📆", "Energías del Záncara, S.A.", "Energías del Záncara, S.A.",
            "Queda menos de un año para devolver un préstamo de {L0} que teníamos a largo plazo. Reclasifícalo.",
            "Less than a year remains on a {L0} loan we had as long-term. Reclassify it.",
            listOf(d("170"), h("520", R)), listOf("572", "662", "100", "5201"),
            "Las deudas se clasifican por su vencimiento. Cuando falta menos de un año, la deuda pasa de la 170 (largo plazo) a la 520 (corto plazo); no hay movimiento de dinero.",
            "Debts are classified by maturity. When less than a year remains, the debt moves from 170 (long-term) to 520 (short-term); no money changes hands.",
            200_000, 3_000_000, 1_000,
        ),

        // ───────────── Patrimonios ─────────────
        e(
            "ep_acciones", "patrimonios", 4, "📈", "Inversiones Familiares Montalvo, S.L.", "Inversiones Familiares Montalvo, S.L.",
            "Compramos acciones de una empresa cotizada por {L0} para venderlas dentro de unos meses. Pagamos por banco.",
            "We buy shares in a listed company for {L0}, planning to sell them within a few months. We pay by bank.",
            listOf(d("540"), h("572", R)), listOf("260", "100", "760", "520"),
            "Como se compran para venderlas a corto plazo, son inversiones financieras a corto plazo en instrumentos de patrimonio (540).",
            "As they are bought to be sold in the short term, they are short-term equity investments (540).",
            100_000, 5_000_000, 1_000,
        ),
        e(
            "ep_dividendos", "patrimonios", 4, "💰", "Inversiones Familiares Montalvo, S.L.", "Inversiones Familiares Montalvo, S.L.",
            "Cobramos dividendos de esas acciones: {L2} brutos, con una retención del 19 % ({L1}).",
            "We receive dividends on those shares: {L2} gross, with 19% withholding ({L1}).",
            listOf(d("572", R), d("473", 1_900), h("760")), listOf("4751", "769", "700", "540"),
            "El dividendo bruto es un ingreso financiero (760). La retención que nos han practicado es un pago a cuenta de nuestro impuesto (473), no una deuda, y al banco llega el neto.",
            "The gross dividend is finance income (760). The withholding applied to us is a payment on account of our own tax (473), not a debt, and the bank receives the net amount.",
            5_000, 400_000, 100,
        ),
        // ───────────── Básicos para empezar (0.5): dos líneas, sin IVA ─────────────
        e(
            "eb_caja_banco", "contable", 0, "🪙", "Kiosco La Esquina (autónomo)", "Kiosco La Esquina (self-employed)",
            "Saco {L0} del banco para tener cambio en la caja del kiosco.",
            "I withdraw {L0} from the bank to have change in the kiosk's till.",
            listOf(d("570"), h("572", R)), listOf("100", "430", "700", "400"),
            "El dinero pasa del banco (572) a la caja (570): las dos son de activo. Entra en la caja (debe) y sale del banco (haber). No hay gasto ni ingreso: solo cambia de sitio.",
            "The money moves from the bank (572) to the till (570): both are assets. It goes into the till (debit) and out of the bank (credit). No expense or income: it just changes place.",
            50, 500, 10,
        ),
        e(
            "eb_pago_proveedor", "fiscal", 0, "📦", "Ferretería Lucas (autónomo)", "Ferretería Lucas (self-employed)",
            "Pago por transferencia una factura de {L0} que le debía al proveedor de tornillos.",
            "I pay by transfer an invoice of {L0} that I owed the screw supplier.",
            listOf(d("400"), h("572", R)), listOf("600", "410", "430", "570"),
            "La deuda con el proveedor (400) desaparece: se carga en el debe. El dinero sale del banco (572, haber). La compra ya se contabilizó en la 600 cuando llegó la factura.",
            "The debt to the supplier (400) disappears: it is debited. The money leaves the bank (572, credit). The purchase was already recorded in 600 when the invoice arrived.",
            100, 2_000, 10,
        ),
        e(
            "eb_cobro_caja", "contable", 0, "🤝", "Floristería Margarita (autónoma)", "Floristería Margarita (self-employed)",
            "Un cliente me paga en efectivo {L0} de un ramo de boda que me debía.",
            "A customer pays me {L0} in cash for a wedding bouquet they owed me.",
            listOf(d("570"), h("430", R)), listOf("572", "700", "400", "477"),
            "Entra dinero en la caja (570, debe) y desaparece el derecho de cobro sobre el cliente (430, haber). La venta ya se registró en la 700 al hacer la factura.",
            "Cash comes into the till (570, debit) and the receivable from the customer disappears (430, credit). The sale was already recorded in 700 when invoiced.",
            40, 600, 5,
        ),
        // ───────────── Nuevos en la 0.4 ─────────────
        e(
            "ef_material_oficina", "fiscal", 0, "🖇️", "Academia Saber Más, S.L.", "Academia Saber Más, S.L.",
            "Compramos material de oficina (folios y tóner) por {L0} más {L1} de IVA y lo pagamos con la tarjeta de la empresa.",
            "We bought office supplies (paper and toner) for {L0} plus {L1} VAT and paid with the company card.",
            listOf(d("629"), d("472", 2100), h("572", R)), listOf("602", "217", "477", "410"),
            "El material de oficina que se consume enseguida es un gasto de la 629 Otros servicios (el PGC incluye ahí los gastos de oficina). El IVA soportado va a la 472 y el pago con tarjeta sale del banco (572).",
            "Office supplies used up quickly are an expense in 629 Other services (the PGC includes office expenses there). Input VAT goes to 472 and the card payment comes out of the bank (572).",
            50, 600, 5,
        ),
        e(
            "el_formacion", "laboral", 1, "🦺", "Construcciones Lozano, S.L.", "Construcciones Lozano, S.L.",
            "Pagamos por transferencia un curso de prevención de riesgos laborales para la plantilla: {L0} (centro autorizado, exento de IVA).",
            "We paid by transfer for an occupational safety course for the staff: {L0} (approved centre, VAT-exempt).",
            listOf(d("649"), h("572", R)), listOf("623", "640", "472", "629"),
            "La formación del personal es un gasto social de la 649 Otros gastos sociales. La enseñanza en centros autorizados está exenta de IVA, así que no hay 472.",
            "Staff training is an employee benefit expense in 649 Other employee benefits. Teaching at approved centres is VAT-exempt, so there is no 472.",
            200, 3_000, 50,
        ),
        e(
            "el_indemnizacion", "laboral", 2, "🚪", "Muebles Cepeda, S.L.", "Muebles Cepeda, S.L.",
            "Hemos despedido a un trabajador por causas objetivas y hoy le transferimos la indemnización: {L0}.",
            "We dismissed an employee for objective reasons and today we transfer the severance pay: {L0}.",
            listOf(d("641"), h("572", R)), listOf("640", "642", "465", "4751"),
            "La indemnización por despido es un gasto de personal de la 641 Indemnizaciones. En la cuantía legal está exenta de IRPF (art. 7.e de la Ley del IRPF) y no cotiza a la Seguridad Social, así que no hay retención ni cuota.",
            "Severance pay is a personnel expense in 641 Severance. Up to the legal amount it is exempt from income tax (art. 7.e of the Income Tax Act) and not subject to social security, so there is no withholding or contribution.",
            2_000, 20_000, 100,
        ),
        e(
            "ec_luz", "contable", 0, "💡", "Panadería Ortiz (autónoma)", "Panadería Ortiz (self-employed)",
            "Nos cargan en el banco la factura de la luz del obrador: {L0} más {L1} de IVA.",
            "The electricity bill for the bakery is charged to our bank account: {L0} plus {L1} VAT.",
            listOf(d("628"), d("472", 2100), h("572", R)), listOf("621", "629", "477", "626"),
            "La electricidad, el agua y el gas son suministros (628). El IVA de la luz es el 21% y es deducible porque se usa en la actividad. Se paga por domiciliación, así que sale del banco.",
            "Electricity, water and gas are utilities (628). VAT on electricity is 21% and deductible because it is used in the business. It is paid by direct debit, so it comes out of the bank.",
            80, 1_500, 5,
        ),
        e(
            "ec_reparacion_local", "contable", 1, "🔧", "Talleres Hermanos Peinado, S.L.", "Talleres Hermanos Peinado, S.L.",
            "Fontanería Rápida, S.L. nos repara la instalación de agua del taller: {L0} más {L1} de IVA. Le pagaremos a 30 días.",
            "Fontanería Rápida, S.L. repairs our workshop's plumbing: {L0} plus {L1} VAT. We will pay in 30 days.",
            listOf(d("622"), d("472", 2100), h("410", R)), listOf("400", "212", "623", "477"),
            "Una reparación que no alarga la vida útil ni mejora la instalación es un gasto de la 622. Como nos presta un servicio (no nos vende mercaderías), la deuda va a la 410 Acreedores y no a la 400 Proveedores.",
            "A repair that does not extend the useful life or improve the installation is an expense in 622. As it is a service (not a sale of goods), the debt goes to 410 Creditors, not 400 Suppliers.",
            100, 3_000, 10,
        ),
        e(
            "ek_comision", "consultoria", 3, "🏦", "Transportes Mata, S.L.", "Transportes Mata, S.L.",
            "El banco nos cobra en la cuenta {L0} de comisión de mantenimiento.",
            "The bank charges {L0} in maintenance fees to our account.",
            listOf(d("626"), h("572", R)), listOf("662", "669", "629", "472"),
            "Las comisiones son servicios bancarios (626) y están exentas de IVA, por eso no hay 472. No son intereses de deudas (662).",
            "Bank fees are banking services (626) and VAT-exempt, so there is no 472. They are not interest on debts (662).",
            20, 600, 5,
        ),
        e(
            "ek_cuota_prestamo", "consultoria", 4, "📆", "Agroservicios Llanura, S.L.", "Agroservicios Llanura, S.L.",
            "Pagamos la cuota mensual del préstamo: {L0} son devolución de capital y {L1}, intereses. El capital de este año ya estaba reclasificado a corto plazo.",
            "We pay the monthly loan instalment: {L0} is principal and {L1} interest. This year's principal had already been reclassified as short-term.",
            listOf(d("520"), d("662", 1_800), h("572", R)), listOf("170", "669", "626", "129"),
            "La parte de capital reduce la deuda; como ya estaba en el corto plazo, sale de la 520. Los intereses son gasto financiero (662). Todo se paga desde el banco.",
            "The principal reduces the debt; as it was already short-term, it comes out of 520. Interest is a finance cost (662). Everything is paid from the bank.",
            1_000, 20_000, 100,
        ),
        e(
            "ep_venta_acciones", "patrimonios", 4, "📈", "Inversiones Familiares Montalvo, S.L.", "Inversiones Familiares Montalvo, S.L.",
            "Vendemos por {L0} unas acciones de nuestra cartera a corto plazo que nos costaron {L1}.",
            "We sell for {L0} some short-term shares that cost us {L1}.",
            listOf(d("572", R), h("540"), h("766", 2_000)), listOf("760", "769", "700", "666"),
            "Se da de baja la inversión por lo que costó (540) y la diferencia es un beneficio financiero de la 766. La 760 es para los dividendos, no para las ventas, y la 666 recogería una pérdida.",
            "The investment is removed at cost (540) and the difference is a financial gain in 766. 760 is for dividends, not sales, and 666 would hold a loss.",
            2_000, 50_000, 100,
        ),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): EntryCaseTemplate = byId[id] ?: throw IllegalArgumentException("Consulta de asiento desconocida: $id")
    fun find(id: String): EntryCaseTemplate? = byId[id]
}
