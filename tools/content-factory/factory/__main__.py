import argparse
from pathlib import Path

from .engine import conjugate
from .export import write_pack
from .lexicon import CORE


def main() -> None:
    parser = argparse.ArgumentParser(prog="factory", description="Offline tool that prepares Spanigation content.")
    commands = parser.add_subparsers(dest="command", required=True)
    show = commands.add_parser("show", help="print all forms of one verb")
    show.add_argument("lemma")
    export = commands.add_parser("export", help="write the reference pack")
    export.add_argument("--out", type=Path, default=Path(__file__).resolve().parents[1] / "out")
    args = parser.parse_args()
    if args.command == "show":
        forms, gaps = conjugate(args.lemma)
        for form in forms:
            print(form.id, " / ".join(a.text for a in form.answers), sep="\t")
        for (category, person), reason in gaps.items():
            print(f"{category}.{person}", f"– {reason}", sep="\t")
    else:
        path, counts = write_pack(CORE, args.out)
        print(path, counts)


if __name__ == "__main__":
    main()
