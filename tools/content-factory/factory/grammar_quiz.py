"""Draft sentences for the quizzes in content/grammar/. Every guide names its five by ID, so never renumber them.

The packs of the subjunctive and of prohibitions still wait for the owner. The few forms needed from them come with the
sentences, exactly as those packs have them, so the draft can be imported before or after them.
"""

from .engine import conjugate
from .export import _build, _form

ID = "grammar-quiz-01"
SOURCE = ("Zdania i objaśnienia napisane przez AI do przewodników gramatycznych. Formy z własnego silnika odmiany. "
          "Szkic, niezatwierdzony do nauki.")
UNAPPROVED = ("subj.pres", "imp.neg")

# Topic, level, then the target form, the sentence, its meaning and the reason.
QUIZZES = (
    ("Ser vs estar", "A2", (
        ("ser.pres.3pl", "Mis padres ___ de Sevilla, pero viven en Madrid.",
         "Moi rodzice są z Sewilli, ale mieszkają w Madrycie.", "Podajesz pochodzenie, więc ser: son."),
        ("estar.pres.3pl", "¿Dónde ___ las llaves? No las encuentro.",
         "Gdzie są klucze? Nie mogę ich znaleźć.", "Pytasz, gdzie coś się znajduje, więc estar: están."),
        ("ser.pres.3sg", "La reunión ___ en la segunda planta, a las diez.",
         "Zebranie jest na drugim piętrze, o dziesiątej.",
         "Zebranie się odbywa, a miejsce i godzinę wydarzenia podaje ser: es."),
        ("estar.pres.3sg", "No te comas ese melocotón, que todavía ___ verde.",
         "Nie jedz tej brzoskwini, bo jest jeszcze niedojrzała.",
         "Chodzi o stan owocu, nie o jego kolor, więc estar: está verde znaczy „jest niedojrzały”."),
        ("estar.impf.3sg", "Cuando llegamos, la tienda ya ___ cerrada.",
         "Kiedy dotarliśmy/dotarłyśmy, sklep był już zamknięty.",
         "Zamknięty sklep to wynik zmiany, więc estar. Tak było już wcześniej, w tle: estaba."),
    )),
    ("Por vs para", "B1", (
        ("pasar.pres.1sg", "Todas las mañanas ___ por el parque para ir al trabajo.",
         "Codziennie rano przechodzę przez park w drodze do pracy.",
         "Por el parque podaje trasę, a para ir al trabajo cel. Pasar jest regularny: paso."),
        ("pagar.pret.1pl", "Ayer ___ treinta euros por estas entradas.",
         "Wczoraj zapłaciliśmy/zapłaciłyśmy trzydzieści euro za te bilety.",
         "Pieniądze w zamian za bilety to wymiana, więc por. Jednorazowa płatność z wczoraj, więc indefinido: pagamos."),
        ("servir.pres.3sg", "Esta aplicación ___ para aprender idiomas.",
         "Ta aplikacja służy do nauki języków.",
         "Nauka jest celem, więc para. Servir zmienia e na i: sirve."),
        ("salir.pres.3sg", "Mañana el tren ___ para Zaragoza a las ocho.",
         "Jutro pociąg odjeżdża do Saragossy o ósmej.",
         "Saragossa jest kierunkiem, więc salir para. O rozkładzie jazdy możesz mówić w presente: sale."),
        ("venir.pret.3sg", "Ana no ___ a la cena por un problema en el trabajo.",
         "Ana nie przyszła na kolację z powodu problemu w pracy.",
         "Problem jest przyczyną, więc por. Venir ma w indefinido temat vin-: vino."),
    )),
    ("Subjuntivo vs indicativo", "B1", (
        ("decir.subj.pres.2sg", "Quiero que me ___ la verdad.",
         "Chcę, żebyś powiedział/powiedziała mi prawdę.",
         "Chcesz czegoś od innej osoby, więc po que stoi subjuntivo: digas."),
        ("llegar.subj.pres.1sg", "Cuando ___ a Madrid, te llamaré.",
         "Kiedy dotrę do Madrytu, zadzwonię do ciebie.",
         "Przyjazd dopiero nastąpi, więc po cuando stoi subjuntivo: llegue. Gu zachowuje wymowę g."),
        ("estar.pres.3sg", "No contesta. A lo mejor ___ en una reunión.",
         "Nie odbiera. Może jest na zebraniu.",
         "A lo mejor znaczy „może”, ale łączy się z indicativo: está."),
        ("estar.subj.pres.3sg", "No creo que la farmacia ___ abierta a estas horas.",
         "Nie sądzę, żeby apteka była o tej porze otwarta.",
         "Zaprzeczona opinia, więc subjuntivo. Otwarta apteka to stan: esté."),
        ("beber.subj.pres.2sg", "Hace mucho calor. Es importante que ___ mucha agua.",
         "Jest bardzo gorąco. Ważne, żebyś pił/piła dużo wody.",
         "Es importante que ocenia, a nie informuje, więc subjuntivo: bebas."),
    )),
    ("Indefinido vs imperfecto", "A2", (
        ("ser.impf.1sg", "Cuando yo ___ pequeño, vivíamos en un pueblo.",
         "Kiedy byłem mały, mieszkaliśmy na wsi.",
         "Opisujesz dawny okres bez podanych granic, więc imperfecto: era."),
        ("ver.pret.1sg", "Ayer ___ a Marta en el supermercado.",
         "Wczoraj widziałem/widziałam Martę w supermarkecie.",
         "Jedno wydarzenie z wczoraj, więc indefinido: vi. Polskie „widziałem” jest niedokonane, ale to nie decyduje."),
        ("preparar.impf.3sg", "Mientras Luis ___ la cena, yo ponía la mesa.",
         "Kiedy Luis przygotowywał kolację, ja nakrywałem/nakrywałam do stołu.",
         "Dwie czynności toczą się równolegle, więc imperfecto: preparaba."),
        ("pasar.pret.1pl", "El año pasado ___ dos semanas en Canarias.",
         "W zeszłym roku spędziliśmy/spędziłyśmy dwa tygodnie na Wyspach Kanaryjskich.",
         "Dwa tygodnie w zakończonym roku to zamknięta całość, więc indefinido: pasamos."),
        ("comprar.pret.3pl", "En 2015 mis tíos ___ una casa en la playa.",
         "W 2015 roku wujek i ciocia kupili dom nad morzem.",
         "Jedno wydarzenie z podaną datą, więc indefinido: compraron."),
    )),
    ("Rozkazy z zaimkami", "B1", (
        ("sentarse.imp.aff.2sg", "Carlos, ___ aquí, a mi lado.",
         "Carlos, usiądź tutaj, obok mnie.",
         "Polecenie, więc te dopisujesz na końcu. Akcent wypada na trzecią sylabę od końca: siéntate."),
        ("lavarse.imp.aff.2pl", "Niños, ___ las manos antes de comer.",
         "Dzieci, umyjcie ręce przed jedzeniem.",
         "Lavad + os: przed os znika -d, więc lavaos."),
        ("levantarse.imp.aff.2pl", "Chicos, ___ ya, que son las ocho.",
         "Chłopaki, wstawajcie już, bo jest ósma.",
         "Levantad + os: przed os znika -d, więc levantaos. Levantaros to bezokolicznik."),
        ("acercarse.imp.aff.3sg", "Señora Ruiz, ___ un poco, por favor.",
         "Proszę podejść trochę bliżej, pani Ruiz.",
         "Mówisz do usted, więc na końcu stoi se. Akcent zostaje na sylabie cer, trzeciej od końca, więc piszesz é: acérquese. Przed e piszesz qu zamiast c."),
        ("acostarse.imp.neg.2sg", "Ana, ___ tan tarde hoy.",
         "Ana, nie kładź się dziś tak późno.",
         "Zakaz: te stoi osobno, przed czasownikiem w presente de subjuntivo: no te acuestes."),
    )),
)


def build() -> dict:
    exercises, forms, builds = [], [], []
    for topic, level, sentences in QUIZZES:
        for target, es, pl, why in sentences:
            exercises.append({"id": f"{ID}.{len(exercises) + 1:02d}", "level": level, "topic": topic, "formIds": [target],
                              "es": es, "pl": pl, "whyPl": why})
            form = next(f for f in conjugate(target.split(".")[0])[0] if f.id == target)
            if form.category in UNAPPROVED:
                forms.append(form)
    for form in forms:
        builds += [_build(form, a.text, a.rule, a.blocks) for a in form.answers if a.blocks]
    return {"schemaVersion": 1, "packId": ID, "titlePl": "Zdania do przewodników gramatycznych", "locale": "es-ES",
            "source": SOURCE, "verbs": [], "forms": [_form(f) for f in forms], "exercises": exercises, "builds": builds}
