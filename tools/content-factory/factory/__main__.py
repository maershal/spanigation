import argparse
import json
import sys
from pathlib import Path

from .check import problems
from .compare import compare
from .drafts import DRAFTS, plan, save, state
from .engine import conjugate
from .examples_build import build_files
from .examples_export import TIERS, InputError, export_batches
from .examples_validate import validate_files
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
    commands.add_parser("gaps", help="write the report on explanations and missing commands to out/")
    commands.add_parser("grammar-quiz", help="write the sentences for the grammar guides to content/")
    commands.add_parser("status", help="list saved drafts")
    batches = commands.add_parser("export-example-batches", help="write batches of forms that need a sentence")
    batches.add_argument("--tier", choices=TIERS, required=True, help="s: presente, m: one sentence for each tense, l: two")
    batches.add_argument("--batch-verbs", type=int, default=12)
    batches.add_argument("--max-items", type=int, default=72)
    batches.add_argument("--out", type=Path, default=TOOL / "out" / "examples" / "batches")
    batches.add_argument("--include-401-430", dest="with_fifth", action="store_true")
    batches.add_argument("--later-tenses", dest="later", action="store_true",
                         help="only pluscuamperfecto, condicional, presente de subjuntivo and prohibitions")
    batches.add_argument("--latest-tenses", dest="latest", action="store_true",
                         help="only imperfecto de subjuntivo, gerundio, participio, ir a, estar + gerundio and acabar de")
    batches.add_argument("--pack", help="only forms of one approved pack, e.g. czasowniki-431-550")
    batches.add_argument("--top", type=int, help="only the given number of the most frequent verbs")
    batches.add_argument("--pack-prefix", help="start of every ID, ex-<tier> by default")
    batches.add_argument("--resume-dir", type=Path, help="leave out sentences accepted in this folder")
    batches.add_argument("--force", action="store_true", help="replace other batches in the folder")
    answer = commands.add_parser("validate-example-batch", help="split one response into accepted sentences and a retry file")
    answer.add_argument("--batch", type=Path, required=True, help="a batch or a retry file")
    answer.add_argument("--response", type=Path, required=True)
    answer.add_argument("--accepted-out", type=Path, required=True)
    answer.add_argument("--retry-out", type=Path, required=True)
    answer.add_argument("--seen-sentences", type=Path, help="folder with sentences that must not come back")
    answer.add_argument("--report-out", type=Path)
    answer.add_argument("--strip-fences", action="store_true", help="accept JSON inside one markdown fence")
    answer.add_argument("--force", action="store_true", help="replace the accepted file")
    examples = commands.add_parser("build-example-pack", help="join accepted sentences into checked packs")
    examples.add_argument("--accepted-dir", type=Path, required=True)
    examples.add_argument("--pack-id", required=True)
    examples.add_argument("--title-pl", required=True)
    examples.add_argument("--source", required=True)
    examples.add_argument("--out-dir", type=Path, default=TOOL / "out" / "examples" / "packs")
    examples.add_argument("--split-by-rank", action="store_true")
    examples.add_argument("--max-bytes", type=int, default=1024 * 1024)
    examples.add_argument("--with-library", action="store_true", help="check links with content/; always on, the flag only says so")
    args = parser.parse_args()
    try:
        run(args)
    except InputError as error:
        print(error, file=sys.stderr)
        raise SystemExit(2) from None


def run(args: argparse.Namespace) -> None:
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
        silent, missing = RELEASES["rozkazy-nie-dotyczy"], RELEASES["objasnienia-form-nieregularnych"]
        path = TOOL / "out" / "missing_builds_report.md"
        path.parent.mkdir(exist_ok=True)
        path.write_text(report(unexplained(missing), build_pack(silent)["notApplicable"], NOT_TAUGHT, COMMANDS_IN_USE), "utf-8", newline="\n")
        print(path)
    elif args.command == "grammar-quiz":
        path = TOOL.parents[1] / "content" / f"{GRAMMAR_QUIZ}.json"
        path.write_text(json.dumps(build_grammar_quiz(), ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
        print(path)
    elif args.command == "export-example-batches":
        print("\n".join(export_batches(args.tier, args.out, args.batch_verbs, args.max_items, args.with_fifth, args.pack_prefix,
                                       args.resume_dir, args.force, args.later, args.top, args.pack, args.latest)))
    elif args.command == "validate-example-batch":
        print("\n".join(validate_files(args.batch, args.response, args.accepted_out, args.retry_out, args.seen_sentences,
                                       args.report_out, args.strip_fences, args.force)))
    elif args.command == "build-example-pack":
        print("\n".join(build_files(args.accepted_dir, args.pack_id, args.title_pl, args.source, args.out_dir, args.split_by_rank,
                                    args.max_bytes)))
    elif args.command == "status":
        for folder in sorted(DRAFTS.glob("[!.]*")):
            print(folder.name, state(folder), sep="\t")
    else:
        path, counts = write_pack(RELEASES[args.pack], args.out)
        print(path, counts)


if __name__ == "__main__":
    main()
