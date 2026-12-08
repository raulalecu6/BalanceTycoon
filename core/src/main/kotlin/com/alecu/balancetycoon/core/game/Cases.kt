package com.alecu.balancetycoon.core.game

import com.alecu.balancetycoon.core.i18n.L

/** Datos comunes de cualquier consulta: la pregunta de opción múltiple y la de asiento. */
interface ClientCase {
    val id: String
    val dept: String
    val minTier: Int
    val emoji: String
    val client: L
}

/**
 * Consulta de un cliente. La primera opción de [options] es siempre la correcta; el motor
 * las baraja al crear cada consulta. Los clientes son ficticios.
 */
data class CaseTemplate(
    override val id: String,
    override val dept: String,
    /** Tipo de cliente mínimo (reputación) para que aparezca. */
    override val minTier: Int,
    override val emoji: String,
    override val client: L,
    val question: L,
    val options: List<L>,
    val explanation: L,
) : ClientCase {
    init {
        require(options.size == 4) { "La consulta $id debe tener cuatro opciones" }
    }
}

object Cases {
    private fun c(
        id: String, dept: String, tier: Int, emoji: String, client: String, clientEn: String,
        q: String, qEn: String, options: List<Pair<String, String>>, ex: String, exEn: String,
    ) = CaseTemplate(id, dept, tier, emoji, L(client, clientEn), L(q, qEn), options.map { L(it.first, it.second) }, L(ex, exEn))

    val all: List<CaseTemplate> = listOf(
        // ───────────── Fiscal ─────────────
        c(
            "f_reparacion", "fiscal", 0, "🔧", "Fontanería Manantial (autónomo)", "Fontanería Manantial (self-employed)",
            "He arreglado una avería en las oficinas de una empresa por 200 €. ¿Qué IVA pongo en la factura?",
            "I fixed a leak at a company's offices for €200. Which VAT rate goes on the invoice?",
            listOf("21% (tipo general)" to "21% (standard rate)", "10% (tipo reducido)" to "10% (reduced rate)", "4% (superreducido)" to "4% (super-reduced rate)", "Exenta de IVA" to "VAT-exempt"),
            "Las reparaciones tributan al tipo general del 21%. El 10% solo se aplica a ciertas obras de renovación y reparación de viviendas de particulares, y con requisitos (art. 91.Uno.2.10.º de la Ley del IVA).",
            "Repairs are taxed at the standard 21% rate. The 10% rate only applies to certain renovation and repair work on private homes, subject to conditions (art. 91.One.2.10 of the VAT Act).",
        ),
        c(
            "f_pan", "fiscal", 0, "🥖", "Horno San Isidro (autónoma)", "Horno San Isidro (self-employed)",
            "Vendo barras de pan común en mi horno. ¿Qué IVA aplico?",
            "I sell ordinary loaves of bread. Which VAT rate applies?",
            listOf("4% (superreducido)" to "4% (super-reduced)", "10% (reducido)" to "10% (reduced)", "21% (general)" to "21% (standard)", "Exento" to "Exempt"),
            "El pan común, las harinas panificables, la leche o los huevos son bienes de primera necesidad y tributan al 4% (art. 91.Dos.1 de la Ley del IVA).",
            "Ordinary bread, bread flour, milk and eggs are basic necessities taxed at 4% (art. 91.Two.1 of the VAT Act).",
        ),
        c(
            "f_130", "fiscal", 0, "🎨", "Lucía Sevilla, diseñadora gráfica", "Lucía Sevilla, graphic designer",
            "Estoy en estimación directa. ¿Qué modelo presento cada trimestre para el pago fraccionado del IRPF?",
            "I'm under the direct assessment method. Which form do I file each quarter for my income tax instalment?",
            listOf("Modelo 130" to "Form 130", "Modelo 303" to "Form 303", "Modelo 111" to "Form 111", "Modelo 200" to "Form 200"),
            "El 130 es el pago fraccionado del IRPF de los autónomos en estimación directa: el 20% del rendimiento neto acumulado del año, menos las retenciones y los pagos anteriores. No hay que presentarlo si al menos el 70% de los ingresos del año anterior tuvieron retención. El 303 es el IVA, el 111 las retenciones practicadas y el 200 el Impuesto sobre Sociedades.",
            "Form 130 is the income tax instalment for self-employed people under direct assessment: 20% of the year's cumulative net profit, minus withholdings and earlier instalments. It is not required if at least 70% of last year's income was subject to withholding. Form 303 is VAT, 111 is withholdings made and 200 is corporate tax.",
        ),
        c(
            "f_plazo", "fiscal", 0, "🚲", "Bicicletas Pedalea (autónomo)", "Bicicletas Pedalea (self-employed)",
            "¿Hasta qué día puedo presentar el IVA del primer trimestre?",
            "What is the last day to file my first-quarter VAT return?",
            listOf("20 de abril" to "20 April", "30 de abril" to "30 April", "31 de marzo" to "31 March", "20 de mayo" to "20 May"),
            "Las autoliquidaciones trimestrales (303, 130, 111, 115) se presentan del 1 al 20 del mes siguiente al trimestre. La excepción es el cuarto trimestre, que llega hasta el 30 de enero. Si se domicilia el pago, el plazo termina unos días antes.",
            "Quarterly returns (303, 130, 111, 115) are filed from the 1st to the 20th of the month after the quarter. The exception is Q4, which runs until 30 January. If payment is by direct debit, the deadline is a few days earlier.",
        ),
        c(
            "f_retencion", "fiscal", 0, "📐", "Elena Ruiz, arquitecta técnica", "Elena Ruiz, building surveyor",
            "Facturo 1.000 € a una constructora. Llevo cinco años de alta. ¿Qué retención de IRPF aplico?",
            "I'm invoicing a builder €1,000. I've been registered for five years. What income tax withholding applies?",
            listOf("15%" to "15%", "7%" to "7%", "19%" to "19%", "Ninguna" to "None"),
            "Los profesionales aplican una retención del 15% cuando facturan a empresas o autónomos. El 7% solo vale para el año de inicio de la actividad y los dos siguientes. El 19% corresponde a alquileres y rendimientos del capital.",
            "Professionals apply 15% withholding when invoicing businesses or self-employed clients. The 7% rate only applies in the first year of activity and the two following years. 19% is for rent and investment income.",
        ),
        c(
            "f_hosteleria", "fiscal", 1, "🍺", "Bar El Pozo", "Bar El Pozo",
            "¿Qué IVA llevan los menús del día que servimos en el bar?",
            "Which VAT rate applies to the set lunch menus we serve?",
            listOf("10%" to "10%", "21%" to "21%", "4%" to "4%", "Exento" to "Exempt"),
            "Los servicios de hostelería y restauración tributan al tipo reducido del 10% (art. 91.Uno.2.2.º de la Ley del IVA).",
            "Hospitality and catering services are taxed at the reduced 10% rate (art. 91.One.2.2 of the VAT Act).",
        ),
        c(
            "f_recargo", "fiscal", 1, "👗", "Boutique Azafrán (comerciante persona física)", "Boutique Azafrán (sole trader)",
            "Tengo una tienda de ropa y vendo al público. ¿Qué régimen de IVA me corresponde?",
            "I run a clothes shop selling to the public. Which VAT scheme applies to me?",
            listOf("Recargo de equivalencia" to "Equivalence surcharge scheme", "Régimen simplificado (módulos)" to "Simplified (flat-rate) scheme", "Régimen general con el 303 trimestral" to "General scheme with quarterly 303", "Exenta de IVA" to "VAT-exempt"),
            "Los comerciantes minoristas personas físicas están obligatoriamente en el recargo de equivalencia: sus proveedores les cobran el IVA más un recargo (el 5,2% cuando el IVA es del 21%) y ellos no presentan el 303 por esa actividad.",
            "Retailers who are individuals must use the equivalence surcharge scheme: suppliers charge them VAT plus a surcharge (5.2% when VAT is 21%) and they do not file form 303 for that activity.",
        ),
        c(
            "f_347", "fiscal", 2, "🔩", "Talleres Molino Nuevo, S.L.", "Talleres Molino Nuevo, S.L.",
            "Este año hemos comprado 9.000 € a un mismo proveedor. ¿Qué declaración informativa lo recoge?",
            "This year we bought €9,000 from a single supplier. Which information return reports it?",
            listOf("Modelo 347" to "Form 347", "Modelo 349" to "Form 349", "Modelo 390" to "Form 390", "Modelo 190" to "Form 190"),
            "El 347 declara las operaciones con un mismo tercero que superan 3.005,06 € en el año, IVA incluido, y se presenta en febrero. El 349 es para operaciones intracomunitarias, el 390 es el resumen anual del IVA y el 190, el de las retenciones.",
            "Form 347 reports dealings with any single party above €3,005.06 a year, VAT included, and is filed in February. Form 349 covers intra-EU transactions, 390 is the annual VAT summary and 190 the annual withholding summary.",
        ),
        c(
            "f_intracomunitaria", "fiscal", 2, "🧀", "Quesería Campo de Montiel, S.L.", "Quesería Campo de Montiel, S.L.",
            "Vendemos quesos a un distribuidor de Francia con NIF-IVA europeo válido. ¿Cómo facturamos el IVA?",
            "We sell cheese to a French distributor with a valid EU VAT number. How do we handle VAT on the invoice?",
            listOf(
                "Exenta (entrega intracomunitaria) y se declara en el 349" to "Exempt (intra-EU supply), reported on form 349",
                "Con el IVA español, como una venta nacional" to "Spanish VAT, like a domestic sale",
                "Con el IVA francés" to "French VAT",
                "Con el 21% por ser una exportación" to "21% because it is an export",
            ),
            "Las entregas a empresarios de otro país de la UE identificados a efectos de IVA están exentas en España (art. 25 de la Ley del IVA): el comprador autoliquida el IVA en su país. Hay que comprobar el NIF-IVA en el censo VIES y declarar la operación en el modelo 349.",
            "Supplies to VAT-registered businesses in another EU country are exempt in Spain (art. 25 of the VAT Act): the buyer self-assesses VAT at home. The VAT number must be checked on VIES and the sale reported on form 349.",
        ),
        c(
            "f_gran_empresa", "fiscal", 3, "🚚", "Transportes Vía Pecuaria, S.A.", "Transportes Vía Pecuaria, S.A.",
            "El año pasado superamos los 6 millones de euros de facturación. ¿Cómo cambia la presentación del IVA?",
            "Last year our turnover exceeded €6 million. How does VAT filing change?",
            listOf("Pasa a ser mensual y hay que llevar el SII" to "It becomes monthly and SII is mandatory", "Sigue siendo trimestral" to "It stays quarterly", "Pasa a ser anual" to "It becomes annual", "Deja de presentarse" to "No more returns"),
            "Con un volumen de operaciones superior a 6.010.121,04 € la empresa es gran empresa a efectos del IVA: autoliquida cada mes y debe llevar el Suministro Inmediato de Información (SII), que envía los registros de facturas a la AEAT en cuatro días.",
            "With turnover above €6,010,121.04 the company is a large business for VAT: it files monthly and must use Immediate Supply of Information (SII), sending invoice records to the Tax Agency within four days.",
        ),
        c(
            "f_202", "fiscal", 3, "🏗️", "Construcciones Alto Guadiana, S.A.", "Construcciones Alto Guadiana, S.A.",
            "¿En qué meses hay que presentar los pagos fraccionados del Impuesto sobre Sociedades (modelo 202)?",
            "In which months are the corporate tax instalments (form 202) filed?",
            listOf("Abril, octubre y diciembre" to "April, October and December", "Cada trimestre, como el IVA" to "Every quarter, like VAT", "Solo en julio" to "Only in July", "Enero, abril, julio y octubre" to "January, April, July and October"),
            "El modelo 202 se presenta del 1 al 20 de abril, octubre y diciembre. Son pagos a cuenta del impuesto, que se liquida definitivamente en julio con el modelo 200.",
            "Form 202 is filed from the 1st to the 20th of April, October and December. These are payments on account of the tax, which is settled in July with form 200.",
        ),

        // ───────────── Laboral ─────────────
        c(
            "l_111", "laboral", 0, "💇", "Peluquería Rizos (autónoma con una empleada)", "Peluquería Rizos (self-employed, one employee)",
            "¿Con qué modelo ingreso cada trimestre las retenciones de IRPF de la nómina de mi empleada?",
            "Which form do I use each quarter to pay the income tax withheld from my employee's payslips?",
            listOf("Modelo 111" to "Form 111", "Modelo 115" to "Form 115", "Modelo 130" to "Form 130", "Modelo 303" to "Form 303"),
            "El 111 recoge las retenciones del trabajo y de los profesionales. El 115 es para las retenciones de alquileres, el 130 para el pago fraccionado del propio autónomo y el 303 para el IVA.",
            "Form 111 covers withholdings on wages and professional fees. Form 115 is for rent withholdings, 130 for the self-employed person's own instalment and 303 for VAT.",
        ),
        c(
            "l_alta", "laboral", 0, "⚡", "Electricidad Chispa (autónomo)", "Electricidad Chispa (self-employed)",
            "Voy a contratar a un ayudante. ¿Cuándo hay que darle de alta en la Seguridad Social?",
            "I'm hiring an assistant. When must I register him with Social Security?",
            listOf("Antes de que empiece a trabajar" to "Before he starts working", "En los tres días siguientes" to "Within three days", "Durante el primer mes" to "During the first month", "Al final del trimestre" to "At the end of the quarter"),
            "El alta debe comunicarse antes de que el trabajador empiece a prestar servicios. No hacerlo es una infracción grave según la Ley de Infracciones y Sanciones en el Orden Social.",
            "Registration must be made before the employee starts work. Failing to do so is a serious offence under the Spanish Labour Infringements and Sanctions Act.",
        ),
        c(
            "l_642", "laboral", 1, "☕", "Cafetería Los Arcos", "Cafetería Los Arcos",
            "En la nómina del camarero, ¿a qué cuenta va la cuota que paga la empresa a la Seguridad Social?",
            "In the waiter's payroll entry, which account records the employer's Social Security contribution?",
            listOf("642 Seguridad Social a cargo de la empresa" to "642 Employer social security", "640 Sueldos y salarios" to "640 Wages and salaries", "476 Organismos de la Seguridad Social, acreedores" to "476 Social Security payable", "465 Remuneraciones pendientes de pago" to "465 Salaries payable"),
            "La cuota patronal es un gasto de personal (642). La 476 recoge la deuda con la Seguridad Social (cuota patronal más la del trabajador) hasta que se paga, y la 640 el salario bruto.",
            "The employer's contribution is a personnel expense (642). Account 476 holds the debt to Social Security (employer plus employee share) until paid, and 640 the gross salary.",
        ),
        c(
            "l_465", "laboral", 1, "🍞", "Panadería La Espiga, S.L.", "Panadería La Espiga, S.L.",
            "La nómina de enero ya está contabilizada y se pagará el día 5. ¿Qué cuenta recoge el líquido a percibir hasta entonces?",
            "January's payroll is booked and will be paid on the 5th. Which account holds the net pay until then?",
            listOf("465 Remuneraciones pendientes de pago" to "465 Salaries payable", "640 Sueldos y salarios" to "640 Wages and salaries", "4751 H.P., acreedora por retenciones practicadas" to "4751 Withholdings payable", "476 Organismos de la S.S., acreedores" to "476 Social Security payable"),
            "El líquido a percibir es una deuda con el trabajador: se abona en la 465 al contabilizar la nómina y se carga cuando se paga por el banco.",
            "Net pay is a debt to the employee: it is credited to 465 when payroll is booked and debited when paid from the bank.",
        ),
        c(
            "l_temporal", "laboral", 2, "🏭", "Cooperativa Vinícola La Mancha", "Cooperativa Vinícola La Mancha",
            "Termina el contrato temporal por circunstancias de la producción de un operario. ¿Qué indemnización le corresponde?",
            "A temporary contract due to production needs is ending. What severance is the worker owed?",
            listOf("12 días de salario por año trabajado" to "12 days' pay per year worked", "Ninguna" to "None", "20 días por año" to "20 days per year", "33 días por año" to "33 days per year"),
            "Al terminar un contrato temporal el trabajador tiene derecho a 12 días de salario por año de servicio (art. 49.1.c del Estatuto de los Trabajadores), salvo en los contratos formativos y en los de sustitución.",
            "When a temporary contract ends the worker is entitled to 12 days' pay per year of service (art. 49.1.c of the Workers' Statute), except for training and substitution contracts.",
        ),
        c(
            "l_jornada", "laboral", 3, "⏱️", "Bodegas Llano Dorado, S.L.", "Bodegas Llano Dorado, S.L.",
            "¿Es obligatorio registrar cada día la jornada de los trabajadores?",
            "Do we have to record our employees' working hours every day?",
            listOf("Sí, con la hora de inicio y de fin, y guardarlo cuatro años" to "Yes, with start and finish times, kept for four years", "Solo de quienes hacen horas extra" to "Only for those working overtime", "No, basta con el contrato" to "No, the contract is enough", "Solo en empresas de más de 50 trabajadores" to "Only in companies with over 50 staff"),
            "Desde 2019, el art. 34.9 del Estatuto de los Trabajadores obliga a registrar cada día el inicio y el fin de la jornada de toda la plantilla y a conservar los registros durante cuatro años, a disposición de los trabajadores y de la Inspección de Trabajo.",
            "Since 2019, art. 34.9 of the Workers' Statute requires daily records of start and finish times for all staff, kept for four years and available to employees and the Labour Inspectorate.",
        ),
        c(
            "l_cotizaciones", "laboral", 3, "🍷", "Bodegas Llano Dorado, S.L.", "Bodegas Llano Dorado, S.L.",
            "¿Hasta cuándo podemos ingresar las cotizaciones a la Seguridad Social de las nóminas de marzo?",
            "What is the deadline to pay Social Security contributions for March's payroll?",
            listOf("Hasta el 30 de abril (último día del mes siguiente)" to "30 April (last day of the following month)", "Hasta el 20 de abril" to "20 April", "Hasta el 31 de marzo" to "31 March", "Hasta el 20 de julio" to "20 July"),
            "Las cuotas de cada mes se ingresan dentro del mes natural siguiente. Fuera de plazo se aplican recargos del 10% o del 20%, según el retraso.",
            "Each month's contributions are paid within the following calendar month. Late payment carries surcharges of 10% or 20% depending on the delay.",
        ),
        c(
            "l_190", "laboral", 4, "🏦", "Grupo Alimentario Meseta, S.A.", "Grupo Alimentario Meseta, S.A.",
            "¿Qué modelo resume cada año todas las retenciones de nóminas y profesionales?",
            "Which form summarises all withholdings on wages and professional fees each year?",
            listOf("Modelo 190" to "Form 190", "Modelo 180" to "Form 180", "Modelo 193" to "Form 193", "Modelo 390" to "Form 390"),
            "El 190 es el resumen anual del 111 y se presenta en enero. El 180 resume las retenciones de alquileres (115), el 193 las del capital mobiliario (123) y el 390 es el resumen anual del IVA.",
            "Form 190 is the annual summary of form 111, filed in January. Form 180 summarises rent withholdings (115), 193 investment income withholdings (123) and 390 is the annual VAT summary.",
        ),

        // ───────────── Contabilidad ─────────────
        c(
            "c_217", "contable", 0, "🖥️", "Academia Saber Más (autónomo)", "Academia Saber Más (self-employed)",
            "He comprado un ordenador para la academia por 900 €. ¿En qué cuenta lo registro?",
            "I bought a computer for the academy for €900. Which account do I use?",
            listOf("217 Equipos para procesos de información" to "217 IT equipment", "629 Otros servicios" to "629 Other services", "216 Mobiliario" to "216 Furniture", "602 Compras de otros aprovisionamientos" to "602 Purchases of other supplies"),
            "Un ordenador que se usará varios años es inmovilizado material: equipos para procesos de información (217). Se amortiza a lo largo de su vida útil en lugar de llevarse entero a gastos.",
            "A computer used for several years is property, plant and equipment: IT equipment (217). It is depreciated over its useful life instead of being expensed at once.",
        ),
        c(
            "c_628", "contable", 0, "💡", "Floristería Azahar", "Floristería Azahar",
            "¿En qué cuenta va la factura de la luz de la tienda?",
            "Which account records the shop's electricity bill?",
            listOf("628 Suministros" to "628 Utilities", "622 Reparaciones y conservación" to "622 Repairs and maintenance", "621 Arrendamientos y cánones" to "621 Rent and royalties", "602 Compras de otros aprovisionamientos" to "602 Purchases of other supplies"),
            "La luz es un suministro (628), igual que el agua o el gas: algo que se consume y no se puede almacenar.",
            "Electricity is a utility (628), like water or gas: it is consumed and cannot be stored.",
        ),
        c(
            "c_216", "contable", 1, "🪑", "Bar El Pozo", "Bar El Pozo",
            "Hemos comprado mesas y sillas para la terraza por 2.400 €. ¿En qué cuenta van?",
            "We bought tables and chairs for the terrace for €2,400. Which account?",
            listOf("216 Mobiliario" to "216 Furniture", "213 Maquinaria" to "213 Machinery", "629 Otros servicios" to "629 Other services", "600 Compras de mercaderías" to "600 Purchases of goods for resale"),
            "Las mesas y sillas que se usarán varios años son mobiliario (216), inmovilizado material. No son mercaderías (600), porque el bar no las compra para venderlas.",
            "Tables and chairs used for several years are furniture (216), a fixed asset. They are not goods for resale (600), because the bar does not buy them to sell.",
        ),
        c(
            "c_coeficiente", "contable", 1, "🖨️", "Copistería Rápida", "Copistería Rápida",
            "¿Cuál es el coeficiente máximo de amortización de los equipos informáticos en la tabla del Impuesto sobre Sociedades?",
            "What is the maximum depreciation rate for IT equipment in the corporate tax table?",
            listOf("25%" to "25%", "10%" to "10%", "33%" to "33%", "50%" to "50%"),
            "La tabla del art. 12.1.a) de la Ley del Impuesto sobre Sociedades fija para los equipos para procesos de información un coeficiente máximo del 25% y un periodo máximo de ocho años. Las aplicaciones informáticas tienen un 33%.",
            "The table in art. 12.1.a of the Corporate Tax Act sets a maximum rate of 25% and a maximum period of eight years for IT equipment. Software has 33%.",
        ),
        c(
            "c_622", "contable", 2, "🔧", "Talleres Molino Nuevo, S.L.", "Talleres Molino Nuevo, S.L.",
            "Una reparación devuelve el elevador a su estado normal, sin mejorarlo. ¿Cómo se registra?",
            "A repair restores the car lift to normal working order without improving it. How is it recorded?",
            listOf("Gasto en la 622 Reparaciones y conservación" to "Expense in 622 Repairs and maintenance", "Mayor valor de la 213 Maquinaria" to "Added to 213 Machinery", "623 Servicios de profesionales independientes" to "623 Independent professional services", "678 Gastos excepcionales" to "678 Exceptional expenses"),
            "Una reparación que solo mantiene el bien es un gasto del ejercicio (622). Solo aumenta el valor del inmovilizado si alarga su vida útil o mejora su capacidad o productividad.",
            "A repair that only maintains the asset is an expense of the year (622). It is capitalised only if it extends the useful life or improves capacity or productivity.",
        ),
        c(
            "c_formular", "contable", 2, "📊", "Quesería Campo de Montiel, S.L.", "Quesería Campo de Montiel, S.L.",
            "Cerramos el ejercicio el 31 de diciembre. ¿De qué plazo disponen los administradores para formular las cuentas anuales?",
            "Our year ends on 31 December. How long do the directors have to prepare the annual accounts?",
            listOf("Tres meses" to "Three months", "Un mes" to "One month", "Seis meses" to "Six months", "Un año" to "One year"),
            "Art. 253 de la Ley de Sociedades de Capital: tres meses desde el cierre. Después, la junta las aprueba en los seis primeros meses del ejercicio (art. 164) y se depositan en el Registro Mercantil en el mes siguiente a la aprobación (art. 279).",
            "Art. 253 of the Companies Act: three months from year end. The general meeting then approves them within the first six months (art. 164) and they are filed with the Companies Registry within a month of approval (art. 279).",
        ),
        c(
            "c_conservar", "contable", 2, "🗄️", "Cooperativa Vinícola La Mancha", "Cooperativa Vinícola La Mancha",
            "¿Cuánto tiempo hay que conservar los libros, la correspondencia y los justificantes?",
            "How long must the books, correspondence and supporting documents be kept?",
            listOf("Seis años desde el último asiento" to "Six years from the last entry", "Cuatro años" to "Four years", "Dos años" to "Two years", "Diez años" to "Ten years"),
            "El art. 30 del Código de Comercio obliga a conservarlos seis años desde el último asiento. A efectos fiscales la prescripción general es de cuatro años, pero se aplica el plazo mercantil, que es más largo.",
            "Art. 30 of the Commercial Code requires keeping them for six years from the last entry. The general tax limitation period is four years, but the longer commercial period applies.",
        ),
        c(
            "c_deposito", "contable", 3, "🚛", "Transportes Vía Pecuaria, S.A.", "Transportes Vía Pecuaria, S.A.",
            "La junta aprobó las cuentas el 25 de junio. ¿Hasta cuándo hay que depositarlas en el Registro Mercantil?",
            "The general meeting approved the accounts on 25 June. When must they be filed with the Companies Registry?",
            listOf("Hasta el 25 de julio (un mes)" to "By 25 July (one month)", "Hasta el 31 de diciembre" to "By 31 December", "Hasta el 30 de septiembre" to "By 30 September", "No hace falta depositarlas" to "They need not be filed"),
            "Art. 279 de la Ley de Sociedades de Capital: dentro del mes siguiente a la aprobación. Si no se depositan, el Registro cierra la hoja registral de la sociedad y puede imponer multas.",
            "Art. 279 of the Companies Act: within one month of approval. If they are not filed, the Registry blocks the company's record and fines may be imposed.",
        ),
        c(
            "c_libros", "contable", 3, "📚", "Construcciones Alto Guadiana, S.A.", "Construcciones Alto Guadiana, S.A.",
            "¿Qué libros obliga a llevar el Código de Comercio a todo empresario?",
            "Which books does the Commercial Code require every business to keep?",
            listOf("Libro de Inventarios y Cuentas anuales y libro Diario" to "Inventory and Annual Accounts book and Journal", "Solo el libro Mayor" to "Only the General Ledger", "Libro Diario y libro Mayor" to "Journal and General Ledger", "Libro de caja y libro de bancos" to "Cash book and bank book"),
            "Art. 25 del Código de Comercio: el libro de Inventarios y Cuentas anuales y el libro Diario. Las sociedades llevan además el libro de actas y, la S.L., el libro registro de socios. El Mayor es útil, pero no es obligatorio.",
            "Art. 25 of the Commercial Code: the Inventory and Annual Accounts book and the Journal. Companies also keep a minute book and limited companies a register of members. The General Ledger is useful but not mandatory.",
        ),
        c(
            "c_legalizar", "contable", 4, "🏦", "Grupo Alimentario Meseta, S.A.", "Grupo Alimentario Meseta, S.A.",
            "¿En qué plazo hay que legalizar telemáticamente los libros en el Registro Mercantil?",
            "Within what period must the books be legalised electronically at the Companies Registry?",
            listOf("Cuatro meses desde el cierre del ejercicio" to "Four months from year end", "Un mes desde el cierre" to "One month from year end", "Seis meses" to "Six months", "Antes de empezar el ejercicio" to "Before the year starts"),
            "Art. 18 de la Ley 14/2013, de apoyo a los emprendedores: los libros obligatorios se legalizan por vía telemática dentro de los cuatro meses siguientes al cierre del ejercicio.",
            "Art. 18 of Law 14/2013 on entrepreneurs: mandatory books are legalised electronically within four months of year end.",
        ),

        // ───────────── Mercantil ─────────────
        c(
            "m_capital_sl", "mercantil", 2, "🧑‍💼", "Emprendedores Nueva Ruta", "Emprendedores Nueva Ruta",
            "Queremos constituir una sociedad limitada. ¿Cuál es el capital mínimo desde la Ley Crea y Crece?",
            "We want to set up a limited company. What is the minimum share capital since the 2022 Crea y Crece Act?",
            listOf("1 €" to "€1", "3.000 €" to "€3,000", "60.000 €" to "€60,000", "6.000 €" to "€6,000"),
            "Desde la Ley 18/2022 el capital mínimo de la S.L. es de 1 €. Mientras no llegue a 3.000 €, la sociedad debe destinar al menos el 20% del beneficio a reserva legal y, si se liquida sin bienes suficientes, los socios responden solidariamente de la diferencia hasta 3.000 €.",
            "Since Law 18/2022 the minimum capital of an S.L. is €1. Until it reaches €3,000, at least 20% of profit must go to the legal reserve and, if the company is wound up without enough assets, the members are jointly liable for the shortfall up to €3,000.",
        ),
        c(
            "m_capital_sa", "mercantil", 2, "🏗️", "Inversores del Guadiana", "Inversores del Guadiana",
            "¿Qué capital mínimo necesita una sociedad anónima y cuánto hay que desembolsar al constituirla?",
            "What minimum capital does a public limited company (S.A.) need, and how much must be paid up at incorporation?",
            listOf("60.000 €, desembolsado al menos en un 25%" to "€60,000, at least 25% paid up", "3.000 € íntegramente desembolsados" to "€3,000 fully paid up", "120.000 € al 50%" to "€120,000, 50% paid up", "1 €, como la S.L." to "€1, like an S.L."),
            "Arts. 4.3 y 79 de la Ley de Sociedades de Capital: la S.A. necesita 60.000 € de capital y cada acción debe estar desembolsada al menos en una cuarta parte al constituirse. El resto son dividendos pasivos que los accionistas aportan después.",
            "Arts. 4.3 and 79 of the Companies Act: an S.A. needs €60,000 of capital and each share must be at least one quarter paid up at incorporation. The rest is called up from shareholders later.",
        ),
        c(
            "m_reserva", "mercantil", 3, "🍇", "Bodegas Llano Dorado, S.L.", "Bodegas Llano Dorado, S.L.",
            "Hemos ganado 100.000 € y el capital es de 50.000 €, sin reservas. ¿Qué parte debe ir a la reserva legal?",
            "We made €100,000 profit with €50,000 of capital and no reserves. How much must go to the legal reserve?",
            listOf("10.000 € (el 10% del beneficio)" to "€10,000 (10% of profit)", "20.000 € (el 20% del beneficio)" to "€20,000 (20% of profit)", "50.000 €" to "€50,000", "Nada, es voluntaria" to "Nothing, it is voluntary"),
            "Art. 274 de la Ley de Sociedades de Capital: el 10% del beneficio va a reserva legal hasta que esta alcance el 20% del capital. Aquí el 20% del capital son 10.000 €, así que con esta dotación ya se llega al tope.",
            "Art. 274 of the Companies Act: 10% of profit goes to the legal reserve until it reaches 20% of capital. Here 20% of capital is €10,000, so this allocation already reaches the cap.",
        ),
        c(
            "m_dividendos", "mercantil", 3, "💶", "Distribuciones Mancha Centro, S.L.", "Distribuciones Mancha Centro, S.L.",
            "Si repartimos dividendos, el patrimonio neto quedaría por debajo del capital social. ¿Podemos repartirlos?",
            "If we pay dividends, equity would fall below share capital. Can we pay them?",
            listOf("No, el art. 273 de la LSC lo prohíbe" to "No, art. 273 of the Companies Act forbids it", "Sí, si lo aprueba la junta" to "Yes, if the general meeting approves", "Sí, pagando un recargo" to "Yes, with a surcharge", "Solo la mitad" to "Only half"),
            "Solo se pueden repartir dividendos con cargo al beneficio o a reservas de libre disposición si el patrimonio neto no es, ni queda a causa del reparto, inferior al capital social (art. 273 LSC). Antes hay que compensar las pérdidas de ejercicios anteriores.",
            "Dividends may only be paid from profit or free reserves if equity is not, and does not become as a result, lower than share capital (art. 273). Prior-year losses must be offset first.",
        ),
        c(
            "m_responsabilidad", "mercantil", 3, "👨‍👩‍👦", "Hermanos Lozano Ortega", "Hermanos Lozano Ortega",
            "Si nuestra S.L. no puede pagar sus deudas, ¿respondemos los socios con nuestro patrimonio personal?",
            "If our S.L. cannot pay its debts, are we members personally liable?",
            listOf("No, solo con lo aportado al capital (salvo excepciones)" to "No, only up to our capital contribution (with exceptions)", "Sí, de forma ilimitada" to "Yes, without limit", "Sí, hasta el doble del capital" to "Yes, up to twice the capital", "Solo el socio mayoritario" to "Only the majority member"),
            "En la S.L. y la S.A. los socios no responden personalmente de las deudas sociales (art. 1 LSC). Hay excepciones: los avales personales, la responsabilidad de los administradores que incumplen sus deberes o la regla de los 3.000 € en las S.L. con capital inferior.",
            "In an S.L. or S.A. members are not personally liable for company debts (art. 1). Exceptions include personal guarantees, directors who breach their duties and the €3,000 rule for S.L.s with lower capital.",
        ),
        c(
            "m_disolucion", "mercantil", 4, "📉", "Muebles Ribera del Záncara, S.L.", "Muebles Ribera del Záncara, S.L.",
            "Las pérdidas han dejado el patrimonio neto por debajo de la mitad del capital. ¿Qué ocurre?",
            "Losses have reduced equity below half of share capital. What happens?",
            listOf("Es causa de disolución, salvo que se aumente o reduzca el capital" to "It is grounds for dissolution unless capital is increased or reduced", "Nada, hasta que se agote el capital" to "Nothing until capital is exhausted", "La sociedad entra en concurso automáticamente" to "The company automatically enters insolvency", "Los socios reciben una multa" to "The members are fined"),
            "Art. 363.1.e) LSC. Los administradores deben convocar la junta en dos meses para disolver la sociedad o reequilibrar el patrimonio; si no lo hacen, responden solidariamente de las deudas posteriores (art. 367). Si además es insolvente, debe solicitar el concurso.",
            "Art. 363.1.e of the Companies Act. Directors must call a meeting within two months to dissolve or restore equity; otherwise they become jointly liable for later debts (art. 367). If the company is also insolvent, it must file for insolvency.",
        ),
        c(
            "m_actas", "mercantil", 4, "📝", "Grupo Alimentario Meseta, S.A.", "Grupo Alimentario Meseta, S.A.",
            "¿Qué libro recoge los acuerdos de las juntas generales y del consejo de administración?",
            "Which book records the resolutions of general meetings and the board?",
            listOf("Libro de actas" to "Minute book", "Libro Diario" to "Journal", "Libro registro de acciones nominativas" to "Register of registered shares", "Libro de Inventarios y Cuentas anuales" to "Inventory and Annual Accounts book"),
            "Todas las sociedades mercantiles deben llevar un libro de actas con los acuerdos de las juntas y de los órganos de administración (art. 26 del Código de Comercio).",
            "All companies must keep a minute book with the resolutions of general meetings and governing bodies (art. 26 of the Commercial Code).",
        ),
        c(
            "m_fusion", "mercantil", 5, "🤝", "Grupo Meseta y Lácteos del Záncara", "Grupo Meseta and Lácteos del Záncara",
            "Dos sociedades del grupo quieren fusionarse. ¿Quién debe aprobar la fusión?",
            "Two group companies want to merge. Who must approve the merger?",
            listOf("La junta general de cada sociedad" to "Each company's general meeting", "Solo el consejo de administración" to "Only the board of directors", "El Registro Mercantil" to "The Companies Registry", "La Agencia Tributaria" to "The Tax Agency"),
            "La fusión la aprueban las juntas generales de todas las sociedades sobre la base del proyecto común que redactan los administradores (Real Decreto-ley 5/2023, que regula las modificaciones estructurales). Después se eleva a escritura pública y se inscribe en el Registro Mercantil.",
            "The merger is approved by the general meetings of all companies on the basis of a common draft prepared by the directors (Royal Decree-law 5/2023 on structural changes). It is then executed in a public deed and registered.",
        ),

        // ───────────── Consultoría ─────────────
        c(
            "k_nueva", "consultoria", 3, "🚀", "Viento Solar Renovables, S.L.", "Viento Solar Renovables, S.L.",
            "Es nuestro primer año con beneficio. ¿A qué tipo tributamos en el Impuesto sobre Sociedades?",
            "This is our first profitable year. What corporate tax rate do we pay?",
            listOf("15% (entidad de nueva creación)" to "15% (newly created entity)", "25%" to "25%", "10%" to "10%", "30%" to "30%"),
            "Las entidades de nueva creación tributan al 15% en el primer periodo con base imponible positiva y en el siguiente (art. 29.1 de la Ley del Impuesto sobre Sociedades), salvo que sean entidades patrimoniales.",
            "Newly created entities pay 15% in their first period with a positive tax base and the following one (art. 29.1 of the Corporate Tax Act), unless they are asset-holding entities.",
        ),
        c(
            "k_general", "consultoria", 3, "🏢", "Constructora Alto Guadiana, S.A.", "Constructora Alto Guadiana, S.A.",
            "Facturamos 40 millones de euros al año. ¿Cuál es nuestro tipo del Impuesto sobre Sociedades?",
            "Our turnover is €40 million a year. What is our corporate tax rate?",
            listOf("25% (tipo general)" to "25% (general rate)", "15%" to "15%", "30%" to "30%", "20%" to "20%"),
            "El tipo general es el 25% (art. 29.1 LIS). Las empresas con una cifra de negocios inferior a 10 M€ o a 1 M€ tienen tipos reducidos que la Ley 7/2024 va bajando de forma gradual.",
            "The general rate is 25% (art. 29.1). Companies with turnover under €10M or €1M have reduced rates that Law 7/2024 lowers gradually.",
        ),
        c(
            "k_bin", "consultoria", 3, "🧾", "Muebles Ribera del Záncara, S.L.", "Muebles Ribera del Záncara, S.L.",
            "Tuvimos pérdidas fiscales hace seis años. ¿Hasta cuándo podemos compensarlas con beneficios futuros?",
            "We had tax losses six years ago. How long can we offset them against future profits?",
            listOf("Sin límite temporal, aunque con límites de cuantía" to "With no time limit, but subject to amount limits", "Cuatro años" to "Four years", "Diez años" to "Ten years", "Ya no se pueden compensar" to "They can no longer be offset"),
            "Desde 2015 las bases imponibles negativas se compensan sin límite de tiempo (art. 26 LIS), aunque con un límite anual que depende del tamaño de la empresa. Eso sí, Hacienda puede comprobarlas durante diez años.",
            "Since 2015 tax losses can be carried forward with no time limit (art. 26), subject to an annual cap that depends on company size. The Tax Agency can review them for ten years.",
        ),
        c(
            "k_liquidez", "consultoria", 4, "🧮", "Distribuciones Mancha Centro, S.L.", "Distribuciones Mancha Centro, S.L.",
            "Tenemos 300.000 € de activo corriente y 200.000 € de pasivo corriente. ¿Cuál es la ratio de liquidez?",
            "We have €300,000 of current assets and €200,000 of current liabilities. What is the current ratio?",
            listOf("1,5" to "1.5", "0,67" to "0.67", "1,0" to "1.0", "2,5" to "2.5"),
            "Ratio de liquidez = activo corriente / pasivo corriente = 300.000 / 200.000 = 1,5. Por cada euro de deuda a corto plazo la empresa tiene 1,5 € de activos que se convertirán en dinero en menos de un año. Suele considerarse adecuada entre 1,5 y 2.",
            "Current ratio = current assets / current liabilities = 300,000 / 200,000 = 1.5. For every euro of short-term debt the company has €1.50 of assets that will turn into cash within a year. Between 1.5 and 2 is usually considered healthy.",
        ),
        c(
            "k_fondo_maniobra", "consultoria", 4, "⚠️", "Hostelería Ruta del Quijote, S.L.", "Hostelería Ruta del Quijote, S.L.",
            "Activo corriente de 500.000 € y pasivo corriente de 650.000 €. ¿Qué indica el fondo de maniobra?",
            "Current assets €500,000 and current liabilities €650,000. What does working capital show?",
            listOf("−150.000 €: riesgo de no poder pagar a corto plazo" to "−€150,000: risk of not meeting short-term payments", "150.000 €: holgura de liquidez" to "€150,000: comfortable liquidity", "1,3: situación ideal" to "1.3: ideal position", "No se puede calcular sin la PyG" to "It cannot be calculated without the P&L"),
            "Fondo de maniobra = activo corriente − pasivo corriente = −150.000 €. Al ser negativo, parte del activo no corriente se financia con deudas a corto plazo y la empresa puede tener tensiones de tesorería.",
            "Working capital = current assets − current liabilities = −€150,000. Being negative, part of the non-current assets is financed with short-term debt and the company may face cash shortages.",
        ),
        c(
            "k_leasing", "consultoria", 4, "🚜", "Agroservicios Llanura, S.L.", "Agroservicios Llanura, S.L.",
            "Firmamos un leasing de una cosechadora con una opción de compra que sin duda ejerceremos. ¿Cómo se contabiliza?",
            "We signed a lease for a combine harvester with a purchase option we will certainly exercise. How is it recorded?",
            listOf("Como inmovilizado, con una deuda por arrendamiento financiero" to "As a fixed asset with a finance lease liability", "Solo como gasto de alquiler (621) cada mes" to "Only as a monthly rent expense (621)", "No se contabiliza hasta comprarla" to "Nothing until we buy it", "Como existencias" to "As inventory"),
            "Si no hay dudas razonables de que se ejercerá la opción de compra, es un arrendamiento financiero (NRV 8.ª del PGC): el bien se registra en el inmovilizado y la deuda en las cuentas 174 y 524. Cada cuota se divide en devolución de la deuda e intereses (662).",
            "If there is no reasonable doubt the option will be exercised, it is a finance lease (recognition rule 8 of the Spanish GAAP): the asset goes to fixed assets and the debt to accounts 174 and 524. Each instalment is split into debt repayment and interest (662).",
        ),
        c(
            "k_punto_muerto", "consultoria", 5, "📐", "Conservas La Huerta Manchega, S.A.", "Conservas La Huerta Manchega, S.A.",
            "Costes fijos de 120.000 €, precio de venta de 50 € y coste variable de 30 € por unidad. ¿Cuál es el punto muerto?",
            "Fixed costs €120,000, selling price €50 and variable cost €30 per unit. What is the break-even point?",
            listOf("6.000 unidades" to "6,000 units", "2.400 unidades" to "2,400 units", "4.000 unidades" to "4,000 units", "1.500 unidades" to "1,500 units"),
            "Punto muerto = costes fijos / (precio − coste variable unitario) = 120.000 / 20 = 6.000 unidades. A partir de ahí, cada unidad vendida aporta 20 € de beneficio.",
            "Break-even = fixed costs / (price − unit variable cost) = 120,000 / 20 = 6,000 units. Beyond that, each unit sold adds €20 of profit.",
        ),
        c(
            "k_van", "consultoria", 5, "💹", "Energías del Záncara, S.A.", "Energías del Záncara, S.A.",
            "Un proyecto tiene un VAN positivo con una tasa de descuento del 8%. ¿Qué significa?",
            "A project has a positive NPV at an 8% discount rate. What does that mean?",
            listOf("Que rinde más de lo exigido y conviene invertir" to "It returns more than required and is worth investing in", "Que pierde dinero" to "It loses money", "Que su TIR es inferior al 8%" to "Its IRR is below 8%", "Que se recupera en menos de un año" to "It pays back in under a year"),
            "El VAN actualiza los flujos de caja a la rentabilidad exigida. Si es positivo, el proyecto rinde más de ese 8% (su TIR es mayor) y crea valor para la empresa.",
            "NPV discounts cash flows at the required return. If it is positive, the project yields more than 8% (its IRR is higher) and creates value.",
        ),

        // ───────────── Patrimonios ─────────────
        c(
            "p_vivienda", "patrimonios", 4, "🏡", "Familia Montalvo Ureña", "The Montalvo Ureña family",
            "¿Hasta qué importe está exenta la vivienda habitual en el Impuesto sobre el Patrimonio?",
            "Up to what value is the main home exempt from Wealth Tax?",
            listOf("300.000 €" to "€300,000", "700.000 €" to "€700,000", "Sin límite" to "With no limit", "150.000 €" to "€150,000"),
            "Art. 4.Nueve.b) de la Ley 19/1991: la vivienda habitual está exenta hasta 300.000 €. Además existe un mínimo exento general de 700.000 €, que las comunidades autónomas pueden modificar.",
            "Art. 4.Nine.b of Law 19/1991: the main home is exempt up to €300,000. There is also a general tax-free allowance of €700,000, which regions may change.",
        ),
        c(
            "p_dividendos", "patrimonios", 4, "💶", "Doña Amparo Villalta", "Mrs Amparo Villalta",
            "Cobraré dividendos de varias empresas cotizadas. ¿Qué retención me practicarán?",
            "I will receive dividends from several listed companies. What withholding applies?",
            listOf("19%" to "19%", "15%" to "15%", "21%" to "21%", "Ninguna" to "None"),
            "Los dividendos son rendimientos del capital mobiliario y soportan una retención del 19%. Después tributan en la base del ahorro del IRPF, con tipos del 19% al 30% según el importe.",
            "Dividends are investment income subject to 19% withholding. They are then taxed in the savings base of personal income tax at rates from 19% to 30% depending on the amount.",
        ),
        c(
            "p_ahorro", "patrimonios", 5, "📈", "Familia Montalvo Ureña", "The Montalvo Ureña family",
            "He vendido acciones con una ganancia de 80.000 €. ¿En qué parte del IRPF tributa?",
            "I sold shares at an €80,000 gain. Where is it taxed in personal income tax?",
            listOf("En la base imponible del ahorro" to "In the savings tax base", "En la base imponible general" to "In the general tax base", "Está exenta" to "It is exempt", "En el Impuesto sobre Sociedades" to "In corporate tax"),
            "Las ganancias patrimoniales que proceden de transmitir bienes van a la base del ahorro (art. 46 de la Ley del IRPF), igual que los intereses y los dividendos.",
            "Capital gains from selling assets go to the savings base (art. 46 of the Income Tax Act), like interest and dividends.",
        ),
        c(
            "p_traspaso", "patrimonios", 5, "🔄", "Don Ernesto Calatrava", "Mr Ernesto Calatrava",
            "Quiero pasar mi dinero de un fondo de inversión a otro. ¿Tributa la ganancia acumulada?",
            "I want to move my money from one investment fund to another. Is the accumulated gain taxed?",
            listOf("No: el traspaso entre fondos difiere la tributación" to "No: switching between funds defers the tax", "Sí, siempre tributa" to "Yes, always", "Solo si gana más de 1.000 €" to "Only if the gain exceeds €1,000", "Solo si el fondo es extranjero" to "Only if the fund is foreign"),
            "El régimen de traspasos (art. 94 de la Ley del IRPF) permite cambiar de fondo sin tributar: la ganancia se pagará cuando se reembolse definitivamente.",
            "The switching regime (art. 94 of the Income Tax Act) allows moving between funds tax-free: the gain is taxed on final redemption.",
        ),
        c(
            "p_donacion", "patrimonios", 5, "🎁", "Familia Montalvo Ureña", "The Montalvo Ureña family",
            "Un cliente quiere donar un piso a su hija. ¿Qué impuesto paga la hija?",
            "A client wants to give a flat to his daughter. Which tax does the daughter pay?",
            listOf("Impuesto sobre Sucesiones y Donaciones" to "Inheritance and Gift Tax", "IRPF por la ganancia" to "Income tax on the gain", "IVA" to "VAT", "Impuesto sobre Transmisiones Patrimoniales" to "Property Transfer Tax"),
            "La hija tributa por el Impuesto sobre Sucesiones y Donaciones, con las reducciones y bonificaciones de su comunidad autónoma. Ojo: el padre tributa en su IRPF por la ganancia patrimonial que se ponga de manifiesto y el ayuntamiento cobra la plusvalía municipal.",
            "The daughter pays Inheritance and Gift Tax with her region's allowances. Note that the father pays income tax on any capital gain and the town hall charges the municipal land value tax.",
        ),
        c(
            "p_holding", "patrimonios", 5, "🏛️", "Inversiones Familiares Montalvo, S.L.", "Inversiones Familiares Montalvo, S.L.",
            "Nuestra holding cobra dividendos de una filial en la que tiene el 60%. ¿Cómo tributan en el Impuesto sobre Sociedades?",
            "Our holding company receives dividends from a 60%-owned subsidiary. How are they taxed in corporate tax?",
            listOf("Exentos en un 95% (art. 21 LIS)" to "95% exempt (art. 21)", "Tributan íntegramente al 25%" to "Fully taxed at 25%", "Totalmente exentos" to "Fully exempt", "Con una retención del 19% como pago definitivo" to "With a final 19% withholding"),
            "Con una participación de al menos el 5% durante un año, los dividendos están exentos, pero desde 2021 un 5% se considera gasto de gestión no deducible, así que en la práctica la exención es del 95%.",
            "With a holding of at least 5% for a year, dividends are exempt, but since 2021 5% is treated as non-deductible management expenses, so in practice the exemption is 95%.",
        ),

        // ───────────── Nuevas en la 0.4 ─────────────
        c(
            "f_ticket_bar", "fiscal", 0, "☕", "Bar La Plaza (autónomo)", "Bar La Plaza (self-employed)",
            "Una mesa me pide la cuenta de una comida de 85 €. ¿Puedo darles un tique (factura simplificada)?",
            "A table asks for the bill for an €85 meal. Can I give them a receipt (simplified invoice)?",
            listOf("Sí: en hostelería se admite hasta 3.000 €" to "Yes: hospitality allows it up to €3,000", "No: el límite es de 50 €" to "No: the limit is €50", "Solo si pagan en efectivo" to "Only if they pay cash", "No: siempre hace falta factura completa" to "No: a full invoice is always required"),
            "El límite general de la factura simplificada es de 400 €, pero en hostelería, comercio minorista y otros sectores llega a 3.000 €, IVA incluido (art. 4 del Reglamento de facturación). Si el cliente es empresario y la pide, hay que darle factura completa.",
            "The general limit for simplified invoices is €400, but in hospitality, retail and some other sectors it rises to €3,000 including VAT (art. 4 of the Invoicing Regulation). A business customer who asks for a full invoice must get one.",
        ),
        c(
            "f_alquiler_vivienda", "fiscal", 1, "🏠", "Doña Pilar Navarro (arrendadora)", "Mrs Pilar Navarro (landlady)",
            "Alquilo un piso a una familia para que viva en él. ¿Tengo que cobrarles IVA?",
            "I rent a flat to a family to live in. Do I have to charge them VAT?",
            listOf("No: el alquiler de vivienda está exento" to "No: residential lettings are exempt", "Sí, el 21%" to "Yes, 21%", "Sí, el 10%" to "Yes, 10%", "Sí, el 4%" to "Yes, 4%"),
            "El arrendamiento de edificios destinados exclusivamente a vivienda está exento de IVA (art. 20.Uno.23.º de la Ley del IVA). Si se alquilara como local u oficina, llevaría el 21% y, si el inquilino es empresa, una retención del 19%.",
            "Renting buildings used solely as homes is VAT-exempt (art. 20.One.23 of the VAT Act). Renting it as a shop or office would carry 21% VAT and, if the tenant is a business, a 19% withholding.",
        ),
        c(
            "l_vacaciones_dinero", "laboral", 0, "🏖️", "Peluquería Rizos (autónoma con una empleada)", "Peluquería Rizos (self-employed, one employee)",
            "Mi empleada me pide no coger vacaciones este año y que se las pague en la nómina. ¿Puedo hacerlo?",
            "My employee asks to skip her holidays this year and have them paid in her payslip. Can I do it?",
            listOf("No: las vacaciones no se pueden cambiar por dinero" to "No: holidays cannot be exchanged for money", "Sí, si los dos están de acuerdo" to "Yes, if both agree", "Sí, pagándolas al doble" to "Yes, paying double", "Solo la mitad" to "Only half of them"),
            "Art. 38.1 del Estatuto de los Trabajadores: el periodo de vacaciones (al menos 30 días naturales) no es sustituible por compensación económica. Solo se pagan las generadas y no disfrutadas cuando termina el contrato.",
            "Art. 38.1 of the Workers' Statute: holidays (at least 30 calendar days) cannot be replaced by money. Only accrued, untaken days are paid when the contract ends.",
        ),
        c(
            "l_fijo_discontinuo", "laboral", 1, "🍇", "Bodegas El Lagar, S. Coop.", "Bodegas El Lagar, S. Coop.",
            "Cada septiembre contratamos a los mismos temporeros para la vendimia. ¿Qué contrato debemos hacerles?",
            "Every September we hire the same seasonal workers for the grape harvest. Which contract should we use?",
            listOf("Fijo discontinuo" to "Permanent seasonal (fijo discontinuo)", "Temporal por circunstancias de la producción" to "Temporary for production needs", "Contrato de obra y servicio" to "Project-based contract", "Contrato formativo" to "Training contract"),
            "Para trabajos de temporada que se repiten cada año, la reforma laboral de 2021 obliga a usar el contrato fijo discontinuo (art. 16 ET): se llama a los trabajadores cada campaña por orden y antigüedad. El contrato de obra y servicio ya no existe.",
            "For seasonal work repeated every year, the 2021 labour reform requires the fijo discontinuo contract (art. 16 ET): workers are called back each season by order and seniority. Project-based contracts no longer exist.",
        ),
        c(
            "c_devengo_seguro", "contable", 0, "🛡️", "Talleres Hermanos Peinado, S.L.", "Talleres Hermanos Peinado, S.L.",
            "En diciembre hemos pagado el seguro de todo el año que viene. ¿Es gasto de este ejercicio?",
            "In December we paid the insurance for the whole of next year. Is it an expense for this year?",
            listOf("No: al cierre se periodifica como gasto anticipado (480)" to "No: at year end it is deferred as a prepaid expense (480)", "Sí, todo es gasto de este año porque se ha pagado" to "Yes, all of it, because it has been paid", "Solo la mitad" to "Only half", "No se contabiliza hasta que se use" to "It is not recorded until used"),
            "Por el principio de devengo, el gasto corresponde al año en que se recibe la cobertura. Al cierre se pasa a la 480 Gastos anticipados y en enero se lleva de nuevo a la 625 Primas de seguros.",
            "Under the accrual principle, the expense belongs to the year the cover is received. At year end it goes to 480 Prepaid expenses and in January back to 625 Insurance premiums.",
        ),
        c(
            "c_existencias", "contable", 2, "📦", "Ferretería El Clavo, S.L.", "Ferretería El Clavo, S.L.",
            "Al cerrar el año nos quedan mercaderías en el almacén. ¿Cómo lo reflejamos en la contabilidad?",
            "At year end we still have goods in the warehouse. How do we record that?",
            listOf("Con la 610 Variación de existencias contra la 300 Mercaderías" to "With 610 Change in inventories against 300 Goods", "Restándolas de la 600 Compras" to "Deducting them from 600 Purchases", "Con un abono en la 700 Ventas" to "Crediting 700 Sales", "No se contabilizan hasta venderlas" to "They are not recorded until sold"),
            "Al cierre se da de baja la existencia inicial (cargo en la 610 y abono en la 300) y se registra la final (cargo en la 300 y abono en la 610). Así, el coste de lo vendido queda en la cuenta de pérdidas y ganancias.",
            "At year end the opening stock is removed (debit 610, credit 300) and the closing stock recorded (debit 300, credit 610). That leaves the cost of goods sold in the income statement.",
        ),
        c(
            "m_unipersonal", "mercantil", 2, "🧑‍💼", "Diseños Olmedo, S.L.U.", "Diseños Olmedo, S.L.U.",
            "Le he comprado sus participaciones a mi socio y ahora soy el único socio de la SL. ¿Tengo que hacer algo?",
            "I bought my partner's shares and I am now the sole partner of the SL. Do I need to do anything?",
            listOf("Inscribirlo en el Registro Mercantil y hacerlo constar en la documentación" to "Register it and state it on the company's documents", "Transformarla en sociedad anónima" to "Convert it into an SA", "Nada" to "Nothing", "Disolverla y crear otra" to "Dissolve it and create a new one"),
            "La unipersonalidad sobrevenida se hace constar en escritura y se inscribe en el Registro Mercantil (art. 13 LSC), y debe figurar en la documentación y las facturas. Si no se inscribe en seis meses, el socio único responde personal e ilimitadamente de las deudas de ese periodo (art. 14 LSC).",
            "Becoming single-member must be recorded in a deed and registered (art. 13 LSC), and stated on documents and invoices. If not registered within six months, the sole partner is personally and fully liable for debts from that period (art. 14 LSC).",
        ),
        c(
            "m_causa_disolucion", "mercantil", 3, "📉", "Muebles Cepeda, S.L.", "Muebles Cepeda, S.L.",
            "Las pérdidas han dejado nuestro patrimonio neto por debajo de la mitad del capital. ¿Qué pasa si los administradores no hacen nada?",
            "Losses have left our equity below half of share capital. What happens if the directors do nothing?",
            listOf("Responden solidariamente de las deudas posteriores" to "They become jointly liable for later debts", "Nada: es normal tener pérdidas" to "Nothing: losses are normal", "La sociedad se disuelve sola" to "The company dissolves automatically", "Hacienda embarga a los socios" to "The Tax Agency seizes the partners' assets"),
            "Es causa de disolución (art. 363.1.e LSC). Los administradores deben convocar la junta en dos meses para disolver, ampliar o reducir capital o pedir el concurso; si no lo hacen, responden solidariamente de las deudas nacidas después (art. 367 LSC).",
            "It is grounds for dissolution (art. 363.1.e LSC). Directors must call a meeting within two months to dissolve, change the capital or file for insolvency; otherwise they are jointly liable for debts arising afterwards (art. 367 LSC).",
        ),
        c(
            "k_endeudamiento", "consultoria", 3, "⚖️", "Transportes Mata, S.L.", "Transportes Mata, S.L.",
            "Tenemos 400.000 € de pasivo y 600.000 € de patrimonio neto. ¿Cuál es nuestra ratio de endeudamiento (pasivo / patrimonio neto)?",
            "We have €400,000 of liabilities and €600,000 of equity. What is our debt ratio (liabilities / equity)?",
            listOf("0,67" to "0.67", "1,5" to "1.5", "0,4" to "0.4", "0,6" to "0.6"),
            "400.000 / 600.000 = 0,67: por cada euro de fondos propios hay 67 céntimos de deuda. Si se calculara sobre el total (pasivo / (pasivo + PN)), daría 0,4. Por encima de 1 o 1,5, según el sector, se considera una empresa muy endeudada.",
            "400,000 / 600,000 = 0.67: 67 cents of debt per euro of equity. Measured over the total (liabilities / (liabilities + equity)) it would be 0.4. Above 1 or 1.5, depending on the sector, a company is considered highly leveraged.",
        ),
        c(
            "k_roa", "consultoria", 4, "📊", "Agroservicios Llanura, S.L.", "Agroservicios Llanura, S.L.",
            "Nuestro beneficio antes de intereses e impuestos es de 120.000 € y el activo total, de 1.000.000 €. ¿Cuál es la rentabilidad económica?",
            "Our earnings before interest and tax are €120,000 and total assets €1,000,000. What is the return on assets?",
            listOf("12%" to "12%", "8,33%" to "8.33%", "1,2%" to "1.2%", "120%" to "120%"),
            "Rentabilidad económica (ROA) = BAII / activo total = 120.000 / 1.000.000 = 12%. Mide lo que rinden todos los recursos de la empresa, se financien como se financien; la rentabilidad financiera (ROE) compara el beneficio neto con el patrimonio neto.",
            "Return on assets (ROA) = EBIT / total assets = 120,000 / 1,000,000 = 12%. It measures what all the company's resources earn however they are financed; return on equity (ROE) compares net profit with equity.",
        ),
        c(
            "p_plan_pensiones", "patrimonios", 4, "👴", "Don Ernesto Calatrava", "Mr Ernesto Calatrava",
            "¿Cuánto puedo aportar al año a mi plan de pensiones individual con derecho a reducir la base del IRPF?",
            "How much can I pay into my personal pension plan each year and deduct from my income tax base?",
            listOf("1.500 €" to "€1,500", "8.000 €" to "€8,000", "10.000 €" to "€10,000", "Sin límite" to "No limit"),
            "Desde 2022, el límite de las aportaciones a planes individuales es de 1.500 € al año (con el tope del 30% de los rendimientos del trabajo y de actividades). Ese límite puede ampliarse hasta 8.500 € más con contribuciones a planes de empleo.",
            "Since 2022 the limit for personal plans is €1,500 a year (capped at 30% of employment and business income). It can be raised by up to €8,500 more through workplace plans.",
        ),
        c(
            "p_venta_acciones", "patrimonios", 5, "📈", "Familia Montalvo Ureña", "The Montalvo Ureña family",
            "He vendido acciones con 30.000 € de ganancia. ¿Cómo tributa en mi IRPF?",
            "I sold shares with a €30,000 gain. How is it taxed in my income tax?",
            listOf("En la base del ahorro, del 19% al 30% por tramos" to "In the savings base, 19% to 30% by bands", "En la base general, a su tipo marginal" to "In the general base, at the marginal rate", "Exenta si se reinvierte" to "Exempt if reinvested", "Un 19% fijo" to "A flat 19%"),
            "Las ganancias por la venta de acciones van a la base del ahorro: 19% hasta 6.000 €, 21% hasta 50.000 €, 23% hasta 200.000 €, 27% hasta 300.000 € y 30% a partir de ahí. La exención por reinversión solo existe para la vivienda habitual y algunos casos de mayores de 65 años.",
            "Gains on shares go to the savings base: 19% up to €6,000, 21% up to €50,000, 23% up to €200,000, 27% up to €300,000 and 30% above. Reinvestment relief only exists for the main home and some cases for over-65s.",
        ),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): CaseTemplate = byId[id] ?: throw IllegalArgumentException("Consulta desconocida: $id")
    fun find(id: String): CaseTemplate? = byId[id]
}
