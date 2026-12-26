"""Expected forms here are typed by hand, never produced by the engine."""

import json
from pathlib import Path

import pytest

from factory.engine import CATEGORIES, FIVE, SIX, conjugate, is_regular, result_of, source_of
from factory.lexicon import CORE, FIFTH, FOURTH, NO_COMMANDS, NO_COMMANDS_FIFTH, NO_COMMANDS_SIXTH, NO_PROHIBITIONS_FIFTH, NO_PROHIBITIONS_SIXTH, PROBES, SECOND, SIXTH, THIRD, VERBS

ROOT = Path(__file__).resolve().parents[3]


def table(lemma):
    return {(f.category, f.person): [a.text for a in f.answers] for f in conjugate(lemma)[0]}


def load(path):
    return json.loads((ROOT / path).read_text("utf-8"))


def test_starter_deck_forms_and_blocks_are_identical():
    deck = load("content/talia-startowa-01.json")
    forms = {f.id: f for v in deck["verbs"] for f in conjugate(v["lemma"])[0]}
    assert len(deck["forms"]) == 72
    for expected in deck["forms"]:
        assert [a.text for a in forms[expected["id"]].answers] == expected["answers"]
    for expected in deck["builds"]:
        blocks = [
            {"op": "replace", "from": b[1], "to": b[2]} if b[0] == "replace" else {"op": b[0], "text": b[1]}
            for b in forms[expected["formId"]].answers[0].blocks]
        assert blocks == expected["blocks"], expected["formId"]
    assert {v["lemma"]: v["regularity"] == "regular" for v in deck["verbs"]} == {
        v["lemma"]: is_regular(v["lemma"]) for v in deck["verbs"]}


def test_madrid_forms_are_identical():
    pack = load("docs/madryt-demo.json")
    forms = {f.id: [a.text for a in f.answers] for v in pack["verbs"] for f in conjugate(v["lemma"])[0]}
    for expected in pack["forms"]:
        assert forms[expected["id"]] == expected["answers"]


ROWS = """
hablar ind.fut: hablaré hablarás hablará hablaremos hablaréis hablarán
hablar subj.pres: hable hables hable hablemos habléis hablen
tener ind.pres: tengo tienes tiene tenemos tenéis tienen
decir ind.pres: digo dices dice decimos decís dicen
decir ind.pret: dije dijiste dijo dijimos dijisteis dijeron
decir ind.cond: diría dirías diría diríamos diríais dirían
oír ind.pres: oigo oyes oye oímos oís oyen
oír ind.fut: oiré oirás oirá oiremos oiréis oirán
leer ind.pret: leí leíste leyó leímos leísteis leyeron
dormir subj.pres: duerma duermas duerma durmamos durmáis duerman
pedir subj.pres: pida pidas pida pidamos pidáis pidan
producir ind.pres: produzco produces produce producimos producís producen
producir ind.pret: produje produjiste produjo produjimos produjisteis produjeron
ser ind.impf: era eras era éramos erais eran
ir ind.impf: iba ibas iba íbamos ibais iban
estar subj.pres: esté estés esté estemos estéis estén
buscar ind.pret: busqué buscaste buscó buscamos buscasteis buscaron
pagar subj.pres: pague pagues pague paguemos paguéis paguen
averiguar subj.pres: averigüe averigües averigüe averigüemos averigüéis averigüen
empezar subj.pres: empiece empieces empiece empecemos empecéis empiecen
jugar ind.pres: juego juegas juega jugamos jugáis juegan
enviar ind.pres: envío envías envía enviamos enviáis envían
continuar subj.pres: continúe continúes continúe continuemos continuéis continúen
reunir ind.pres: reúno reúnes reúne reunimos reunís reúnen
prohibir ind.pres: prohíbo prohíbes prohíbe prohibimos prohibís prohíben
construir ind.pres: construyo construyes construye construimos construís construyen
construir ind.pret: construí construiste construyó construimos construisteis construyeron
conocer subj.pres: conozca conozcas conozca conozcamos conozcáis conozcan
reír ind.pres: río ríes ríe reímos reís ríen
caber ind.pres: quepo cabes cabe cabemos cabéis caben
agredir ind.pret: agredí agrediste agredió agredimos agredisteis agredieron
abolir ind.pres: abolo aboles abole abolimos abolís abolen
sentir subj.pres: sienta sientas sienta sintamos sintáis sientan
poder ind.pres: puedo puedes puede podemos podéis pueden
poder ind.pret: pude pudiste pudo pudimos pudisteis pudieron
querer ind.pres: quiero quieres quiere queremos queréis quieren
querer ind.pret: quise quisiste quiso quisimos quisisteis quisieron
querer ind.fut: querré querrás querrá querremos querréis querrán
saber ind.pres: sé sabes sabe sabemos sabéis saben
saber ind.pret: supe supiste supo supimos supisteis supieron
saber subj.pres: sepa sepas sepa sepamos sepáis sepan
venir ind.pres: vengo vienes viene venimos venís vienen
venir ind.pret: vine viniste vino vinimos vinisteis vinieron
dar ind.pres: doy das da damos dais dan
dar ind.pret: di diste dio dimos disteis dieron
dar ind.impf: daba dabas daba dábamos dabais daban
ver ind.pres: veo ves ve vemos veis ven
ver ind.pret: vi viste vio vimos visteis vieron
ver ind.impf: veía veías veía veíamos veíais veían
ver subj.pres: vea veas vea veamos veáis vean
conocer ind.pres: conozco conoces conoce conocemos conocéis conocen
empezar ind.pret: empecé empezaste empezó empezamos empezasteis empezaron
llegar ind.pret: llegué llegaste llegó llegamos llegasteis llegaron
conseguir subj.pres: consiga consigas consiga consigamos consigáis consigan
andar ind.pret: anduve anduviste anduvo anduvimos anduvisteis anduvieron
aparecer ind.pres: aparezco apareces aparece aparecemos aparecéis aparecen
caer ind.pres: caigo caes cae caemos caéis caen
caer ind.pret: caí caíste cayó caímos caísteis cayeron
coger ind.pres: cojo coges coge cogemos cogéis cogen
contar ind.pres: cuento cuentas cuenta contamos contáis cuentan
comenzar ind.pret: comencé comenzaste comenzó comenzamos comenzasteis comenzaron
creer ind.pret: creí creíste creyó creímos creísteis creyeron
defender ind.pres: defiendo defiendes defiende defendemos defendéis defienden
encontrar ind.pres: encuentro encuentras encuentra encontramos encontráis encuentran
entender ind.pres: entiendo entiendes entiende entendemos entendéis entienden
establecer ind.pres: establezco estableces establece establecemos establecéis establecen
explicar ind.pret: expliqué explicaste explicó explicamos explicasteis explicaron
jugar ind.pret: jugué jugaste jugó jugamos jugasteis jugaron
mantener ind.pres: mantengo mantienes mantiene mantenemos mantenéis mantienen
mantener ind.pret: mantuve mantuviste mantuvo mantuvimos mantuvisteis mantuvieron
morir ind.pres: muero mueres muere morimos morís mueren
morir ind.pret: morí moriste murió morimos moristeis murieron
pagar ind.pret: pagué pagaste pagó pagamos pagasteis pagaron
parecer ind.pres: parezco pareces parece parecemos parecéis parecen
pensar ind.pres: pienso piensas piensa pensamos pensáis piensan
perder ind.pres: pierdo pierdes pierde perdemos perdéis pierden
realizar ind.pret: realicé realizaste realizó realizamos realizasteis realizaron
reconocer ind.pres: reconozco reconoces reconoce reconocemos reconocéis reconocen
recordar ind.pres: recuerdo recuerdas recuerda recordamos recordáis recuerdan
repetir ind.pres: repito repites repite repetimos repetís repiten
repetir ind.pret: repetí repetiste repitió repetimos repetisteis repitieron
sacar ind.pret: saqué sacaste sacó sacamos sacasteis sacaron
seguir ind.pres: sigo sigues sigue seguimos seguís siguen
seguir ind.pret: seguí seguiste siguió seguimos seguisteis siguieron
servir ind.pres: sirvo sirves sirve servimos servís sirven
servir ind.pret: serví serviste sirvió servimos servisteis sirvieron
suponer ind.pres: supongo supones supone suponemos suponéis suponen
suponer ind.pret: supuse supusiste supuso supusimos supusisteis supusieron
tocar ind.pret: toqué tocaste tocó tocamos tocasteis tocaron
traer ind.pres: traigo traes trae traemos traéis traen
traer ind.pret: traje trajiste trajo trajimos trajisteis trajeron
utilizar ind.pret: utilicé utilizaste utilizó utilizamos utilizasteis utilizaron
valer ind.pres: valgo vales vale valemos valéis valen
acertar ind.pres: acierto aciertas acierta acertamos acertáis aciertan
advertir ind.pret: advertí advertiste advirtió advertimos advertisteis advirtieron
ampliar ind.pres: amplío amplías amplía ampliamos ampliáis amplían
apretar subj.pres: apriete aprietes apriete apretemos apretéis aprieten
atravesar ind.pres: atravieso atraviesas atraviesa atravesamos atravesáis atraviesan
colar ind.pres: cuelo cuelas cuela colamos coláis cuelan
contribuir ind.pret: contribuí contribuiste contribuyó contribuimos contribuisteis contribuyeron
convenir ind.pret: convine conviniste convino convinimos convinisteis convinieron
descender ind.pres: desciendo desciendes desciende descendemos descendéis descienden
desconocer subj.pres: desconozca desconozcas desconozca desconozcamos desconozcáis desconozcan
ejercer ind.pres: ejerzo ejerces ejerce ejercemos ejercéis ejercen
exponer ind.pret: expuse expusiste expuso expusimos expusisteis expusieron
gobernar ind.pres: gobierno gobiernas gobierna gobernamos gobernáis gobiernan
impedir ind.pret: impedí impediste impidió impedimos impedisteis impidieron
intervenir ind.pres: intervengo intervienes interviene intervenimos intervenís intervienen
manifestar ind.pres: manifiesto manifiestas manifiesta manifestamos manifestáis manifiestan
perseguir ind.pres: persigo persigues persigue perseguimos perseguís persiguen
requerir subj.pres: requiera requieras requiera requiramos requiráis requieran
situar ind.pres: sitúo sitúas sitúa situamos situáis sitúan
soltar ind.pres: suelto sueltas suelta soltamos soltáis sueltan
variar subj.pres: varíe varíes varíe variemos variéis varíen
""".strip().splitlines()


@pytest.mark.parametrize("row", ROWS)
def test_known_rows(row):
    head, forms = row.split(": ")
    lemma, category = head.split()
    assert [table(lemma)[category, p] for p in SIX] == [[form] for form in forms.split()]


COMMANDS = """
hablar: habla hable hablemos hablad hablen
hacer: haz haga hagamos haced hagan
tener: ten tenga tengamos tened tengan
salir: sal salga salgamos salid salgan
decir: di diga digamos decid digan
ser: sé sea seamos sed sean
oír: oye oiga oigamos oíd oigan
levantarse: levántate levántese levantémonos levantaos levántense
ponerse: ponte póngase pongámonos poneos pónganse
vestirse: vístete vístase vistámonos vestíos vístanse
""".strip().splitlines()


@pytest.mark.parametrize("row", COMMANDS)
def test_commands(row):
    lemma, forms = row.split(": ")
    assert [table(lemma)["imp.aff", p] for p in FIVE] == [[form] for form in forms.split()]


@pytest.mark.parametrize("lemma, category, person, answers", [
    ("hablar", "subj.impf", "1pl", ["habláramos", "hablásemos"]),
    ("ser", "subj.impf", "1pl", ["fuéramos", "fuésemos"]),
    ("decir", "subj.impf", "3pl", ["dijeran", "dijesen"]),
    ("hablar", "subj.plup", "1sg", ["hubiera hablado", "hubiese hablado"]),
    ("volver", "ind.perf", "2pl", ["habéis vuelto"]),
    ("ver", "ind.perf", "3sg", ["ha visto"]),
    ("dar", "subj.impf", "1pl", ["diéramos", "diésemos"]),
    ("abrir", "ind.perf", "1sg", ["he abierto"]),
    ("morir", "ind.perf", "3sg", ["ha muerto"]),
    ("suponer", "ind.perf", "3pl", ["han supuesto"]),
    ("caer", "ind.perf", "2sg", ["has caído"]),
    ("traer", "ind.perf", "1pl", ["hemos traído"]),
    ("acordarse", "ind.pres", "1sg", ["me acuerdo"]),
    ("referirse", "ind.pret", "3pl", ["se refirieron"]),
    ("fijarse", "ind.perf", "2pl", ["os habéis fijado"]),
    ("levantarse", "ind.pres", "2pl", ["os levantáis"]),
    ("levantarse", "imp.neg", "2pl", ["no os levantéis"]),
    ("levantarse", "subj.perf", "1pl", ["nos hayamos levantado"]),
    ("levantarse", "peri.ir_a", "1sg", ["me voy a levantar", "voy a levantarme"]),
    ("levantarse", "peri.estar_ger", "2pl", ["os estáis levantando", "estáis levantándoos"]),
    ("levantarse", "peri.acabar_de", "3sg", ["se acaba de levantar", "acaba de levantarse"]),
    ("ir", "imp.aff", "2sg", ["ve"]),
    ("ir", "imp.aff", "1pl", ["vamos", "vayamos"]),
    ("ir", "peri.ir_a", "1sg", ["voy a ir"]),
    ("haber", "ind.pres", "3sg", ["ha"]),
    ("imprimir", "ind.perf", "1sg", ["he impreso", "he imprimido"]),
])
def test_known_cells(lemma, category, person, answers):
    assert table(lemma)[category, person] == answers


@pytest.mark.parametrize("lemma, gerund, participles", [
    ("levantarse", "levantándose", ["levantado"]), ("ponerse", "poniéndose", ["puesto"]),
    ("dormir", "durmiendo", ["dormido"]), ("decir", "diciendo", ["dicho"]), ("ir", "yendo", ["ido"]), ("poder", "pudiendo", ["podido"]), ("venir", "viniendo", ["venido"]),
    ("oír", "oyendo", ["oído"]), ("leer", "leyendo", ["leído"]), ("construir", "construyendo", ["construido"]),
    ("conseguir", "consiguiendo", ["conseguido"]), ("freír", "friendo", ["frito", "freído"]),
])
def test_non_finite(lemma, gerund, participles):
    forms = table(lemma)
    assert forms["nf.ger", "none"] == [gerund]
    assert forms["nf.part", "none"] == participles


# Typed by hand, not copied from the tool.
@pytest.mark.parametrize("lemma, category, forms", [
    ("convencer", "ind.pres", "convenzo convences convence convencemos convencéis convencen"),
    ("oler", "ind.pres", "huelo hueles huele olemos oléis huelen"),
    ("actuar", "ind.pres", "actúo actúas actúa actuamos actuáis actúan"),
    ("esquiar", "ind.pres", "esquío esquías esquía esquiamos esquiáis esquían"),
    ("prohibir", "ind.pres", "prohíbo prohíbes prohíbe prohibimos prohibís prohíben"),
    ("sonreír", "ind.pres", "sonrío sonríes sonríe sonreímos sonreís sonríen"),
    ("corregir", "ind.pres", "corrijo corriges corrige corregimos corregís corrigen"),
    ("traducir", "ind.pret", "traduje tradujiste tradujo tradujimos tradujisteis tradujeron"),
    ("destruir", "ind.pret", "destruí destruiste destruyó destruimos destruisteis destruyeron"),
    ("preferir", "ind.pret", "preferí preferiste prefirió preferimos preferisteis prefirieron"),
    ("obtener", "ind.fut", "obtendré obtendrás obtendrá obtendremos obtendréis obtendrán"),
    ("caber", "ind.fut", "cabré cabrás cabrá cabremos cabréis cabrán"),
    ("sonreír", "ind.fut", "sonreiré sonreirás sonreirá sonreiremos sonreiréis sonreirán"),
    ("apagar", "imp.aff", "apaga apague apaguemos apagad apaguen"),
    ("elegir", "imp.aff", "elige elija elijamos elegid elijan"),
])
def test_new_families_have_the_expected_forms(lemma, category, forms):
    persons = table(lemma)
    assert [persons[c][0] for c in persons if c[0] == category] == forms.split()


@pytest.mark.parametrize("lemma, forms", [
    ("irse", ["vete", "váyase", "vámonos/vayámonos", "idos/iros", "váyanse"]),
    ("reírse", ["ríete", "ríase", "riámonos", "reíos", "ríanse"]),
    ("reunirse", ["reúnete", "reúnase", "reunámonos", "reuníos", "reúnanse"]),
    ("despedirse", ["despídete", "despídase", "despidámonos", "despedíos", "despídanse"]),
    ("acostarse", ["acuéstate", "acuéstese", "acostémonos", "acostaos", "acuéstense"]),
])
def test_commands_with_a_pronoun(lemma, forms):
    persons = table(lemma)
    assert ["/".join(persons[c]) for c in persons if c[0] == "imp.aff"] == forms


@pytest.mark.parametrize("verb", CORE + SECOND + THIRD + FOURTH + FIFTH + SIXTH + PROBES, ids=lambda v: v.lemma)
def test_every_verb_is_complete_and_rebuildable(verb):
    forms, gaps = conjugate(verb.lemma)
    cells = [(f.category, f.person) for f in forms] + list(gaps)
    assert len(cells) == len(set(cells)) == 108
    assert {c for c, _ in cells} == set(CATEGORIES)
    for form in forms:
        texts = [a.text for a in form.answers]
        assert len(texts) == len(set(texts))
        for answer in form.answers:
            assert "  " not in answer.text and answer.text == answer.text.strip()
            if answer.blocks:
                assert source_of(answer.blocks) == verb.lemma
                assert result_of(answer.blocks) == answer.text
                assert answer.rule


def rule(form_id):
    lemma = form_id.split(".")[0]
    return next(f for f in conjugate(lemma)[0] if f.id == form_id).answers[0].rule


def test_rules_state_where_the_change_applies():
    assert "tylko w formach yo, tú, él i ellos" in rule("decir.pres.1pl")  # digo
    assert "tylko w formach tú, él i ellos" in rule("tener.pres.1pl")  # tengo
    for lemma in ("conseguir", "pedir", "dormir", "decir", "volver"):
        for form in conjugate(lemma)[0]:
            if form.category.startswith("imp."):
                assert all("W tym czasie" not in a.rule for a in form.answers), form.id


def test_a_tense_is_called_regular_only_as_a_whole():
    for verb in VERBS.values():
        for category in ("ind.pres", "ind.pret", "ind.impf", "subj.pres"):
            answers = [a for f in conjugate(verb.lemma)[0] if f.category == category for a in f.answers]
            claims = ["Odmiana regularna w tym czasie." in a.rule for a in answers]
            assert all(claims) or not any(claims), (verb.lemma, category)
    assert rule("hacer.pres.2sg").startswith("Ta forma jest regularna.")


def test_unknown_verb_is_refused():
    with pytest.raises(KeyError):
        conjugate("tejer")


def test_reference_set_has_the_agreed_verbs():
    assert len(CORE) == 25 and len(VERBS) == sum(map(len, (CORE, SECOND, THIRD, FOURTH, FIFTH, SIXTH, PROBES)))
    assert len({v.id for v in VERBS.values()}) == len(VERBS)  # soñar is not sonar
    assert NO_COMMANDS <= set(VERBS) and NO_COMMANDS_FIFTH <= {v.lemma for v in FIFTH}
    assert len(SIXTH) == 120 and NO_COMMANDS_SIXTH <= {v.lemma for v in SIXTH}
    assert NO_PROHIBITIONS_FIFTH <= NO_COMMANDS_FIFTH and NO_PROHIBITIONS_SIXTH <= NO_COMMANDS_SIXTH
