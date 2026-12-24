"""One shared note for each tense. Drafts written by AI, reviewed like every other Polish text."""


def _note(category: str, meaning: str, cues: str, contrast: str, pitfall: str, *examples: tuple[str, str, str]) -> dict:
    return {"category": category, "meaningPl": meaning, "cuesPl": cues, "pitfallPl": pitfall, "contrastPl": contrast,
            "examples": [{"es": es, "pl": pl, "whyPl": why} for es, pl, why in examples]}


# The note for ind.pret lives in the starter deck.
NOTES = {note["category"]: note for note in (
    _note("ind.pres",
          "Presente opisuje to, co dzieje się teraz, co regularnie się powtarza albo jest stale prawdziwe. "
          "Może też mówić o zaplanowanej, bliskiej przyszłości.",
          "Określenia ahora, todos los días, normalmente, los lunes często towarzyszą presente, ale same nie wybierają czasu.",
          "Trabajo en casa to zwyczaj albo stan. Estoy trabajando podkreśla czynność, która właśnie trwa.",
          "Polskie „zrobię” wygląda jak czas teraźniejszy, ale mówi o przyszłości. Po hiszpańsku hago to „robię”, "
          "a „zrobię” to zwykle voy a hacer albo haré.",
          ("Trabajo en casa los viernes.", "W piątki pracuję w domu.", "Stały zwyczaj, powtarzany co tydzień."),
          ("Vivimos en Sevilla desde hace dos años.", "Mieszkamy w Sewilli od dwóch lat.",
           "Sytuacja zaczęła się wcześniej i trwa do dziś."),
          ("¿Qué haces? Leo el periódico.", "Co robisz? Czytam gazetę.", "Czynność w chwili rozmowy."),
          ("Mañana salimos a las ocho.", "Jutro wychodzimy o ósmej.", "Zaplanowana, bliska przyszłość.")),
    _note("ind.impf",
          "Pretérito imperfecto pokazuje przeszłość od środka: tło, stan, zwyczaj albo czynność w toku, "
          "bez wskazywania jej końca.",
          "Określenia antes, de pequeño, todos los veranos, mientras często towarzyszą imperfecto, ale same nie wybierają czasu.",
          "Reguła filmu: imperfecto buduje tło (co trwało lub zwykle się działo?), indefinido przesuwa akcję (co się wydarzyło?).",
          "Samo długie trwanie nie wystarcza. Gdy podajesz zamknięty okres, np. tres años, zwykle potrzebujesz indefinido: "
          "viví tres años en Madrid.",
          ("De pequeño vivía cerca del mar.", "W dzieciństwie mieszkałem blisko morza.", "Dawny stan bez wskazania końca."),
          ("Todos los veranos íbamos a la playa.", "Każdego lata jeździliśmy na plażę.", "Powtarzający się dawny zwyczaj."),
          ("Leía en el sofá cuando sonó el teléfono.", "Czytałem na kanapie, kiedy zadzwonił telefon.",
           "Czytanie to tło, telefon to wydarzenie."),
          ("Eran las diez y llovía.", "Była dziesiąta i padało.", "Godzina i pogoda opisują tło.")),
    _note("ind.perf",
          "Pretérito perfecto compuesto łączy przeszłość z teraźniejszością: zdarzenie należy do okresu, który jeszcze trwa, "
          "albo jego skutek jest ważny teraz.",
          "Określenia hoy, esta semana, todavía no, alguna vez często towarzyszą perfecto, ale same nie wybierają czasu.",
          "W większości Hiszpanii powiesz hoy he comido pronto, ale ayer comí pronto. Dzisiejszy dzień jeszcze trwa, "
          "wczorajszy jest zamknięty.",
          "Nie rozdzielaj haber i imiesłowu: ya lo he visto, nie he ya visto. Imiesłów po haber się nie odmienia: ella ha vuelto.",
          ("Hoy he desayunado en casa.", "Dziś jadłem śniadanie w domu.", "Dzisiejszy dzień jeszcze trwa."),
          ("¿Has estado alguna vez en Granada?", "Byłeś kiedyś w Granadzie?", "Pytanie o doświadczenie z całego życia do teraz."),
          ("Todavía no hemos comprado las entradas.", "Jeszcze nie kupiliśmy biletów.", "Brak biletów jest ważny teraz."),
          ("He perdido las llaves y no puedo entrar.", "Zgubiłem klucze i nie mogę wejść.", "Skutek trwa: nadal stoję przed drzwiami.")),
    _note("ind.fut",
          "Futuro simple mówi o przyszłości: przewiduje, zapowiada albo obiecuje. "
          "Może też wyrażać przypuszczenie o tym, co dzieje się teraz.",
          "Określenia mañana, la semana que viene, algún día często towarzyszą futuro, ale same nie wybierają czasu.",
          "Voy a llamar a Ana to zwykle zamiar albo plan. Llamaré a Ana brzmi jak obietnica lub zapowiedź. "
          "W wielu sytuacjach pasują obie formy.",
          "Po si w znaczeniu „jeśli” nie używaj futuro. Mówimy „si llueve, nos quedaremos en casa”, "
          "choć po polsku jest „jeśli będzie padać”.",
          ("Mañana lloverá en el norte.", "Jutro na północy będzie padać.", "Przewidywanie."),
          ("Te llamaré esta noche.", "Zadzwonię do ciebie dziś wieczorem.", "Obietnica."),
          ("Si tengo tiempo, iré a verte.", "Jeśli będę mieć czas, przyjdę do ciebie.",
           "Po si stoi presente, a futuro mówi o skutku."),
          ("¿Dónde está Luis? Estará en casa.", "Gdzie jest Luis? Pewnie jest w domu.", "Przypuszczenie o chwili obecnej.")),
    _note("imp.aff",
          "Imperativo afirmativo służy do poleceń, próśb, rad i zaproszeń. Nie ma formy yo.",
          "Zwroty por favor, venga, anda często towarzyszą rozkazom, ale rozkaz może też stać sam.",
          "Tú i vosotros nie biorą formy z subjuntivo: habla, hablad. Usted, nosotros i ustedes biorą formę "
          "z presente de subjuntivo: hable, hablemos, hablen.",
          "Zakaz tworzymy inaczej: habla, ale no hables. Zaimek dołączamy na końcu rozkazu, np. siéntate, "
          "a w zakazie stoi przed czasownikiem: no te sientes.",
          ("Abre la ventana, por favor.", "Otwórz okno, proszę.", "Prośba do jednej osoby, z którą jesteś na ty."),
          ("Chicos, sentaos aquí.", "Usiądźcie tutaj, chłopaki.", "Vosotros: przed os znika -d (wyjątek: idos od irse)."),
          ("Siga todo recto y gire a la derecha.", "Proszę iść prosto i skręcić w prawo.", "Wskazówki dla osoby na usted."),
          ("Ven a cenar con nosotros.", "Przyjdź do nas na kolację.", "Zaproszenie. Ven to krótka forma dla tú.")),
    # Below: the fourteen categories of the drafts in out/. Where Spanish hides the gender, Polish shows both.
    _note("ind.plup",
          "Pluscuamperfecto mówi o czymś, co wydarzyło się przed innym momentem w przeszłości.",
          "Określenia ya, todavía no, antes, hasta entonces często towarzyszą pluscuamperfecto, ale same nie wybierają czasu.",
          "Cuando llegué, empezó la película: film zaczął się w chwili mojego przyjścia albo zaraz potem. "
          "Cuando llegué, ya había empezado la película: zaczął się wcześniej.",
          "Polski zwykle nie oznacza osobno wcześniejszego zdarzenia, więc łatwo zapomnieć o tym czasie. "
          "Imiesłów po haber się nie odmienia: las tiendas habían cerrado.",
          ("Cuando llegué al andén, el tren ya había salido.", "Kiedy dotarłem/dotarłam na peron, pociąg już odjechał.",
           "Odjazd był wcześniejszy niż dotarcie na peron."),
          ("Marta no vino porque había perdido el autobús.", "Marta nie przyszła, bo uciekł jej autobus.",
           "Najpierw uciekł autobus, dlatego potem Marta nie przyszła."),
          ("Nos dijeron que habían reservado una mesa.", "Powiedzieli/powiedziały nam, że zarezerwowali/zarezerwowały stolik.",
           "Rezerwacja była wcześniejsza niż rozmowa o niej.")),
    _note("ind.cond",
          "Condicional simple mówi, co by się stało w pewnych warunkach. Służy też do uprzejmych próśb i rad "
          "oraz do mówienia o przyszłości widzianej z przeszłości.",
          "Zwroty yo en tu lugar, en ese caso, con más tiempo często towarzyszą condicional, ale same nie wybierają czasu.",
          "Iré mañana to zapowiedź: pójdę jutro. Iría mañana to możliwość zależna od warunku: poszedłbym/poszłabym jutro.",
          "Po si w znaczeniu „gdyby” nie używaj condicional. Mówimy si tuviera tiempo, iría, a nie si tendría tiempo. "
          "Nieregularne tematy są te same co w futuro: tendría, haría, podría.",
          ("¿Podrías cerrar la puerta?", "Czy mógłbyś/mogłabyś zamknąć drzwi?", "Uprzejma prośba do osoby, z którą jesteś na ty."),
          ("Yo en tu lugar hablaría con ella.", "Na twoim miejscu porozmawiałbym/porozmawiałabym z nią.", "Rada."),
          ("Con más dinero viviríamos en el centro.", "Mając więcej pieniędzy, mieszkalibyśmy/mieszkałybyśmy w centrum.",
           "Skutek zależy od warunku, który nie jest spełniony."),
          ("Carlos dijo que llamaría por la tarde.", "Carlos powiedział, że zadzwoni po południu.",
           "Przyszłość widziana z przeszłości. Po polsku stoi tu czas przyszły.")),
    _note("imp.neg",
          "Imperativo negativo służy do zakazów, ostrzeżeń i próśb, żeby czegoś nie robić. Nie ma formy yo.",
          "Zwroty por favor, nunca, tan, tanto często towarzyszą zakazom, ale zakaz może też stać sam.",
          "Przy tú i vosotros zakaz ma inną formę niż polecenie: habla, ale no hables; hablad, ale no habléis. "
          "Przy usted i ustedes forma czasownika jest ta sama: hable, no hable.",
          "Zaimek stoi między no a czasownikiem: no te levantes. W poleceniu twierdzącym dołączamy go na końcu: levántate.",
          ("No toques eso, está caliente.", "Nie dotykaj tego, jest gorące.", "Ostrzeżenie dla osoby, z którą jesteś na ty."),
          ("No os preocupéis, hay tiempo.", "Nie martwcie się, jest czas.", "Vosotros: zaimek os stoi przed czasownikiem."),
          ("No aparque aquí, por favor.", "Proszę tu nie parkować.", "Prośba do osoby na usted."),
          ("No salgas sin abrigo.", "Nie wychodź bez płaszcza.", "Temat salg- jest taki sam jak w yo salgo.")),
    _note("subj.pres",
          "Presente de subjuntivo mówi o tym, czego ktoś chce, w co wątpi albo co ocenia, zamiast podawać to jako fakt. "
          "Dotyczy teraźniejszości albo przyszłości.",
          "Po quiero que, es importante que, no creo que, para que stoi subjuntivo. "
          "Po cuando używaj go wtedy, gdy mowa o przyszłości.",
          "Creo que viene podaje moje zdanie jako informację, więc stoi indicativo. No creo que venga wyraża wątpliwość, "
          "więc stoi subjuntivo.",
          "Po polskim „żeby” stoi forma na -ł, a po hiszpańsku presente de subjuntivo: quiero que vengas. "
          "Gdy po querer obie czynności dotyczą tej samej osoby, użyj bezokolicznika: quiero ir.",
          ("Quiero que me llames mañana.", "Chcę, żebyś do mnie jutro zadzwonił/zadzwoniła.", "Życzenie wobec innej osoby."),
          ("Cuando llegues a casa, escríbeme.", "Kiedy dotrzesz do domu, napisz do mnie.",
           "Po cuando mowa o czymś, co dopiero nastąpi."),
          ("No creo que llueva hoy.", "Nie sądzę, żeby dziś padało.", "Wątpliwość."),
          ("Ojalá tengamos buen tiempo.", "Oby była ładna pogoda.", "Życzenie. Po ojalá stoi subjuntivo.")),
    _note("nf.ger",
          "Gerundio pokazuje czynność w toku albo sposób, w jaki coś się dzieje. Nie odmienia się przez osoby ani liczby.",
          "Często stoi po estar, seguir i llevar, np. sigo trabajando. Może też odpowiadać na pytanie ¿cómo?",
          "Gerundio opisuje, jak ktoś coś robi: salió corriendo. Po przyimku stoi bezokolicznik: antes de salir, "
          "a nie antes de saliendo.",
          "Gerundio zwykle nie określa rzeczownika jak polskie „mówiący”: chłopiec mówiący po hiszpańsku to el niño que habla "
          "español. Dołączony zaimek wymaga znaku akcentu: levantándose.",
          ("Aprendo español viendo series.", "Uczę się hiszpańskiego, oglądając seriale.", "Sposób nauki, odpowiedź na ¿cómo?"),
          ("Seguimos esperando el autobús.", "Nadal czekamy na autobus.", "Seguir + gerundio: czynność trwa dalej."),
          ("Salió corriendo de la oficina.", "Wybiegł/wybiegła z biura.", "Gerundio podaje sposób wyjścia.")),
    _note("nf.part",
          "Participio najczęściej nazywa wynik czynności. Z haber tworzy czasy złożone, a po estar i przy rzeczowniku "
          "działa jak przymiotnik.",
          "Stoi po formach haber, np. he, había, habré, a także po estar i ser oraz przy rzeczowniku.",
          "Po haber imiesłów się nie zmienia: hemos abierto las ventanas. Po estar zgadza się w rodzaju i liczbie: "
          "las ventanas están abiertas.",
          "Kilka częstych imiesłowów jest nieregularnych: hecho, dicho, visto, puesto, escrito, abierto, vuelto, roto. "
          "Nie mówi się hacido ani escribido.",
          ("Hemos abierto las ventanas.", "Otworzyliśmy/otworzyłyśmy okna.", "Po haber zostaje abierto, choć okien jest kilka."),
          ("Las tiendas están cerradas.", "Sklepy są zamknięte.", "Po estar imiesłów zgadza się z las tiendas."),
          ("Tengo una carta escrita a mano.", "Mam list napisany odręcznie.", "Przy rzeczowniku: escrita, bo una carta.")),
    _note("subj.impf",
          "Imperfecto de subjuntivo wyraża życzenia, wątpliwości i oceny osadzone w przeszłości oraz warunki mało realne teraz. "
          "Formy na -ra i na -se znaczą tu to samo; w rozmowie częstsze są te na -ra.",
          "Często stoi po quería que, me gustaría que, ojalá, si i como si.",
          "Quiero que vengas mówi, czego chcę teraz. Quería que vinieras mówi, czego chciałem/chciałam wtedy.",
          "Po si w znaczeniu „gdyby” stoi subjuntivo, a condicional dopiero w skutku: si tuviera tiempo, iría. "
          "Forma nosotros ma znak akcentu: habláramos, hablásemos.",
          ("Si yo tuviera más tiempo, aprendería a cocinar.",
           "Gdybym miał/miała więcej czasu, nauczyłbym/nauczyłabym się gotować.", "Warunek, który teraz nie jest spełniony."),
          ("Mis padres querían que yo estudiara Medicina.", "Moi rodzice chcieli, żebym studiował/studiowała medycynę.",
           "Życzenie z przeszłości."),
          ("Habla como si lo supiera todo.", "Mówi, jakby wszystko wiedział/wiedziała.", "Po como si stoi tu subjuntivo."),
          ("Ojalá hiciese menos calor.", "Żeby tak było mniej gorąco.", "Życzenie mało realne. Tak samo: hiciera.")),
    _note("peri.ir_a",
          "Ir a + infinitivo mówi o planach i zamiarach oraz o tym, co zaraz się stanie. "
          "W rozmowie to bardzo częsty sposób mówienia o przyszłości.",
          "Określenia ahora, luego, mañana, este fin de semana często towarzyszą tej konstrukcji, ale same jej nie wybierają.",
          "Va a llover powiesz, gdy widzisz ciemne chmury. Lloverá częściej brzmi jak prognoza. Często pasują obie formy.",
          "Nie pomijaj a: voy a comer. Zaimek stoi przed formą ir albo na końcu bezokolicznika: me voy a duchar, voy a ducharme.",
          ("Este fin de semana vamos a pintar la cocina.", "W ten weekend pomalujemy kuchnię.", "Plan."),
          ("¡Cuidado, te vas a caer!", "Uważaj, bo się przewrócisz!", "Widać, że coś zaraz się stanie."),
          ("¿Qué vas a pedir de postre?", "Co zamówisz na deser?", "Pytanie o zamiar.")),
    _note("peri.estar_ger",
          "Estar + gerundio podkreśla, że czynność trwa właśnie teraz albo w obecnym, przejściowym okresie.",
          "Określenia ahora mismo, en este momento, estos días często towarzyszą tej konstrukcji, ale same jej nie wybierają.",
          "Leo mucho to zwyczaj. Estoy leyendo una novela mówi o książce, której jeszcze nie skończyłem/skończyłam, "
          "nawet jeśli w tej chwili leży na półce.",
          "O planach nie mów estoy saliendo mañana, tylko salgo mañana albo voy a salir mañana. "
          "Czasowników stanu, np. saber i poder, zwykle nie używa się w tej konstrukcji.",
          ("No puedo hablar, estoy conduciendo.", "Nie mogę rozmawiać, prowadzę.", "Czynność trwa w chwili rozmowy."),
          ("¿Qué estáis haciendo? Estamos poniendo la mesa.", "Co robicie? Nakrywamy do stołu.",
           "Pytanie i odpowiedź dotyczą tej chwili."),
          ("Estos días estoy durmiendo mal.", "Ostatnio źle sypiam.", "Przejściowy okres, a nie sama chwila rozmowy.")),
    _note("peri.acabar_de",
          "Acabar de + infinitivo mówi, że coś stało się przed chwilą. Acabar stoi tu w presente, choć mowa o przeszłości.",
          "Konstrukcja sama znaczy „przed chwilą”, więc nie potrzebuje określenia czasu.",
          "He comido mówi, że już jadłem/jadłam. Acabo de comer dodaje, że było to przed chwilą.",
          "Acabo de salir to „właśnie wyszedłem/wyszłam”, a nie „kończę wychodzić”. Z przeczeniem sens bywa inny: "
          "no acabo de entenderlo znaczy „nie do końca to rozumiem”.",
          ("Acabo de llegar a casa.", "Właśnie wróciłem/wróciłam do domu.", "Powrót był przed chwilą."),
          ("El tren acaba de salir.", "Pociąg właśnie odjechał.", "Odjazd był przed chwilą."),
          ("Acabamos de conocernos.", "Dopiero co się poznaliśmy/poznałyśmy.",
           "Zaimek jest dołączony do bezokolicznika. Można też: nos acabamos de conocer.")),
    _note("ind.futperf",
          "Futuro compuesto mówi, że coś będzie już zakończone przed pewnym momentem w przyszłości. "
          "Wyraża też przypuszczenie o tym, co już się stało.",
          "Określenia para el lunes, para entonces, dentro de un año często towarzyszą temu czasowi, ale same go nie wybierają.",
          "Terminaré el lunes: skończę w poniedziałek. Para el lunes habré terminado: w poniedziałek będę już po wszystkim.",
          "Ten czas nie zawsze dotyczy przyszłości. ¿Y Ana? Habrá salido znaczy „pewnie wyszła”.",
          ("Para las ocho ya habremos cenado.", "O ósmej będziemy już po kolacji.", "Kolacja skończy się przed ósmą."),
          ("Dentro de un año habré acabado la carrera.", "Za rok będę już po studiach.",
           "Koniec studiów nastąpi przed wskazanym momentem."),
          ("No contesta. Se habrá dormido.", "Nie odbiera. Pewnie zasnął/zasnęła.", "Przypuszczenie o tym, co już się stało.")),
    _note("ind.condperf",
          "Condicional compuesto mówi najczęściej, co by się stało w przeszłości, gdyby warunki były inne.",
          "Zwroty yo en tu lugar, en ese caso, con más tiempo często towarzyszą temu czasowi, ale same go nie wybierają.",
          "Iría dotyczy teraźniejszości albo przyszłości: poszedłbym/poszłabym. Habría ido dotyczy przeszłości: "
          "wtedy bym poszedł/poszła, ale tak się nie stało.",
          "Po si w znaczeniu „gdyby” nie używaj tej formy: nie si habría sabido, tylko si hubiera sabido. "
          "W skutku usłyszysz obie formy: habría venido albo hubiera venido.",
          ("Yo no habría dicho nada.", "Ja bym nic nie powiedział/powiedziała.", "Ocena czegoś, co już się wydarzyło."),
          ("Con un mapa no nos habríamos perdido.", "Z mapą byśmy się nie zgubili/zgubiły.", "Mapy nie było, dlatego się zgubiliśmy/zgubiłyśmy."),
          ("Si me lo hubieras pedido, te habría ayudado.",
           "Gdybyś mnie o to poprosił/poprosiła, pomógłbym/pomogłabym ci.", "Po si w znaczeniu „gdyby” stoi subjuntivo, a w skutku condicional.")),
    _note("subj.perf",
          "Pretérito perfecto compuesto de subjuntivo mówi o czymś już zakończonym, gdy zdanie wymaga subjuntivo. "
          "Po cuando lub hasta que może też dotyczyć przyszłości.",
          "Często stoi po me alegro de que, no creo que, es posible que.",
          "Me alegro de que vengas: cieszę się, że przyjdziesz. Me alegro de que hayas venido: cieszę się, "
          "że przyszedłeś/przyszłaś.",
          "Polskie „że” nie podpowiada trybu. Mówimy creo que ha salido, ale no creo que haya salido.",
          ("Me alegro de que hayáis venido.", "Cieszę się, że przyszliście/przyszłyście.", "Ocena czegoś, co już się stało."),
          ("Es posible que hayan perdido el tren.", "Możliwe, że spóźnili/spóźniły się na pociąg.",
           "Przypuszczenie o przeszłości."),
          ("Cuando hayas terminado, avísame.", "Kiedy skończysz, daj mi znać.", "Najpierw koniec, potem wiadomość. Oba w przyszłości.")),
    _note("subj.plup",
          "Pluscuamperfecto de subjuntivo mówi o niespełnionych warunkach i życzeniach z przeszłości. Stoi też tam, "
          "gdzie zdanie wymaga subjuntivo, a coś wydarzyło się przed innym momentem w przeszłości. "
          "Formy z hubiera i hubiese znaczą to samo.",
          "Często stoi po si, ojalá, como si i po ocenach z przeszłości, np. me sorprendió que.",
          "Si tuviera dinero mówi o teraz. Si hubiera tenido dinero mówi o przeszłości, której nie da się już zmienić.",
          "Polskie „gdybym wiedział/wiedziała” pasuje do obu sytuacji. Hiszpański je rozróżnia: si lo supiera (teraz), "
          "si lo hubiera sabido (wtedy).",
          ("Si hubiéramos salido antes, habríamos llegado a tiempo.",
           "Gdybyśmy wyszli/wyszły wcześniej, zdążylibyśmy/zdążyłybyśmy.", "Warunek niespełniony w przeszłości."),
          ("Ojalá hubieras estado allí.", "Szkoda, że cię tam nie było.", "Życzenie, które się nie spełniło."),
          ("Me sorprendió que no hubiesen llamado.", "Zdziwiło mnie, że nie zadzwonili/zadzwoniły.",
           "Brak telefonu był wcześniejszy niż zdziwienie. Tak samo: hubieran llamado.")),
)}
