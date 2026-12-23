"""Hand-written facts about each verb. Meanings are drafts; everything not listed is regular.

A verb must be listed here to be conjugated, so an unknown irregular verb fails loudly.
"""

from dataclasses import dataclass, field

AUXILIARY = "Haber jako czasownik posiłkowy nie tworzy tej formy."
NO_COMMAND = "Haber jako czasownik posiłkowy nie ma dziś używanego rozkaźnika."
HABIDO = "Habido należy do nieosobowego haber (ha habido), a tu haber jest czasownikiem posiłkowym."


@dataclass(frozen=True)
class Verb:
    lemma: str
    pl: str = ""
    change: tuple[str, str] | None = None  # stem vowel, e.g. ("e", "ie")
    yo: str | None = None  # stem of yo in presente; also used in presente de subjuntivo
    subj: str | None = None  # stem of presente de subjuntivo when yo does not give it: sep-
    impf: str | None = None  # stem of imperfecto: ve-
    glide: bool = False  # y before the ending: oye, construye
    pret: str | None = None  # strong stem: tuv-, dij-
    er_pret: bool = False  # an -ar verb with the endings of -er: di, diste
    fut: str | None = None  # tendr-, har-
    part: tuple[str, ...] = ()
    imp_tu: str | None = None  # short command: ten, haz, di
    full: dict[str, str] = field(default_factory=dict)  # whole tables without analysis
    gaps: dict[str, str] = field(default_factory=dict)  # "category" or "category.person" -> Polish reason

    @property
    def id(self) -> str:
        return self.lemma.translate(str.maketrans("áéíóúüñ", "aeiouun"))

    @property
    def pronominal(self) -> bool:
        return self.lemma.endswith("se")

    @property
    def base(self) -> str:
        return self.lemma[:-2] if self.pronominal else self.lemma

    @property
    def root(self) -> str:
        return self.base[:-2]

    @property
    def group(self) -> str:
        return self.base[-2:].replace("í", "i")


_COMPOUND = ("ind.perf", "ind.plup", "ind.futperf", "ind.condperf", "subj.perf", "subj.plup")

CORE = (
    Verb("conseguir", "zdobyć, uzyskać", change=("e", "i")),
    Verb("hablar", "mówić, rozmawiać"),
    Verb("comer", "jeść"),
    Verb("hacer", "robić", yo="hag", pret="hic", fut="har", part=("hecho",), imp_tu="haz"),
    Verb("trabajar", "pracować"),
    Verb("tener", "mieć", change=("e", "ie"), yo="teng", pret="tuv", fut="tendr", imp_tu="ten"),
    Verb("beber", "pić"),
    Verb("comprar", "kupować"),
    Verb("salir", "wychodzić", yo="salg", fut="saldr", imp_tu="sal"),
    Verb("escribir", "pisać", part=("escrito",)),
    Verb("vivir", "mieszkać, żyć"),
    Verb("aprender", "uczyć się"),
    Verb("ser", "być (kimś, jakimś)", imp_tu="sé", full={
        "ind.pres": "soy eres es somos sois son",
        "ind.pret": "fui fuiste fue fuimos fuisteis fueron",
        "ind.impf": "era eras era éramos erais eran",
        "subj.pres": "sea seas sea seamos seáis sean",
    }),
    Verb("estar", "być (gdzieś, w jakimś stanie)", pret="estuv", full={
        "ind.pres": "estoy estás está estamos estáis están",
        "subj.pres": "esté estés esté estemos estéis estén",
    }, gaps={"peri.estar_ger": "Estar nie łączy się z własnym gerundio: nie mówi się „estoy estando”."}),
    Verb("ir", "iść, jechać", imp_tu="ve", full={
        "ind.pres": "voy vas va vamos vais van",
        "ind.pret": "fui fuiste fue fuimos fuisteis fueron",
        "ind.impf": "iba ibas iba íbamos ibais iban",
        "subj.pres": "vaya vayas vaya vayamos vayáis vayan",
        "nf.ger": "yendo",
        "imp.aff.1pl": "vamos/vayamos",
    }),
    Verb("producir", "produkować, wytwarzać", yo="produzc", pret="produj"),
    Verb("pedir", "prosić, zamawiać", change=("e", "i")),
    Verb("dormir", "spać", change=("o", "ue")),
    Verb("decir", "mówić, powiedzieć", change=("e", "i"), yo="dig", pret="dij", fut="dir",
         part=("dicho",), imp_tu="di"),
    Verb("haber", "czasownik posiłkowy w czasach złożonych", pret="hub", fut="habr", full={
        "ind.pres": "he has ha hemos habéis han",
        "subj.pres": "haya hayas haya hayamos hayáis hayan",
    }, gaps={c: AUXILIARY for c in (*_COMPOUND, "peri.estar_ger", "peri.acabar_de")}
         | {"imp.aff": NO_COMMAND, "imp.neg": NO_COMMAND, "nf.part": HABIDO}),
    Verb("levantarse", "wstawać"),
    Verb("ponerse", "zakładać (na siebie), stawać się", yo="pong", pret="pus", fut="pondr",
         part=("puesto",), imp_tu="pon"),
    Verb("oír", "słyszeć", yo="oig", glide=True),
    Verb("leer", "czytać"),
    Verb("volver", "wracać", change=("o", "ue"), part=("vuelto",)),
)

# Common verbs chosen by hand before any corpus was counted.
SECOND = (
    Verb("poder", "móc", change=("o", "ue"), pret="pud", fut="podr", full={"nf.ger": "pudiendo"}),
    Verb("querer", "chcieć, kochać", change=("e", "ie"), pret="quis", fut="querr"),
    Verb("saber", "wiedzieć, umieć", pret="sup", fut="sabr", subj="sep", full={"ind.pres.1sg": "sé"}),
    Verb("venir", "przychodzić, przyjeżdżać (do mówiącego)", change=("e", "ie"), yo="veng", pret="vin",
         fut="vendr", imp_tu="ven"),
    Verb("dar", "dawać", er_pret=True, full={
        "ind.pres.1sg": "doy",
        "subj.pres": "dé des dé demos deis den",
    }),
    Verb("ver", "widzieć, oglądać", yo="ve", impf="ve", part=("visto",)),
    Verb("conocer", "znać, poznawać", yo="conozc"),
    Verb("empezar", "zaczynać", change=("e", "ie")),
    Verb("llegar", "docierać, przyjeżdżać"),
    Verb("buscar", "szukać"),
)

_EVENT = "{} mówi o zdarzeniach, dlatego używa się go tylko w trzeciej osobie."

# With CORE and SECOND they cover the first 100 families of ranking/ranking.tsv.
THIRD = (
    Verb("abrir", "otwierać", part=("abierto",)),
    Verb("acabar", "kończyć, kończyć się"),
    Verb("acordarse", "pamiętać, przypominać sobie", change=("o", "ue")),
    Verb("andar", "chodzić, iść pieszo", pret="anduv"),
    Verb("aparecer", "pojawiać się", yo="aparezc"),
    Verb("caer", "spadać", yo="caig"),
    Verb("cambiar", "zmieniać, wymieniać"),
    Verb("coger", "brać, łapać; jechać (np. autobusem)"),
    Verb("comenzar", "zaczynać, rozpoczynać", change=("e", "ie")),
    Verb("considerar", "uważać za, rozważać"),
    Verb("contar", "opowiadać; liczyć", change=("o", "ue")),
    Verb("creer", "wierzyć; sądzić, uważać"),
    Verb("cumplir", "spełniać; kończyć (lata)"),
    Verb("deber", "musieć, mieć obowiązek; być winnym (np. pieniądze)"),
    Verb("decidir", "decydować"),
    Verb("defender", "bronić", change=("e", "ie")),
    Verb("dejar", "zostawiać; pozwalać"),
    Verb("echar", "rzucać, wrzucać, nalewać"),
    Verb("encontrar", "znajdować, spotykać", change=("o", "ue")),
    Verb("entender", "rozumieć", change=("e", "ie")),
    Verb("entrar", "wchodzić"),
    Verb("escuchar", "słuchać"),
    Verb("esperar", "czekać; mieć nadzieję"),
    Verb("establecer", "ustanawiać, ustalać", yo="establezc"),
    Verb("existir", "istnieć"),
    Verb("explicar", "wyjaśniać, tłumaczyć"),
    Verb("fijarse", "zwracać uwagę, przyglądać się"),
    Verb("ganar", "wygrywać; zarabiać"),
    Verb("gustar", "podobać się (komuś), smakować (komuś)"),
    Verb("imaginar", "wyobrażać sobie"),
    Verb("intentar", "próbować, starać się"),
    Verb("jugar", "grać (w grę, w piłkę), bawić się", change=("u", "ue")),
    Verb("llamar", "wołać, dzwonić, nazywać"),
    Verb("llevar", "nosić, nieść; zabierać (dokądś)"),
    Verb("mantener", "utrzymywać", change=("e", "ie"), yo="manteng", pret="mantuv", fut="mantendr", imp_tu="mantén"),
    Verb("meter", "wkładać"),
    Verb("mirar", "patrzeć, oglądać"),
    Verb("necesitar", "potrzebować"),
    Verb("ocurrir", "zdarzać się, dziać się", gaps={p: _EVENT.format("Ocurrir") for p in ("1sg", "2sg", "1pl", "2pl")}),
    Verb("pagar", "płacić"),
    Verb("parecer", "wydawać się, wyglądać na", yo="parezc"),
    Verb("pasar", "przechodzić; spędzać (czas); dziać się"),
    Verb("pensar", "myśleć", change=("e", "ie")),
    Verb("perder", "gubić, tracić; przegrywać", change=("e", "ie")),
    Verb("permitir", "pozwalać, umożliwiać"),
    Verb("plantear", "stawiać (pytanie, problem), proponować"),
    Verb("preguntar", "pytać"),
    Verb("presentar", "przedstawiać, prezentować"),
    Verb("quedar", "umawiać się (z kimś); zostawać (np. o czasie, rzeczach)"),
    Verb("quitar", "zabierać, usuwać, zdejmować"),
    Verb("realizar", "wykonywać, przeprowadzać"),
    Verb("recibir", "otrzymywać; przyjmować (gości)"),
    Verb("reconocer", "rozpoznawać; przyznawać", yo="reconozc"),
    Verb("recordar", "pamiętać, przypominać", change=("o", "ue")),
    Verb("referirse", "odnosić się do, mieć na myśli", change=("e", "ie")),
    Verb("resultar", "okazywać się"),
    Verb("sacar", "wyjmować, wyciągać"),
    Verb("seguir", "iść dalej, kontynuować; podążać za", change=("e", "i")),
    Verb("servir", "służyć; podawać (jedzenie)", change=("e", "i")),
    Verb("subir", "wchodzić (na górę), wsiadać; podnosić"),
    Verb("suponer", "przypuszczać, zakładać; oznaczać, pociągać za sobą", yo="supong", pret="supus", fut="supondr", part=("supuesto",), imp_tu="supón"),
    Verb("terminar", "kończyć"),
    Verb("tocar", "dotykać; grać (na instrumencie); przypadać (o kolejce)"),
    Verb("tomar", "brać; pić, jeść"),
    Verb("traer", "przynosić, przywozić", yo="traig", pret="traj"),
    Verb("tratar", "traktować; dotyczyć (tratar de, tratar sobre); próbować (tratar de + bezokolicznik)"),
    Verb("utilizar", "używać, wykorzystywać"),
    Verb("valer", "kosztować, być wartym", yo="valg", fut="valdr"),
    Verb("vender", "sprzedawać"),
    Verb("votar", "głosować"),
)

# Described and compared with Wiktionary, but not in any pack yet.
NEXT = (
    Verb("agradecer", "dziękować, być wdzięcznym", yo="agradezc"),
    Verb("apoyar", "popierać, wspierać; opierać"),
    Verb("aprobar", "zatwierdzać; zdawać (egzamin)", change=("o", "ue")),
    Verb("ayudar", "pomagać"),
    Verb("bajar", "schodzić, zjeżdżać; obniżać"),
    Verb("cerrar", "zamykać", change=("e", "ie")),
    Verb("comentar", "komentować, wspominać o czymś"),
    Verb("contestar", "odpowiadać"),
    Verb("costar", "kosztować", change=("o", "ue")),
    Verb("crear", "tworzyć"),
    Verb("depender", "zależeć"),
    Verb("estudiar", "uczyć się, studiować"),
    Verb("evitar", "unikać, zapobiegać"),
    Verb("exigir", "wymagać, żądać"),
    Verb("faltar", "brakować"),
    Verb("funcionar", "działać, funkcjonować"),
    Verb("garantizar", "gwarantować, zapewniać"),
    Verb("importar", "mieć znaczenie; importować"),
    Verb("incluir", "zawierać, włączać", glide=True),
    Verb("interesar", "interesować"),
    Verb("mandar", "wysyłać; rozkazywać"),
    Verb("morir", "umierać", change=("o", "ue"), part=("muerto",)),
    Verb("mover", "ruszać, przesuwać", change=("o", "ue")),
    Verb("ofrecer", "oferować, proponować", yo="ofrezc"),
    Verb("olvidar", "zapominać"),
    Verb("preparar", "przygotowywać"),
    Verb("proponer", "proponować", yo="propong", pret="propus", fut="propondr", part=("propuesto",), imp_tu="propón"),
    Verb("repetir", "powtarzać", change=("e", "i")),
    Verb("responder", "odpowiadać"),
    Verb("señalar", "wskazywać, zaznaczać"),
    Verb("sentarse", "siadać", change=("e", "ie")),
    Verb("sentir", "czuć; żałować", change=("e", "ie")),
    Verb("suceder", "zdarzać się, dziać się", gaps={p: _EVENT.format("Suceder") for p in ("1sg", "2sg", "1pl", "2pl")}),
    Verb("tirar", "rzucać, wyrzucać; ciągnąć"),
)

_ONLY_THIRD = "Czasownik zjawiska pogody: używa się go w trzeciej osobie."
_SOLER = "Soler nie ma tej formy w normalnym użyciu."

# Verbs that only test the rules. They have no meanings and are never exported.
PROBES = (
    Verb("averiguar"),
    Verb("enviar", change=("i", "í")),
    Verb("continuar", change=("u", "ú")),
    Verb("reunir", change=("u", "ú")),
    Verb("prohibir", change=("i", "í")),
    Verb("construir", glide=True),
    Verb("caber", yo="quep", pret="cup", fut="cabr"),
    Verb("agredir"), Verb("abolir"),
    Verb("vestirse", change=("e", "i")),
    Verb("soler", change=("o", "ue"), gaps={c: _SOLER for c in (
        "ind.fut", "ind.futperf", "ind.cond", "ind.condperf", "imp.aff", "imp.neg",
        "peri.ir_a", "peri.estar_ger", "peri.acabar_de")}),
    Verb("llover", change=("o", "ue"), gaps={p: _ONLY_THIRD for p in ("1sg", "2sg", "1pl", "2pl")}
         | {"imp.aff": _ONLY_THIRD, "imp.neg": _ONLY_THIRD}),
    Verb("imprimir", part=("impreso", "imprimido")),
    Verb("reír", change=("e", "i")),
    Verb("freír", change=("e", "i"), part=("frito", "freído")),
)

VERBS = {verb.lemma: verb for verb in CORE + SECOND + THIRD + NEXT + PROBES}
