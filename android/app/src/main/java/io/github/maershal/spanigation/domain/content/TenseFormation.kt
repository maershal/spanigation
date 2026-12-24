package io.github.maershal.spanigation.domain.content

import io.github.maershal.spanigation.domain.content.VerbCategory.*

/**
 * How a tense is formed: what the app itself knows about it, also before any pack with its forms or note is imported.
 * Polish texts mark Spanish words with asterisks, see [mixedParts].
 */
data class TenseFormation(
    val category: VerbCategory,
    /** One sentence about the pattern, e.g. what the endings are added to. */
    val rulePl: String,
    /** Spanish headings of [rows]: groups of infinitives, or the one auxiliary. */
    val columns: List<String>,
    val rows: List<FormationRow>,
    /** Typical departures from the pattern. Empty for constructions with a plain infinitive, which have none. */
    val groups: List<IrregularGroup>,
    /** Words that often stand next to this tense. They never decide about it alone. */
    val cues: List<String>,
    val anchor: AnchorSentence,
)

/** One person with a cell for every column. Two variants of one form are divided by " / ". */
data class FormationRow(val person: Person, val cells: List<String>)

data class IrregularGroup(val titlePl: String, val examples: List<FormExample>)

/** [answer] is a form of the verb [lemma] in the tense of the guide, or the part of it that is irregular. */
data class FormExample(val verbId: String, val lemma: String, val answer: String)

/** One short sentence with *hablar*. The form stands at [start] until [end], exclusive. */
data class AnchorSentence(val es: String, val start: Int, val end: Int, val pl: String) {
    val form: String get() = es.substring(start, end)
}

data class TextPart(val text: String, val isSpanish: Boolean)

/** Divides *Polish text with \*Spanish\* words* at the asterisks. */
fun mixedParts(text: String): List<TextPart> =
    text.split('*').mapIndexed { index, part -> TextPart(part, isSpanish = index % 2 == 1) }.filter { it.text.isNotEmpty() }

val VerbCategory.formation: TenseFormation get() = FORMATIONS.getValue(this)

private val INFINITIVES = listOf("-ar", "-er", "-ir")

/** Three texts, for -ar, -er and -ir, each with an ending for every person of the tense. */
private fun endings(category: VerbCategory, vararg byGroup: String): List<FormationRow> {
    val columns = byGroup.map { it.split(' ') }
    require(columns.size == INFINITIVES.size && columns.all { it.size == category.persons.size }) { category }
    return category.persons.mapIndexed { index, person ->
        FormationRow(person, columns.map { cells -> cells[index].split('/').joinToString(" / ") { "-$it" } })
    }
}

private fun auxiliary(category: VerbCategory, forms: String): List<FormationRow> {
    val cells = forms.split(' ')
    require(cells.size == category.persons.size) { category }
    return category.persons.zip(cells) { person, cell -> FormationRow(person, listOf(cell.replace("/", " / "))) }
}

/** "En clase [hablo] poco." */
private fun anchor(es: String, pl: String): AnchorSentence {
    val start = es.indexOf('[')
    val end = es.indexOf(']') - 1
    require(start >= 0 && end > start) { es }
    return AnchorSentence(es.replace("[", "").replace("]", ""), start, end, pl)
}

/** "hacer hago, oír oigo": the ID is the infinitive without marks. */
private fun group(titlePl: String, examples: String) = IrregularGroup(
    titlePl,
    examples.split(", ").map { example ->
        val (lemma, answer) = example.split(' ', limit = 2)
        FormExample(searchKey(lemma), lemma, answer)
    },
)

private fun cues(text: String) = text.split(", ")

private val PARTICIPLES = listOf(
    group("Imiesłów na *-cho*", "hacer hecho, decir dicho"),
    group("Imiesłów na *-to*", "escribir escrito, volver vuelto, abrir abierto, proponer propuesto, ver visto, romper roto"),
    group("Znak akcentu na *í* po *a*, *e*, *o*", "leer leído, oír oído, traer traído"),
    group("Dwa poprawne imiesłowy", "imprimir impreso / imprimido, freír frito / freído"),
)

private fun compound(
    category: VerbCategory,
    tense: String,
    haber: String,
    cues: String,
    anchor: AnchorSentence,
) = TenseFormation(
    category = category,
    rulePl = "*Haber* w *$tense* + *participio*. Imiesłów się nie zmienia, a między nim a *haber* nic nie stoi.",
    columns = listOf("haber"),
    rows = auxiliary(category, haber),
    groups = PARTICIPLES,
    cues = cues(cues),
    anchor = anchor,
)

private val FORMATIONS: Map<VerbCategory, TenseFormation> = listOf(
    TenseFormation(
        PRESENT,
        "Odrzuć *-ar*, *-er* albo *-ir* i dodaj końcówkę.",
        INFINITIVES,
        endings(PRESENT, "o as a amos áis an", "o es e emos éis en", "o es e imos ís en"),
        listOf(
            group("*Yo* na *-go*", "tener tengo, hacer hago, salir salgo"),
            group("*Yo* na *-zco*", "conocer conozco, parecer parezco, conducir conduzco"),
            group("*E* zmienia się w *ie*, ale nie dla *nosotros* i *vosotros*", "querer quiero, pensar pienso, empezar empiezo"),
            group("*O* zmienia się w *ue*, ale nie dla *nosotros* i *vosotros*", "poder puedo, dormir duermo, volver vuelvo"),
            group("*E* zmienia się w *i*, ale nie dla *nosotros* i *vosotros*", "pedir pido, repetir repito"),
            group("Osobne formy, do zapamiętania", "ser soy, ir voy, estar estoy, haber he"),
        ),
        cues("ahora, todos los días, normalmente, los lunes"),
        anchor("Ellos [hablan] despacio en clase.", "Oni mówią na lekcji powoli."),
    ),
    TenseFormation(
        PRETERITE,
        "Odrzuć *-ar*, *-er* albo *-ir* i dodaj końcówkę.",
        INFINITIVES,
        endings(PRETERITE, "é aste ó amos asteis aron", "í iste ió imos isteis ieron", "í iste ió imos isteis ieron"),
        listOf(
            group("Temat z *u*, bez znaku akcentu", "tener tuve, poder pude, estar estuve, saber supe"),
            group("Temat z *i*, bez znaku akcentu", "hacer hice, venir vine, querer quise"),
            group("Temat na *j*, dla *ellos* końcówka *-eron*", "decir dije, traer traje, conducir conduje"),
            group("Zmiana samogłoski tylko w trzeciej osobie", "pedir pidió, dormir durmió, sentir sintió"),
            group("*I* zmienia się w *y* w trzeciej osobie", "leer leyó, oír oyó, creer creyó"),
            group("*Ser* i *ir* mają te same formy, a *dar* końcówki jak *-er*, ale bez znaku akcentu: *di*, *dio*", "ser fui, ir fui, dar di"),
        ),
        cues("ayer, anoche, el año pasado, en 2010"),
        anchor("Ayer [hablé] con mi hermana.", "Wczoraj rozmawiałem/rozmawiałam z siostrą."),
    ),
    TenseFormation(
        IMPERFECT,
        "Odrzuć *-ar*, *-er* albo *-ir* i dodaj końcówkę. Nieregularne są tylko trzy czasowniki.",
        INFINITIVES,
        endings(IMPERFECT, "aba abas aba ábamos abais aban", "ía ías ía íamos íais ían", "ía ías ía íamos íais ían"),
        listOf(
            group("*Ser* ma osobne formy", "ser era"),
            group("*Ir* ma temat *ib-*", "ir iba"),
            group("*Ver* zachowuje *e*", "ver veía"),
        ),
        cues("antes, de pequeño, todos los veranos, mientras"),
        anchor("De niño [hablaba] con mi perro.", "W dzieciństwie rozmawiałem ze swoim psem."),
    ),
    compound(
        PERFECT, "presente", "he has ha hemos habéis han", "hoy, esta semana, todavía no, alguna vez",
        anchor("Hoy [hemos hablado] del viaje.", "Dziś rozmawialiśmy/rozmawiałyśmy o podróży."),
    ),
    compound(
        PLUPERFECT, "imperfecto", "había habías había habíamos habíais habían", "ya, todavía no, antes, hasta entonces",
        anchor("Ya [habíamos hablado] del precio.", "O cenie rozmawialiśmy/rozmawiałyśmy już wcześniej."),
    ),
    TenseFormation(
        FUTURE,
        "Do całego bezokolicznika dodaj końcówkę. Jest ta sama dla *-ar*, *-er* i *-ir*.",
        INFINITIVES,
        "é ás á emos éis án".let { endings(FUTURE, it, it, it) },
        listOf(
            group("Znika *e* z bezokolicznika", "poder podré, saber sabré, querer querré, haber habré"),
            group("Zamiast *e* lub *i* pojawia się *d*", "tener tendré, venir vendré, salir saldré, valer valdré"),
            group("Krótszy temat", "hacer haré, decir diré"),
        ),
        cues("mañana, la semana que viene, algún día"),
        anchor("Mañana [hablaré] con la profesora.", "Jutro porozmawiam z nauczycielką."),
    ),
    compound(
        FUTURE_PERFECT, "futuro", "habré habrás habrá habremos habréis habrán", "para el lunes, para entonces, dentro de un año",
        anchor("Para el lunes ya [habré hablado] con el jefe.", "Do poniedziałku będę już po rozmowie z szefem."),
    ),
    TenseFormation(
        CONDITIONAL,
        "Do całego bezokolicznika dodaj końcówkę. Jest ta sama dla *-ar*, *-er* i *-ir*. Nieregularne tematy są te same co w *futuro*.",
        INFINITIVES,
        "ía ías ía íamos íais ían".let { endings(CONDITIONAL, it, it, it) },
        listOf(
            group("Znika *e* z bezokolicznika", "poder podría, saber sabría, querer querría, haber habría"),
            group("Zamiast *e* lub *i* pojawia się *d*", "tener tendría, venir vendría, salir saldría, valer valdría"),
            group("Krótszy temat", "hacer haría, decir diría"),
        ),
        cues("en tu lugar, en ese caso, con más tiempo"),
        anchor("Yo [hablaría] primero con ella.", "Najpierw porozmawiałbym/porozmawiałabym z nią."),
    ),
    compound(
        CONDITIONAL_PERFECT, "condicional", "habría habrías habría habríamos habríais habrían",
        "en tu lugar, en ese caso, con más tiempo",
        anchor("Con más tiempo [habríamos hablado] de todo.", "Mając więcej czasu, porozmawialibyśmy/porozmawiałybyśmy o wszystkim."),
    ),
    TenseFormation(
        SUBJUNCTIVE_PRESENT,
        "Weź formę *yo* z *presente*, odrzuć *-o* i dodaj końcówkę. Samogłoski się zamieniają: *-ar* dostaje *e*, a *-er* i *-ir* dostają *a*.",
        INFINITIVES,
        endings(SUBJUNCTIVE_PRESENT, "e es e emos éis en", "a as a amos áis an", "a as a amos áis an"),
        listOf(
            group("Temat z formy *yo*, we wszystkich osobach", "tener tenga, hacer haga, conocer conozca"),
            group("Zmiana samogłoski, ale nie dla *nosotros* i *vosotros*", "pensar piense, poder pueda, volver vuelva"),
            group("*E* zmienia się w *i* we wszystkich osobach", "pedir pida, repetir repita"),
            group("Na *-ir* ze zmianą samogłoski: dla *nosotros* i *vosotros* *o* zmienia się w *u*, a *e* w *i*", "dormir durmamos, sentir sintamos"),
            group("Pisownia, która zachowuje wymowę", "buscar busque, llegar llegue, empezar empiece"),
            group("Osobne formy, do zapamiętania", "ser sea, ir vaya, haber haya, saber sepa, estar esté, dar dé"),
        ),
        cues("quiero que, es importante que, no creo que, para que, ojalá"),
        anchor("Quiero que [hables] más alto.", "Chcę, żebyś mówił/mówiła głośniej."),
    ),
    compound(
        SUBJUNCTIVE_PERFECT, "presente de subjuntivo", "haya hayas haya hayamos hayáis hayan",
        "me alegro de que, no creo que, es posible que",
        anchor("Me alegro de que [hayáis hablado].", "Cieszę się, że porozmawialiście/porozmawiałyście."),
    ),
    TenseFormation(
        SUBJUNCTIVE_IMPERFECT,
        "Weź formę *ellos* z *indefinido*, odrzuć *-ron* i dodaj *-ra* albo *-se*. Oba warianty znaczą tu to samo. Tabela pokazuje całą końcówkę po odrzuceniu *-ar*, *-er* albo *-ir*.",
        INFINITIVES,
        "iera/iese ieras/ieses iera/iese iéramos/iésemos ierais/ieseis ieran/iesen".let {
            endings(SUBJUNCTIVE_IMPERFECT, "ara/ase aras/ases ara/ase áramos/ásemos arais/aseis aran/asen", it, it)
        },
        listOf(
            group("Temat z *u* lub *i* jak w *indefinido*", "tener tuviera, poder pudiera, hacer hiciera, venir viniera"),
            group("Temat na *j*: *-era* zamiast *-iera*", "decir dijera, traer trajera, conducir condujera"),
            group("Zmiana samogłoski we wszystkich osobach", "pedir pidiera, dormir durmiera, sentir sintiera"),
            group("*I* zmienia się w *y*", "leer leyera, oír oyera"),
            group("*Ser* i *ir* mają te same formy", "ser fuera, ir fuera"),
        ),
        cues("quería que, me gustaría que, como si, ojalá"),
        anchor("Me gustaría que [hablaras] con él.", "Chciałbym/chciałabym, żebyś z nim porozmawiał/porozmawiała."),
    ),
    compound(
        SUBJUNCTIVE_PLUPERFECT, "imperfecto de subjuntivo",
        "hubiera/hubiese hubieras/hubieses hubiera/hubiese hubiéramos/hubiésemos hubierais/hubieseis hubieran/hubiesen",
        "si, ojalá, como si",
        anchor("Ojalá [hubieras hablado] antes.", "Szkoda, że nie odezwałeś/odezwałaś się wcześniej."),
    ),
    TenseFormation(
        COMMAND,
        "*Tú* ma formę jak *él* w *presente*, a *vosotros* zamienia końcowe *-r* bezokolicznika na *-d*. Pozostałe osoby biorą formę z *presente de subjuntivo*.",
        INFINITIVES,
        endings(COMMAND, "a e emos ad en", "e a amos ed an", "e a amos id an"),
        listOf(
            group("Krótkie formy dla *tú*", "tener ten, hacer haz, decir di, salir sal, venir ven, ir ve"),
            group("Temat z formy *yo* dla *usted*", "tener tenga, hacer haga, salir salga"),
            group("Zmiana samogłoski", "cerrar cierra, volver vuelve, pedir pide"),
            group("Przed *os* znika *-d* (wyjątek: *idos*)", "levantarse levantaos, sentarse sentaos"),
        ),
        cues("por favor, venga, anda"),
        anchor("[Habla] más despacio, por favor.", "Mów wolniej, proszę."),
    ),
    TenseFormation(
        PROHIBITION,
        "*No* + *presente de subjuntivo*, we wszystkich osobach. Zaimek stoi między *no* a czasownikiem: *no te levantes*.",
        INFINITIVES,
        endings(PROHIBITION, "es e emos éis en", "as a amos áis an", "as a amos áis an"),
        listOf(
            group("Temat z formy *yo*", "tener no tengas, hacer no hagas, salir no salgas"),
            group("Zmiana samogłoski", "cerrar no cierres, volver no vuelvas, pedir no pidas"),
            group("Pisownia, która zachowuje wymowę", "buscar no busques, llegar no llegues, empezar no empieces"),
            group("Osobne formy, do zapamiętania", "ser no seas, ir no vayas, dar no des"),
        ),
        cues("por favor, nunca, tan, tanto"),
        anchor("[No hables] tan rápido.", "Nie mów tak szybko."),
    ),
    TenseFormation(
        GERUND,
        "Odrzuć *-ar*, *-er* albo *-ir* i dodaj końcówkę. Ta forma nie ma osoby.",
        INFINITIVES,
        endings(GERUND, "ando", "iendo", "iendo"),
        listOf(
            group("*E* zmienia się w *i*", "pedir pidiendo, decir diciendo, venir viniendo"),
            group("*O* zmienia się w *u*", "dormir durmiendo, poder pudiendo"),
            group("*-yendo* zamiast *-iendo*", "leer leyendo, oír oyendo, ir yendo"),
        ),
        cues("estar, seguir, llevar"),
        anchor("Sigue [hablando], te escucho.", "Mów dalej, słucham cię."),
    ),
    TenseFormation(
        PARTICIPLE,
        "Odrzuć *-ar*, *-er* albo *-ir* i dodaj końcówkę. Ta forma nie ma osoby.",
        INFINITIVES,
        endings(PARTICIPLE, "ado", "ido", "ido"),
        PARTICIPLES,
        cues("haber, estar, ser"),
        anchor("Hemos [hablado] mucho de ti.", "Dużo o tobie rozmawialiśmy/rozmawiałyśmy."),
    ),
    TenseFormation(
        GOING_TO,
        "*Ir* w *presente* + *a* + bezokolicznik. Bezokolicznik się nie zmienia, więc nie ma tu form nieregularnych poza samym *ir*.",
        listOf("ir"),
        auxiliary(GOING_TO, "voy vas va vamos vais van"),
        emptyList(),
        cues("ahora, luego, mañana, este fin de semana"),
        anchor("Esta tarde [voy a hablar] con Marta.", "Dziś po południu porozmawiam z Martą."),
    ),
    TenseFormation(
        PROGRESSIVE,
        "*Estar* w *presente* + *gerundio*. *Gerundio* się nie zmienia.",
        listOf("estar"),
        auxiliary(PROGRESSIVE, "estoy estás está estamos estáis están"),
        listOf(
            group("*E* zmienia się w *i*", "pedir pidiendo, decir diciendo, venir viniendo"),
            group("*O* zmienia się w *u*", "dormir durmiendo, morir muriendo"),
            group("*-yendo* zamiast *-iendo*", "leer leyendo, oír oyendo, ir yendo"),
        ),
        cues("ahora mismo, en este momento, estos días"),
        anchor("Ahora [está hablando] por teléfono.", "Teraz rozmawia przez telefon."),
    ),
    TenseFormation(
        JUST_DONE,
        "*Acabar* w *presente* + *de* + bezokolicznik. *Acabar* odmienia się regularnie, a bezokolicznik się nie zmienia.",
        listOf("acabar"),
        auxiliary(JUST_DONE, "acabo acabas acaba acabamos acabáis acaban"),
        emptyList(),
        cues("ahora mismo"),
        anchor("[Acabo de hablar] con el médico.", "Właśnie rozmawiałem/rozmawiałam z lekarzem."),
    ),
).associateBy { it.category }
