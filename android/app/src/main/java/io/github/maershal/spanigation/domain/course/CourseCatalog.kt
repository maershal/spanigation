package io.github.maershal.spanigation.domain.course

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseStep.Level
import io.github.maershal.spanigation.domain.course.CourseStep.Milestone
import io.github.maershal.spanigation.domain.library.ChangeKind.ACCENT
import io.github.maershal.spanigation.domain.library.ChangeKind.IRREGULAR
import io.github.maershal.spanigation.domain.library.ChangeKind.REGULAR
import io.github.maershal.spanigation.domain.library.ChangeKind.SPELLING
import io.github.maershal.spanigation.domain.library.ChangeKind.STEM

/**
 * The optional path, in the order of the screen. New levels go to the end with the next free number: neither the database
 * nor any other code has to change, and a step must keep its ID, because the progress is stored under it.
 *
 * The levels of one tense never share a form. Their sizes on the bundled library are written down in `CourseCatalogTest`.
 */
object CourseCatalog {
    /** Levels with a pattern shared by hundreds of verbs take only the frequent ones. */
    private const val FREQUENT = 200

    private val AR = setOf("ar")
    private val ER = setOf("er")
    private val IR = setOf("ir")

    /** Changes that in *presente* only the form *yo* has. *Presente de subjuntivo* takes them over in every person. */
    private val YO_CHANGES = setOf("+g", "+ig", "c->zc", "c->g", "+e")
    private val VOWEL_CHANGES = setOf("e->ie", "i->ie", "o->ue", "u->ue", "o->hue", "e->i", "o->u")

    val steps: List<CourseStep> = listOf(
        Level(
            1, "*Presente*: regularne *-ar*", VerbCategory.PRESENT,
            CourseRule(setOf(REGULAR), AR, isPronominal = false, maxRank = FREQUENT),
            "hablo, trabajas",
            "Odrzuć *-ar* i dodaj końcówkę osoby: *hablar* → *hablo*. " +
                "Końcówka mówi, kto wykonuje czynność, więc zaimek *yo* zwykle można pominąć. " +
                "Forma dla *vosotros* ma znak akcentu.",
        ),
        Level(
            2, "*Presente*: regularne *-er*", VerbCategory.PRESENT,
            CourseRule(setOf(REGULAR), ER, isPronominal = false),
            "comes, bebemos",
            "Odrzuć *-er* i dodaj końcówkę: *comer* → *comes*. " +
                "Dla *yo* końcówka jest taka sama jak przy *-ar*, a w pozostałych osobach zamiast *a* pojawia się *e*.",
        ),
        Level(
            3, "*Presente*: regularne *-ir*", VerbCategory.PRESENT,
            CourseRule(setOf(REGULAR), IR, isPronominal = false),
            "vivís, abro",
            "Końcówki są takie jak przy *-er*, z wyjątkiem dwóch osób. " +
                "Dla *nosotros* jest *-imos*, a dla *vosotros* *-ís*: *vivir* → *vivís*.",
        ),
        Level(
            4, "*Presente*: czasowniki zwrotne (*-se*)", VerbCategory.PRESENT,
            CourseRule(setOf(REGULAR), isPronominal = true),
            "me llamo, te duchas",
            "Zaimek zmienia się razem z osobą: *me, te, se, nos, os, se*. " +
                "Stoi przed czasownikiem, a końcówki są zwykłe: *llamarse* → *me llamo*, *ducharse* → *te duchas*. " +
                "Wpisuj formę razem z zaimkiem *me, te, se, nos, os*.",
            guideId = "zaimki-osobowe-i-ty",
        ),
        Level(
            5, "*Presente*: najważniejsze nieregularne", VerbCategory.PRESENT,
            CourseRule(setOf(IRREGULAR)),
            "soy, voy, estoy",
            "To najczęstsze czasowniki, a ich form trzeba nauczyć się na pamięć: *soy, voy, estoy, doy, sé*. " +
                "*Ser* i *estar* znaczą „być”, ale nie są wymienne. O różnicy mówi poradnik.",
            guideId = "ser-vs-estar",
        ),
        Level(
            6, "*Presente*: zmiana w „*yo*” (*-go, -zco, -igo*)", VerbCategory.PRESENT,
            CourseRule(setOf(STEM), stemTags = YO_CHANGES),
            "tengo, conozco, oigo",
            "W tych czasownikach forma *yo* ma własny temat: *tengo, salgo, hago, conozco, oigo*. " +
                "Warto ją dobrze zapamiętać, bo z niej powstaje później *presente de subjuntivo*.",
            guideId = "saber-vs-conocer",
        ),
        Level(
            7, "*Presente*: oboczność *e* → *ie*", VerbCategory.PRESENT,
            CourseRule(setOf(STEM), stemTags = setOf("e->ie", "i->ie")),
            "pienso, quiero, empiezo",
            "W tych czasownikach *e* pod akcentem zmienia się w *ie*: *pensar* → *pienso*, *querer* → *quiero*. Tak samo *i* w *adquirir*: *adquiero*. " +
                "Dla *nosotros* i *vosotros* akcent pada na końcówkę, więc zmiany nie ma.",
        ),
        Level(
            8, "*Presente*: oboczność *o* → *ue*", VerbCategory.PRESENT,
            CourseRule(setOf(STEM), stemTags = setOf("o->ue", "u->ue", "o->hue")),
            "puedo, vuelvo, duermo",
            "W tych czasownikach *o* pod akcentem zmienia się w *ue*: *poder* → *puedo*, *dormir* → *duermo*. " +
                "Tak samo zachowuje się *u* w *jugar*, a *oler* dostaje na początku *h*: *huelo*. Dla *nosotros* i *vosotros* zmiany nie ma.",
        ),
        Level(
            9, "*Presente*: *e* → *i*, *-y-*, akcent i pisownia", VerbCategory.PRESENT,
            CourseRule(setOf(STEM, ACCENT, SPELLING), stemTags = setOf("e->i", "+y")),
            "pido, construyo, cojo",
            "Część czasowników na *-ir* zmienia *e* w *i*: *pedir* → *pido*, a takie jak *construir* dostają *y*: *construyo*. " +
                "Dla *nosotros* i *vosotros* tych zmian nie ma: *pedimos, construimos*. " +
                "Czasem dochodzi tylko akcent (*enviar* → *envío*) albo zmienia się zapis, żeby wymowa została ta sama (*coger* → *cojo*).",
        ),
        Milestone(
            1, "Kamień 1: *Presente* w zdaniach", listOf(VerbCategory.PRESENT),
            "Teraz *presente* w całych zdaniach. Przeczytaj całe zdanie, a potem wpisz brakującą formę. Polskie znaczenie zobaczysz po sprawdzeniu.",
        ),
        Level(
            10, "*Perfecto*: regularne (*-ado, -ido*)", VerbCategory.PERFECT,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "he hablado, he comido",
            "Ten czas składa się z *haber* i imiesłowu. Odmienia się tylko *haber*: *he, has, ha, hemos, habéis, han*. " +
                "Imiesłów ma *-ado* dla *-ar* oraz *-ido* dla *-er* i *-ir*, i nigdy się tu nie zmienia.",
        ),
        Level(
            11, "*Perfecto*: nieregularne imiesłowy i akcent", VerbCategory.PERFECT,
            CourseRule(setOf(IRREGULAR, ACCENT)),
            "he hecho, he vuelto, he leído",
            "Kilkanaście częstych czasowników ma własny imiesłów: *he abierto, he dicho, he hecho, he vuelto*. " +
                "Gdy przed *-ido* stoi *a*, *e* lub *o*, pojawia się znak akcentu: *leer* → *he leído*.",
        ),
        Level(
            12, "*Indefinido*: regularne *-ar*", VerbCategory.PRETERITE,
            CourseRule(setOf(REGULAR), AR, maxRank = FREQUENT),
            "hablé, trabajó",
            "Ten czas opowiada o zdarzeniach zakończonych w przeszłości. " +
                "Znak akcentu mają formy *yo* i *él*. Jest ważny: *hablo* znaczy „mówię”, a *habló* „mówił” lub „mówiła”.",
        ),
        Level(
            13, "*Indefinido*: regularne *-er* i *-ir*", VerbCategory.PRETERITE,
            CourseRule(setOf(REGULAR), ER + IR, maxRank = FREQUENT),
            "comí, vivió",
            "Czasowniki na *-er* i *-ir* mają tu te same końcówki: *comer* → *comí*, *vivir* → *viví*. " +
                "Znak akcentu znowu stoi tylko w formach *yo* i *él*.",
        ),
        Level(
            14, "*Indefinido*: pisownia (*-car, -gar, -zar, -y-*)", VerbCategory.PRETERITE,
            CourseRule(setOf(SPELLING, ACCENT)),
            "busqué, llegué, leyó",
            "Dla *yo* zapis się zmienia, żeby wymowa została ta sama: *buscar* → *busqué*, *llegar* → *llegué*, *empezar* → *empecé*. " +
                "Między samogłoskami *i* zmienia się w trzeciej osobie w *y*: *leer* → *leyó*. " +
                "Krótkie *vi* i *vio* nie mają znaku akcentu, a *leíste* go dostaje.",
        ),
        Level(
            15, "*Indefinido*: oboczność w 3. osobie", VerbCategory.PRETERITE,
            CourseRule(setOf(STEM), stemTags = setOf("e->i", "o->u")),
            "pidió, durmió, sintió",
            "Zmiana dotyczy czasowników na *-ir* i tylko trzeciej osoby, pojedynczej i mnogiej. " +
                "*E* zmienia się w *i*, a *o* w *u*: *pedir* → *pidió*, *dormir* → *durmió*.",
        ),
        Level(
            16, "*Indefinido*: mocne rdzenie i nieregularne", VerbCategory.PRETERITE,
            CourseRule(setOf(IRREGULAR)),
            "fui, tuve, hizo",
            "Te czasowniki mają osobny temat i końcówki bez znaku akcentu: *tuve, estuve, pude, hizo, dije, vine*. " +
                "*Ser* i *ir* mają w tym czasie te same formy, np. *fui*. Znaczenie wynika ze zdania.",
            guideId = "indefinido-vs-imperfecto",
        ),
        Milestone(
            2, "Kamień 2: *Perfecto* i *indefinido* w zdaniach", listOf(VerbCategory.PERFECT, VerbCategory.PRETERITE),
            "W Hiszpanii *perfecto* łączy zdarzenie z teraźniejszością, np. ze słowem *hoy*, a *indefinido* mówi o zamkniętej przeszłości, np. ze słowem *ayer*. " +
                "Zwróć uwagę na określenia czasu w zdaniu.",
            guideId = "indefinido-vs-imperfecto",
        ),
        Level(
            17, "*Imperfecto*: regularne", VerbCategory.IMPERFECT,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "hablaba, comía",
            "Ten czas opisuje tło, zwyczaje i czynności w toku. " +
                "Dla *-ar* końcówki zaczynają się od *-aba*, dla *-er* i *-ir* od *-ía*. Formy *yo* i *él* są takie same: *hablaba*.",
        ),
        Level(
            18, "*Imperfecto*: cztery wyjątki (*ser, ir, irse, ver*)", VerbCategory.IMPERFECT,
            CourseRule(setOf(IRREGULAR, STEM)),
            "era, íbamos, veía",
            "Więcej wyjątków w tym czasie nie ma. *Ser* ma formy *era, eras, éramos*, *ir* i *irse* mają temat *ib-*: *íbamos*, " +
                "a *ver* zachowuje *e*: *veía*.",
            guideId = "indefinido-vs-imperfecto",
        ),
        Milestone(
            3, "Kamień 3: *Imperfecto* w zdaniach", listOf(VerbCategory.IMPERFECT),
            "Teraz *imperfecto* w całych zdaniach. Szukaj w nich zwyczaju, opisu albo czynności, która trwała.",
            guideId = "indefinido-vs-imperfecto",
        ),
        Level(
            19, "*Futuro simple*: regularne", VerbCategory.FUTURE,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "hablaré, comerás",
            "Końcówkę dodaje się do całego bezokolicznika: *hablar* → *hablaré*. " +
                "Jest ta sama dla *-ar*, *-er* i *-ir*. Znaku akcentu nie ma tylko forma *nosotros*.",
        ),
        Level(
            20, "*Futuro simple*: nieregularne rdzenie i akcent", VerbCategory.FUTURE,
            CourseRule(setOf(IRREGULAR, ACCENT)),
            "tendré, haré, podré",
            "Końcówki są zwykłe, a zmienia się tylko temat: *tener* → *tendré*, *poder* → *podré*, *hacer* → *haré*, *salir* → *saldrás*. " +
                "Temat jest taki sam we wszystkich osobach. *Oír* i *sonreír* tracą tylko znak akcentu z bezokolicznika: *oiré, sonreiré*.",
        ),
        Milestone(
            4, "Kamień 4: *Futuro simple* w zdaniach", listOf(VerbCategory.FUTURE),
            "Teraz *futuro simple* w całych zdaniach. Ta próba ma mniej pytań niż inne, bo zdań do *futuro simple* na ścieżce jest na razie osiem.",
        ),
        Level(
            21, "Rozkazy: regularne", VerbCategory.COMMAND,
            CourseRule(setOf(REGULAR), isPronominal = false, maxRank = FREQUENT),
            "habla, hablad",
            "Dla *tú* rozkaz wygląda jak forma *él* w *presente*: *habla*. " +
                "Dla *vosotros* końcowe *-r* bezokolicznika zmienia się w *-d*: *hablad*. " +
                "W grzecznościowych *usted* i *ustedes* oraz w formie *nosotros* samogłoska się zamienia: *hable, coma, hablemos*.",
            guideId = "imperativo-zaimki",
        ),
        Level(
            22, "Rozkazy: zwrotne (*-se*) i akcent", VerbCategory.COMMAND,
            CourseRule(setOf(REGULAR, ACCENT, SPELLING, STEM, IRREGULAR), isPronominal = true),
            "levántate, levantaos",
            "W rozkazie zaimek stoi na końcu i pisze się go razem z czasownikiem: *levántate*. " +
                "Znak akcentu pokazuje, że akcent nie zmienił miejsca. " +
                "Przed *os* znika *-d*: *levantaos* (wyjątek to *irse*: *idos*), a przed *nos* znika *-s*: *levantémonos*.",
            guideId = "imperativo-zaimki",
        ),
        Level(
            23, "Rozkazy: nieregularne i zmiany tematu", VerbCategory.COMMAND,
            CourseRule(setOf(IRREGULAR, STEM, SPELLING, ACCENT), isPronominal = false),
            "ven, haz, busque",
            "Kilka czasowników ma dla *tú* bardzo krótką formę: *ven, haz*. " +
                "Forma *usted* często ma temat z formy *yo*: *tengo* → *tenga*, a czasem inny zapis: *busque*. " +
                "Osobno zapamiętaj *sea, vaya, dé*. Forma *vosotros* jest zawsze regularna.",
            guideId = "imperativo-zaimki",
        ),
        Milestone(
            5, "Kamień 5: Rozkazy w zdaniach", listOf(VerbCategory.COMMAND),
            "Teraz rozkazy w całych zdaniach. Zwróć uwagę, do kogo ktoś mówi: *tú, usted, vosotros* czy *ustedes*.",
            guideId = "imperativo-zaimki",
        ),
        Level(
            24, "*Condicional simple*: regularne", VerbCategory.CONDITIONAL,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "hablaría, comerías",
            "Ten czas odpowiada polskiemu „zrobiłbym”, „zrobiłabym”. " +
                "Końcówkę dodaje się do całego bezokolicznika: *hablar* → *hablaría*. Każda forma ma znak akcentu na *í*.",
            guideId = "zdania-z-si",
        ),
        Level(
            25, "*Condicional simple*: nieregularne", VerbCategory.CONDITIONAL,
            CourseRule(setOf(IRREGULAR, ACCENT)),
            "tendría, haría",
            "Nieregularne tematy są te same co w *futuro simple*: *tener* → *tendría*, *hacer* → *haría*. Końcówki się nie zmieniają.",
            guideId = "zdania-z-si",
        ),
        Level(
            26, "Zakazy: regularne", VerbCategory.PROHIBITION,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "no hables, no comáis",
            "Zakaz to *no* i forma *presente de subjuntivo*: *no hables*. " +
                "Samogłoski się zamieniają: *-ar* dostaje *e*, a *-er* i *-ir* dostają *a*. " +
                "Zaimek stoi przed czasownikiem: *no te levantes*. Wpisuj formę razem z *no*.",
            guideId = "imperativo-zaimki",
        ),
        Level(
            27, "Zakazy: nieregularne i 5 wyjątków", VerbCategory.PROHIBITION,
            CourseRule(setOf(IRREGULAR, STEM, SPELLING, ACCENT), withUnexplained = true),
            "no vayas, no seas",
            "Większość tych form bierze temat z formy *yo* w *presente*, a czasem zmienia się zapis: *no busques*. " +
                "Osobno trzeba zapamiętać pięć czasowników: *ser, ir, irse, estar* i *dar*, np. *no seas, no vayas*.",
            guideId = "imperativo-zaimki",
        ),
        Milestone(
            6, "Kamień 6: *Condicional* i zakazy", listOf(VerbCategory.CONDITIONAL, VerbCategory.PROHIBITION),
            "Teraz *condicional simple* i zakazy w całych zdaniach, po pięć pytań. Zwróć uwagę, czy zdanie mówi, co ktoś by zrobił, " +
                "czy czego ma nie robić. Zakaz wpisuj razem z *no*.",
            guideId = "imperativo-zaimki",
        ),
        Level(
            28, "*Subjuntivo presente*: regularne", VerbCategory.SUBJUNCTIVE_PRESENT,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "hable, coma",
            "Odrzuć końcówkę bezokolicznika i zamień samogłoski: *-ar* dostaje *e*, a *-er* i *-ir* dostają *a*. " +
                "Formy *yo* i *él* są takie same: *hable*. " +
                "Czasowniki takie jak *poder* są regularne tylko dla *nosotros* i *vosotros*: *podamos*.",
            guideId = "subjuntivo",
        ),
        Level(
            29, "*Subjuntivo presente*: pisownia i *-go, -zco, -y-*", VerbCategory.SUBJUNCTIVE_PRESENT,
            CourseRule(setOf(SPELLING, STEM), stemTags = YO_CHANGES + "+y"),
            "busque, conozca, tengas",
            "Temat z formy *yo* zostaje we wszystkich osobach: *tengo* → *tengas*, *conozco* → *conozca*. " +
                "Czasowniki na *-car*, *-gar* i *-zar* zmieniają zapis, żeby wymowa została ta sama: *buscar* → *busque*.",
            guideId = "subjuntivo",
        ),
        Level(
            30, "*Subjuntivo presente*: oboczności i wyjątki", VerbCategory.SUBJUNCTIVE_PRESENT,
            CourseRule(setOf(STEM, ACCENT, IRREGULAR), stemTags = VOWEL_CHANGES, withUnexplained = true),
            "sea, vaya, esté",
            "Samogłoska zmienia się jak w *presente*. " +
                "Gdy w czasowniku na *-ir* zmienia się *e* lub *o*, dla *nosotros* i *vosotros* jest *i* lub *u*: *sintamos, durmamos*. " +
                "Osobno trzeba zapamiętać *ser, ir, irse, estar, dar, haber* i *saber*, np. *sea, vaya, esté, dé, haya, sepa*.",
            guideId = "subjuntivo",
        ),
        Level(
            31, "*Pluscuamperfecto*: regularne", VerbCategory.PLUPERFECT,
            CourseRule(setOf(REGULAR), maxRank = FREQUENT),
            "había hablado, habías comido",
            "Ten czas mówi o tym, co stało się wcześniej niż inne zdarzenie w przeszłości. " +
                "Składa się z *haber* w *imperfecto* i imiesłowu: *había hablado*. Imiesłów się nie zmienia.",
        ),
        Level(
            32, "*Pluscuamperfecto*: nieregularne", VerbCategory.PLUPERFECT,
            CourseRule(setOf(IRREGULAR, ACCENT)),
            "había hecho, habías vuelto",
            "Imiesłowy są te same co w *perfecto*: *he hecho* → *había hecho*. Inny jest tylko czas *haber*.",
        ),
        Milestone(
            7, "Kamień 7: *Subjuntivo* i *pluscuamperfecto*", listOf(VerbCategory.SUBJUNCTIVE_PRESENT, VerbCategory.PLUPERFECT),
            "Teraz *presente de subjuntivo* i *pluscuamperfecto* w całych zdaniach, po pięć pytań. *Subjuntivo* zapowiadają tu np. *quiero que, para que, ojalá*, " +
                "a *pluscuamperfecto* mówi o tym, co stało się wcześniej niż inne zdarzenie w przeszłości.",
            guideId = "subjuntivo",
        ),
    )

    val levels: List<Level> = steps.filterIsInstance<Level>()
    val milestones: List<Milestone> = steps.filterIsInstance<Milestone>()

    /**
     * Topics whose sentences ask for more than the form: the choice of a mood that the path has not taught by then, or of
     * a tense without its name. They stay in the quizzes.
     */
    val OTHER_TOPICS: Set<String> = setOf("Subjuntivo vs indicativo", "W zdaniu")

    fun step(id: String?): CourseStep? = steps.find { it.id == id }

    fun after(step: CourseStep): CourseStep? = steps.getOrNull(steps.indexOf(step) + 1)
}
