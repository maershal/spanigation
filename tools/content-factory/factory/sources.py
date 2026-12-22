"""What each source may be used for. No recorded permission means no use."""

from dataclasses import dataclass


class SourceError(ValueError):
    pass


@dataclass(frozen=True)
class Source:
    origin: str  # copies of one database share it, so they never confirm each other
    url: str
    licence: str
    operations: frozenset[str] = frozenset()
    version: str | None = None
    needs: str = ""  # what is still missing before use


SOURCES = {
    "kaikki": Source("en.wiktionary", "https://kaikki.org/dictionary/Spanish/index.html", "CC BY-SA, GFDL",
                     frozenset({"compare"}), "pojedyncze hasła pobrane 2026-12-22"),
    "en.wiktionary": Source("en.wiktionary", "https://en.wiktionary.org", "CC BY-SA, GFDL",
                            frozenset({"read"}), "strony czytane 2026-12-22"),
    "wikidata": Source("wikidata", "https://www.wikidata.org/wiki/Wikidata:Licensing", "CC0", frozenset({"compare"})),
    "verbecc": Source("verbecc", "https://github.com/bretttolbert/verbecc", "LGPL-3.0, dane GPL-2.0+", frozenset({"compare"})),
    "spanishdict": Source("spanishdict", "https://www.spanishdict.com/company/tos", "zgoda wydawcy, tylko prywatnie",
                          frozenset({"private"}), "strony pobrane 2026-12-22"),
    "cor92": Source("cor92", "https://sprakbanken.se/en/resources/cor92", "CC BY 4.0", frozenset({"rank"}), "2017-11-10",
                    "zgoda właściciela na pobranie korpusu i instalację Stanza"),
    "parlamint-es": Source("parlamint", "https://hdl.handle.net/11356/2005", "CC BY 4.0", frozenset({"rank"}), "5.0",
                           "zgoda właściciela na pobranie korpusu"),
}


def use(source_id: str, operation: str) -> Source:
    source = SOURCES.get(source_id)
    if source is None:
        raise SourceError(f"{source_id}: nieznane źródło")
    if operation not in source.operations:
        raise SourceError(f"{source_id}: brak zgody na operację {operation}")
    if not source.version:
        raise SourceError(f"{source_id}: nieznana wersja danych")
    if source.needs:
        raise SourceError(f"{source_id}: potrzebna {source.needs}")
    return source


def independent(*source_ids: str) -> bool:
    return len({SOURCES[i].origin for i in source_ids}) == len(source_ids) > 1
