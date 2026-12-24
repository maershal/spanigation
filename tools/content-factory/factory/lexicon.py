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
        # nn keeps soñar apart from sonar.
        return self.lemma.replace("ñ", "nn").translate(str.maketrans("áéíóúü", "aeiouu"))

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

_NOT_THIRD = ("1sg", "2sg", "1pl", "2pl")
_DOLER = "Doler w znaczeniu „boleć” używa się w trzeciej osobie: me duele, me duelen."
_ONLY_THIRD = "O pogodzie mówi się tylko w trzeciej osobie liczby pojedynczej, np. llueve, nieva."
_WEATHER = dict.fromkeys((*_NOT_THIRD, "3pl", "imp.aff", "imp.neg"), _ONLY_THIRD)
_SOLER = "Soler używa się prawie tylko w presente i imperfecto: suelo, solía."
_NOT_SOLER = ("ind.pret", "ind.perf", "ind.plup", "ind.fut", "ind.futperf", "ind.cond", "ind.condperf", "imp.aff", "imp.neg",
              "peri.ir_a", "peri.estar_ger", "peri.acabar_de", "subj.perf", "subj.impf", "subj.plup", "nf.ger", "nf.part")
_IR = next(verb for verb in CORE if verb.lemma == "ir").full

# Verbs up to A2 and early B1: the next families of the ranking and everyday words that rank low or not at all
# in recordings and debates (desayunar, ducharse). The rule and its exceptions are in tests/test_export.py.
FOURTH = (
    Verb("abandonar", "opuszczać, porzucać"),
    Verb("abrazar", "przytulać, obejmować"),
    Verb("aburrirse", "nudzić się"),
    Verb("aceptar", "przyjmować, akceptować"),
    Verb("acercarse", "zbliżać się, podchodzić"),
    Verb("aclarar", "wyjaśniać"),
    Verb("acompañar", "towarzyszyć, odprowadzać"),
    Verb("aconsejar", "radzić, doradzać"),
    Verb("acostarse", "kłaść się spać", change=("o", "ue")),
    Verb("acostumbrarse", "przyzwyczajać się"),
    Verb("actuar", "działać; grać (na scenie, w filmie)", change=("u", "ú")),
    Verb("adelgazar", "chudnąć"),
    Verb("afectar", "wpływać na, dotyczyć"),
    Verb("afeitarse", "golić się"),
    Verb("agradecer", "dziękować, być wdzięcznym", yo="agradezc"),
    Verb("aguantar", "wytrzymywać, znosić"),
    Verb("ahorrar", "oszczędzać"),
    Verb("alcanzar", "osiągać, dosięgać; doganiać"),
    Verb("alegrarse", "cieszyć się"),
    Verb("alquilar", "wynajmować, wypożyczać"),
    Verb("analizar", "analizować"),
    Verb("añadir", "dodawać"),
    Verb("anunciar", "ogłaszać, zapowiadać"),
    Verb("apagar", "wyłączać, gasić"),
    Verb("aparcar", "parkować"),
    Verb("apetecer", "mieć ochotę (me apetece: mam ochotę)", yo="apetezc"),
    Verb("aplicar", "stosować; nakładać (np. krem)"),
    Verb("apoyar", "popierać, wspierać; opierać"),
    Verb("aprobar", "zdać (egzamin), zaliczyć; zatwierdzać", change=("o", "ue")),
    Verb("aprovechar", "wykorzystywać, korzystać (z okazji)"),
    Verb("apuntar", "zapisywać, notować; celować"),
    Verb("arreglar", "naprawiać; porządkować"),
    Verb("arrepentirse", "żałować (swojej decyzji)", change=("e", "ie")),
    Verb("atacar", "atakować"),
    Verb("atender", "obsługiwać, zajmować się; uważać (np. na lekcji)", change=("e", "ie")),
    Verb("atreverse", "mieć odwagę, ośmielać się"),
    Verb("aumentar", "zwiększać (się), wzrastać"),
    Verb("avisar", "zawiadamiać, uprzedzać"),
    Verb("ayudar", "pomagać"),
    Verb("bailar", "tańczyć"),
    Verb("bajar", "schodzić, zjeżdżać; obniżać"),
    Verb("bañarse", "kąpać się"),
    Verb("barrer", "zamiatać"),
    Verb("besar", "całować"),
    Verb("borrar", "wymazywać, usuwać"),
    Verb("caber", "mieścić się", yo="quep", pret="cup", fut="cabr"),
    Verb("caerse", "przewracać się, upadać", yo="caig"),
    Verb("calentar", "podgrzewać, ogrzewać", change=("e", "ie")),
    Verb("callarse", "milknąć, być cicho"),
    Verb("caminar", "chodzić, iść pieszo"),
    Verb("cansarse", "męczyć się"),
    Verb("cantar", "śpiewać"),
    Verb("cargar", "ładować; dźwigać"),
    Verb("casarse", "brać ślub, pobierać się"),
    Verb("celebrar", "świętować, obchodzić"),
    Verb("cenar", "jeść kolację"),
    Verb("cerrar", "zamykać", change=("e", "ie")),
    Verb("charlar", "gawędzić, rozmawiać"),
    Verb("cobrar", "pobierać opłatę; dostawać wypłatę"),
    Verb("cocinar", "gotować, przyrządzać jedzenie"),
    Verb("coincidir", "zgadzać się, pokrywać się; spotykać się przypadkiem"),
    Verb("colgar", "wieszać; rozłączać się (przez telefon)", change=("o", "ue")),
    Verb("colocar", "umieszczać, układać"),
    Verb("comentar", "komentować, wspominać o czymś"),
    Verb("compartir", "dzielić (się), np. mieszkanie, jedzenie"),
    Verb("comprender", "rozumieć"),
    Verb("comprobar", "sprawdzać, upewniać się", change=("o", "ue")),
    Verb("comunicar", "przekazywać, zawiadamiać"),
    Verb("conducir", "prowadzić (samochód)", yo="conduzc", pret="conduj"),
    Verb("confiar", "ufać", change=("i", "í")),
    Verb("confirmar", "potwierdzać"),
    Verb("conservar", "zachowywać, przechowywać"),
    Verb("consistir", "polegać (na czymś)"),
    Verb("construir", "budować", glide=True),
    Verb("contestar", "odpowiadać"),
    Verb("continuar", "kontynuować, trwać dalej", change=("u", "ú")),
    Verb("controlar", "kontrolować"),
    Verb("convencer", "przekonywać"),
    Verb("convertirse", "stawać się, zamieniać się (w coś)", change=("e", "ie")),
    Verb("copiar", "kopiować, przepisywać; ściągać"),
    Verb("corregir", "poprawiać", change=("e", "i")),
    Verb("correr", "biegać, biec"),
    Verb("corresponder", "odpowiadać (czemuś); należeć się"),
    Verb("cortar", "ciąć, kroić; przerywać"),
    Verb("costar", "kosztować", change=("o", "ue")),
    Verb("crear", "tworzyć"),
    Verb("crecer", "rosnąć", yo="crezc"),
    Verb("cruzar", "przechodzić (przez), przekraczać"),
    Verb("cubrir", "przykrywać, pokrywać", part=("cubierto",)),
    Verb("cuidar", "opiekować się, dbać"),
    Verb("dedicarse", "zajmować się (zawodowo); poświęcać się"),
    Verb("definir", "definiować, określać"),
    Verb("demostrar", "udowadniać, okazywać", change=("o", "ue")),
    Verb("depender", "zależeć"),
    Verb("desaparecer", "znikać", yo="desaparezc"),
    Verb("desarrollar", "rozwijać"),
    Verb("desayunar", "jeść śniadanie"),
    Verb("descansar", "odpoczywać"),
    Verb("descargar", "pobierać (plik); rozładowywać"),
    Verb("describir", "opisywać", part=("descrito",)),
    Verb("descubrir", "odkrywać", part=("descubierto",)),
    Verb("desear", "życzyć; pragnąć"),
    Verb("despedirse", "żegnać się", change=("e", "i")),
    Verb("despertarse", "budzić się", change=("e", "ie")),
    Verb("destruir", "niszczyć", glide=True),
    Verb("devolver", "oddawać, zwracać", change=("o", "ue"), part=("devuelto",)),
    Verb("dibujar", "rysować"),
    Verb("dirigir", "kierować, prowadzić; reżyserować"),
    Verb("discutir", "kłócić się; omawiać"),
    Verb("disfrutar", "cieszyć się (czymś), korzystać (z czegoś)"),
    Verb("divertirse", "dobrze się bawić", change=("e", "ie")),
    Verb("doblar", "składać, zginać; skręcać"),
    Verb("doler", "boleć", change=("o", "ue"), gaps=dict.fromkeys(_NOT_THIRD, _DOLER)),
    Verb("dormirse", "zasypiać", change=("o", "ue")),
    Verb("ducharse", "brać prysznic"),
    Verb("dudar", "wątpić, wahać się"),
    Verb("durar", "trwać"),
    Verb("elegir", "wybierać", change=("e", "i")),
    Verb("empujar", "pchać, popychać"),
    Verb("enamorarse", "zakochiwać się"),
    Verb("encantar", "bardzo się podobać (me encanta: uwielbiam)"),
    Verb("encender", "włączać, zapalać", change=("e", "ie")),
    Verb("encontrarse", "spotykać się; czuć się; znajdować się", change=("o", "ue")),
    Verb("enfadarse", "złościć się, gniewać się"),
    Verb("engordar", "tyć"),
    Verb("enseñar", "uczyć (kogoś); pokazywać"),
    Verb("enterarse", "dowiadywać się"),
    Verb("entregar", "wręczać, oddawać, dostarczać"),
    Verb("entrenar", "trenować"),
    Verb("enviar", "wysyłać", change=("i", "í")),
    Verb("equivocarse", "mylić się"),
    Verb("escoger", "wybierać"),
    Verb("esconder", "chować, ukrywać"),
    Verb("esforzarse", "starać się, wkładać wysiłek", change=("o", "ue")),
    Verb("esquiar", "jeździć na nartach", change=("i", "í")),
    Verb("estropear", "psuć, uszkadzać"),
    Verb("estudiar", "uczyć się, studiować"),
    Verb("evitar", "unikać, zapobiegać"),
    Verb("exigir", "wymagać, żądać"),
    Verb("fabricar", "produkować, wytwarzać"),
    Verb("fallar", "zawodzić, psuć się; nie trafiać"),
    Verb("faltar", "brakować; być nieobecnym"),
    Verb("felicitar", "gratulować, składać życzenia"),
    Verb("firmar", "podpisywać"),
    Verb("formar", "tworzyć; kształcić"),
    Verb("fregar", "zmywać (naczynia), myć (podłogę)", change=("e", "ie")),
    Verb("freír", "smażyć", change=("e", "i"), part=("frito", "freído")),
    Verb("fumar", "palić (papierosy)"),
    Verb("funcionar", "działać, funkcjonować"),
    Verb("gastar", "wydawać (pieniądze); zużywać"),
    Verb("girar", "skręcać; obracać (się)"),
    Verb("grabar", "nagrywać"),
    Verb("gritar", "krzyczeć"),
    Verb("guardar", "przechowywać, chować; zapisywać (plik)"),
    Verb("hervir", "gotować (się), wrzeć", change=("e", "ie")),
    Verb("importar", "mieć znaczenie; importować"),
    Verb("imprimir", "drukować", part=("impreso", "imprimido")),
    Verb("incluir", "zawierać, włączać", glide=True),
    Verb("indicar", "wskazywać"),
    Verb("influir", "wpływać", glide=True),
    Verb("informar", "informować"),
    Verb("insistir", "nalegać, upierać się"),
    Verb("interesar", "interesować"),
    Verb("introducir", "wprowadzać, wkładać", yo="introduzc", pret="introduj"),
    Verb("inventar", "wymyślać, wynajdywać"),
    Verb("invitar", "zapraszać; stawiać (np. kawę)"),
    Verb("irse", "odchodzić, wyjeżdżać", imp_tu="ve", full=_IR | {"imp.aff.2pl": "idos/iros"}),
    Verb("jubilarse", "przechodzić na emeryturę"),
    Verb("lanzar", "rzucać; wprowadzać (na rynek)"),
    Verb("lavar", "myć, prać"),
    Verb("lavarse", "myć się; myć sobie (np. ręce)"),
    Verb("limpiar", "czyścić, sprzątać"),
    Verb("llamarse", "nazywać się, mieć na imię"),
    Verb("llenar", "napełniać, wypełniać"),
    Verb("llorar", "płakać"),
    Verb("llover", "padać (o deszczu)", change=("o", "ue"), gaps=_WEATHER),
    Verb("lograr", "osiągać, zdołać (coś zrobić)"),
    Verb("luchar", "walczyć"),
    Verb("mandar", "wysyłać; rozkazywać"),
    Verb("maquillarse", "malować się, robić (sobie) makijaż"),
    Verb("marcar", "zaznaczać; wybierać (numer); strzelać (gola)"),
    Verb("marcharse", "odchodzić, odjeżdżać"),
    Verb("matar", "zabijać"),
    Verb("medir", "mierzyć; mieć (określony) wzrost", change=("e", "i")),
    Verb("mejorar", "poprawiać (się), ulepszać"),
    Verb("mentir", "kłamać", change=("e", "ie")),
    Verb("merecer", "zasługiwać (na coś)", yo="merezc"),
    Verb("merendar", "jeść podwieczorek", change=("e", "ie")),
    Verb("mezclar", "mieszać"),
    Verb("molestar", "przeszkadzać, drażnić"),
    Verb("montar", "jeździć (np. konno, na rowerze); składać, montować"),
    Verb("morir", "umierać", change=("o", "ue"), part=("muerto",)),
    Verb("mostrar", "pokazywać", change=("o", "ue")),
    Verb("mover", "ruszać, przesuwać", change=("o", "ue")),
    Verb("mudarse", "przeprowadzać się"),
    Verb("nacer", "rodzić się", yo="nazc"),
    Verb("nadar", "pływać"),
    Verb("navegar", "żeglować; przeglądać (internet)"),
    Verb("negar", "zaprzeczać; odmawiać (czegoś)", change=("e", "ie")),
    Verb("nevar", "padać (o śniegu)", change=("e", "ie"), gaps=_WEATHER),
    Verb("notar", "zauważać, odczuwać"),
    Verb("obligar", "zmuszać, zobowiązywać"),
    Verb("observar", "obserwować"),
    Verb("obtener", "otrzymywać, uzyskiwać", change=("e", "ie"), yo="obteng", pret="obtuv", fut="obtendr", imp_tu="obtén"),
    Verb("ocupar", "zajmować"),
    Verb("ofrecer", "oferować, proponować", yo="ofrezc"),
    Verb("oler", "pachnieć; wąchać", change=("o", "hue")),
    Verb("olvidar", "zapominać"),
    Verb("opinar", "sądzić, mieć zdanie"),
    Verb("ordenar", "porządkować; rozkazywać"),
    Verb("organizar", "organizować"),
    Verb("parar", "zatrzymywać (się), przestawać"),
    Verb("parecerse", "być podobnym (do kogoś, czegoś)", yo="parezc"),
    Verb("participar", "brać udział, uczestniczyć"),
    Verb("partir", "wyruszać; dzielić, kroić"),
    Verb("pasear", "spacerować"),
    Verb("pegar", "kleić, przyklejać; bić"),
    Verb("peinarse", "czesać się"),
    Verb("perderse", "gubić się", change=("e", "ie")),
    Verb("perdonar", "wybaczać"),
    Verb("pertenecer", "należeć (do kogoś, czegoś)", yo="pertenezc"),
    Verb("pesar", "ważyć"),
    Verb("pillar", "łapać, przyłapywać (potocznie)"),
    Verb("pintar", "malować"),
    Verb("planchar", "prasować"),
    Verb("practicar", "ćwiczyć, uprawiać (np. sport)"),
    Verb("preferir", "woleć", change=("e", "ie")),
    Verb("preocuparse", "martwić się"),
    Verb("preparar", "przygotowywać"),
    Verb("prestar", "pożyczać (komuś)"),
    Verb("pretender", "zamierzać, chcieć osiągnąć"),
    Verb("probar", "próbować (np. jedzenia); wypróbowywać, sprawdzać", change=("o", "ue")),
    Verb("prohibir", "zabraniać, zakazywać", change=("i", "í")),
    Verb("prometer", "obiecywać"),
    Verb("pronunciar", "wymawiać; wygłaszać"),
    Verb("proponer", "proponować", yo="propong", pret="propus", fut="propondr", part=("propuesto",), imp_tu="propón"),
    Verb("proteger", "chronić"),
    Verb("provocar", "powodować, wywoływać; prowokować"),
    Verb("publicar", "publikować"),
    Verb("quedarse", "zostawać (gdzieś)"),
    Verb("quejarse", "skarżyć się, narzekać"),
    Verb("quemar", "palić, przypalać; parzyć"),
    Verb("quitarse", "zdejmować (z siebie)"),
    Verb("recoger", "zbierać, sprzątać; odbierać"),
    Verb("recomendar", "polecać, zalecać", change=("e", "ie")),
    Verb("recuperar", "odzyskiwać"),
    Verb("reducir", "zmniejszać, ograniczać", yo="reduzc", pret="reduj"),
    Verb("regalar", "dawać w prezencie"),
    Verb("regar", "podlewać", change=("e", "ie")),
    Verb("reírse", "śmiać się", change=("e", "i")),
    Verb("relajarse", "odprężać się, relaksować się"),
    Verb("repartir", "rozdawać, rozdzielać"),
    Verb("repetir", "powtarzać", change=("e", "i")),
    Verb("representar", "przedstawiać, reprezentować"),
    Verb("reservar", "rezerwować"),
    Verb("resfriarse", "przeziębiać się", change=("i", "í")),
    Verb("resolver", "rozwiązywać (problem)", change=("o", "ue"), part=("resuelto",)),
    Verb("respetar", "szanować, przestrzegać"),
    Verb("respirar", "oddychać"),
    Verb("responder", "odpowiadać"),
    Verb("retirar", "wycofywać, zabierać"),
    Verb("reunirse", "spotykać się, zbierać się", change=("u", "ú")),
    Verb("revisar", "sprawdzać, przeglądać"),
    Verb("robar", "kraść"),
    Verb("romper", "łamać, rozbijać, psuć", part=("roto",)),
    Verb("saltar", "skakać"),
    Verb("saludar", "witać (się), pozdrawiać"),
    Verb("secar", "suszyć, wycierać"),
    Verb("señalar", "wskazywać, zaznaczać"),
    Verb("sentarse", "siadać", change=("e", "ie")),
    Verb("sentir", "czuć; żałować", change=("e", "ie")),
    Verb("sentirse", "czuć się", change=("e", "ie")),
    Verb("separarse", "rozstawać się, oddzielać się"),
    Verb("significar", "znaczyć, oznaczać"),
    Verb("soler", "mieć zwyczaj, zwykle (coś robić)", change=("o", "ue"), gaps=dict.fromkeys(_NOT_SOLER, _SOLER)),
    Verb("solucionar", "rozwiązywać (problem)"),
    Verb("sonar", "brzmieć; dzwonić (np. o telefonie)", change=("o", "ue")),
    Verb("soñar", "śnić, marzyć", change=("o", "ue")),
    Verb("sonreír", "uśmiechać się", change=("e", "i")),
    Verb("sorprender", "zaskakiwać, dziwić"),
    Verb("suceder", "zdarzać się, dziać się", gaps=dict.fromkeys(_NOT_THIRD, _EVENT.format("Suceder"))),
    Verb("sufrir", "cierpieć; doznawać"),
    Verb("superar", "pokonywać, przewyższać"),
    Verb("suspender", "oblewać (egzamin); zawieszać, odwoływać"),
    Verb("sustituir", "zastępować", glide=True),
    Verb("tardar", "potrzebować czasu, długo coś robić"),
    Verb("tirar", "rzucać, wyrzucać; ciągnąć"),
    Verb("traducir", "tłumaczyć (na inny język)", yo="traduzc", pret="traduj"),
    Verb("tranquilizarse", "uspokajać się"),
    Verb("unir", "łączyć"),
    Verb("usar", "używać"),
    Verb("vestirse", "ubierać się", change=("e", "i")),
    Verb("viajar", "podróżować"),
    Verb("visitar", "odwiedzać, zwiedzać"),
    Verb("volar", "latać, lecieć", change=("o", "ue")),
)

# Verbs 401-430: common in other lists for learners, but left out of the first 400.
FIFTH = (
    Verb("adquirir", "nabywać, zdobywać", change=("i", "ie")),
    Verb("afirmar", "twierdzić"),
    Verb("agregar", "dodawać (w Hiszpanii częściej añadir)"),
    Verb("amar", "kochać"),
    Verb("asegurar", "zapewniać; ubezpieczać"),
    Verb("avanzar", "posuwać się naprzód, robić postępy"),
    Verb("basar", "opierać (na czymś)"),
    Verb("causar", "powodować"),
    Verb("constituir", "stanowić, tworzyć", glide=True),
    Verb("contener", "zawierać; powstrzymywać", change=("e", "ie"), yo="conteng", pret="contuv", fut="contendr", imp_tu="contén"),
    Verb("declarar", "oświadczać; zeznawać"),
    Verb("destacar", "wyróżniać się; podkreślać"),
    Verb("detener", "zatrzymywać (też o policji)", change=("e", "ie"), yo="deteng", pret="detuv", fut="detendr", imp_tu="detén"),
    Verb("determinar", "ustalać, określać"),
    Verb("disponer", "dysponować (disponer de); rozmieszczać", yo="dispong", pret="dispus", fut="dispondr", part=("dispuesto",), imp_tu="dispón"),
    Verb("enfrentar", "stawiać czoła (częściej enfrentarse a)"),
    Verb("expresar", "wyrażać"),
    Verb("extender", "rozszerzać; rozkładać", change=("e", "ie")),
    Verb("garantizar", "gwarantować, zapewniać"),
    Verb("generar", "wytwarzać, powodować"),
    Verb("identificar", "rozpoznawać, identyfikować"),
    Verb("imponer", "narzucać; nakładać (np. karę)", yo="impong", pret="impus", fut="impondr", part=("impuesto",), imp_tu="impón"),
    Verb("iniciar", "rozpoczynać"),
    Verb("orientar", "ukierunkowywać; doradzać"),
    Verb("permanecer", "pozostawać", yo="permanezc"),
    Verb("poseer", "posiadać"),
    Verb("regresar", "wracać (w Hiszpanii częściej volver)"),
    Verb("salvar", "ratować, ocalać"),
    Verb("sostener", "podtrzymywać; twierdzić", change=("e", "ie"), yo="sosteng", pret="sostuv", fut="sostendr", imp_tu="sostén"),
    Verb("surgir", "pojawiać się, powstawać"),
)

# Their commands exist, but nobody needs them at this level, so the pack with commands leaves them out.
NO_COMMANDS = frozenset("""
    aburrirse afectar aparecer apetecer caber caer caerse cansarse coincidir consistir corresponder costar deber
    depender doler durar encantar enfadarse engordar equivocarse estar estropear existir fallar faltar funcionar gustar
    haber importar interesar llamarse llover merecer molestar morir nacer necesitar nevar ocurrir parecer parecerse
    perderse pertenecer poder preferir pretender querer referirse
    resfriarse resultar saber significar soler sonar suceder sufrir tardar valer
""".split())
# Many things that nobody orders are often forbidden: no te enfades, no tardes, no estés triste.
PROHIBITIONS_IN_USE = frozenset("""
    aburrirse caerse cansarse depender enfadarse equivocarse estar estropear fallar faltar molestar perderse
    pretender resfriarse sufrir tardar
""".split())
NO_PROHIBITIONS = NO_COMMANDS - PROHIBITIONS_IN_USE
# The same rule as for commands: a form that only a table knows would take the place of a useful card.
# States are not going on right now: estoy sabiendo. Some of them do say it in the third person, e.g. me está gustando.
NO_PROGRESSIVE = frozenset("""
    apetecer caber consistir corresponder costar deber depender encantar existir faltar gustar importar interesar llamarse
    merecer parecer parecerse pertenecer poder preferir querer saber significar valer
""".split())
# Nor have they just happened: acabo de costar. Acabo de saberlo is natural, but it means that somebody has found out.
NO_JUST_DONE = NO_PROGRESSIVE | {"desear", "doler", "durar", "necesitar", "pretender", "tardar"}
NO_COMMANDS_FIFTH = frozenset({"causar", "constituir", "poseer", "surgir"})

# Verbs that only test the rules. They have no meanings and are never exported.
PROBES = (
    Verb("averiguar"),
    Verb("reunir", change=("u", "ú")),
    Verb("agredir"), Verb("abolir"),
    Verb("reír", change=("e", "i")),
)

VERBS = {verb.lemma: verb for verb in CORE + SECOND + THIRD + FOURTH + FIFTH + PROBES}
