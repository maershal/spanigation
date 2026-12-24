import argparse
import json
from pathlib import Path

from .check import problems
from .compare import compare
from .drafts import DRAFTS, plan, save, state
from .engine import conjugate
from .export import COMMANDS_IN_USE, NOT_TAUGHT, RELEASES, TOOL, build_pack, unexplained, write_pack
from .grammar_quiz import ID as GRAMMAR_QUIZ
from .grammar_quiz import build as build_grammar_quiz
from .lexicon import VERBS
from .whole import report


def main() -> None:
    parser = argparse.ArgumentParser(prog="factory", description="Offline tool that prepares Spanigation content.")
    commands = parser.add_subparsers(dest="command", required=True)
    show = commands.add_parser("show", help="print all forms of one verb")
    show.add_argument("lemma")
    export = commands.add_parser("export", help="write one pack to its usual folder")
    export.add_argument("pack", choices=RELEASES)
    export.add_argument("--out", type=Path, help="another folder")
    comparison = commands.add_parser("compare", help="compare verbs with saved Wiktionary files")
    comparison.add_argument("folder", type=Path)
    comparison.add_argument("lemmas", nargs="*")
    checking = commands.add_parser("check", help="check a pack file and its links")
    checking.add_argument("pack", type=Path)
    checking.add_argument("--with", dest="library", type=Path, nargs="*", default=[], help="packs it depends on")
    order = commands.add_parser("plan", help="count what a new batch needs, without writing")
    order.add_argument("--verbs", type=int, default=10)
    order.add_argument("--sentences", type=int, default=0, help="sentences for each verb")
    draft = commands.add_parser("draft", help="save one checked, unapproved draft")
    draft.add_argument("pack", choices=RELEASES)
    commands.add_parser("gaps", help="write both draft packs about gaps and their report to out/")
    commands.add_parser("grammar-quiz", help="write the draft sentences for the grammar guides to out/")
    commands.add_parser("status", help="list saved drafts")
    args = parser.parse_args()
    if args.command == "show":
        forms, gaps = conjugate(args.lemma)
        for form in forms:
            print(form.id, " / ".join(a.text for a in form.answers), sep="\t")
        for (category, person), reason in gaps.items():
            print(f"{category}.{person}", f"– {reason}", sep="\t")
    elif args.command == "compare":
        different = []
        for lemma in args.lemmas or [v.lemma for v in VERBS.values() if (args.folder / f"en-{v.base}.jsonl").exists()]:
            compared, found = compare(VERBS[lemma], args.folder)
            print(lemma, f"{compared - len(found)}/{compared}", sep="\t")
            different += found
        if different:
            raise SystemExit("\n".join(different))
    elif args.command == "check":
        library = tuple(json.loads(path.read_text("utf-8")) for path in args.library)
        if found := problems(args.pack.read_bytes(), library):
            raise SystemExit("\n".join(found))
        print("Bez błędów. To kontrola budowy, nie języka.")
    elif args.command == "plan":
        print("\n".join(plan(args.verbs, args.sentences)))
    elif args.command == "draft":
        folder = save(RELEASES[args.pack])
        print(folder, state(folder), sep="\n")
    elif args.command == "gaps":
        silent, missing = RELEASES["szkic-rozkazy-nie-dotyczy"], RELEASES["szkic-brakujace-objasnienia"]
        for release in (silent, missing):
            path, counts = write_pack(release)
            print(path, counts)
        path = TOOL / "out" / "missing_builds_report.md"
        path.write_text(report(unexplained(missing), build_pack(silent)["notApplicable"], NOT_TAUGHT, COMMANDS_IN_USE), "utf-8", newline="\n")
        print(path)
    elif args.command == "grammar-quiz":
        path = TOOL / "out" / f"{GRAMMAR_QUIZ}.json"
        path.parent.mkdir(exist_ok=True)
        path.write_text(json.dumps(build_grammar_quiz(), ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
        print(path)
    elif args.command == "status":
        for folder in sorted(DRAFTS.glob("[!.]*")):
            print(folder.name, state(folder), sep="\t")
    else:
        path, counts = write_pack(RELEASES[args.pack], args.out)
        print(path, counts)


if __name__ == "__main__":
    main()
