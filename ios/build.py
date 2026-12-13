"""Build the standalone Scriptable import with Python 3.10+ and JDK 17."""
import json
import subprocess
import sys
import tempfile
from pathlib import Path
from urllib.parse import unquote

p = Path(__file__).resolve().parent
main = p.parent / "android/app/src/main"
a = main / "assets"
out = Path(sys.argv[1]) if len(sys.argv) > 1 else p.parent / "build/Ord.scriptable"
out.parent.mkdir(parents=True, exist_ok=True)

with tempfile.TemporaryDirectory() as classes:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", classes,
                    main / "java/se/ord/Deck.java", p / "Types.java"], check=True)
    labels = subprocess.check_output(["java", "-cp", classes, "se.ord.Types",
                                      a / "words.txt"], encoding="utf-8")
types = dict(line.split("|") for line in labels.splitlines())

deck = [line.split("|") for line in (a / "words.txt").read_text(encoding="utf-8").splitlines()]
topics = ["General"] + sorted({row[4] for row in deck if row[4]})
encoded = []
for word, level, pos, entry_id, topic, forms, *senses in deck:
    # The widget can filter and shuffle cards without parsing every sentence.
    topic_code = chr(65 + topics.index(topic or "General"))
    meta = f"{level[0]}{topic_code}{len(senses) // 2}{entry_id}"
    encoded.append("|".join([meta, word, types[entry_id], forms, *senses]))
assert len(encoded) == len(types)


def short_reference(ref):
    if ref.startswith("Tatoeba"):
        return ref.replace("Tatoeba • ", "T ").replace("https://tatoeba.org/en/sentences/show/", "")
    if ref.startswith("Europarl"):
        return "P " + ref.split(" ")[-1]
    if ref.startswith("https://"):
        return unquote(ref.replace("https://sv.wiktionary.org/wiki/", "S ")
                       .replace("https://en.wiktionary.org/wiki/", "E "))
    return "F" if ref == "Folkets lexikon" else "O"


attributions = []
for line in (a / "sources.tsv").read_text(encoding="utf-8").splitlines()[1:]:
    entry_id, word, ref, _ = line.split("\t")
    attributions.append(f"{word} · {short_reference(ref)}")

credits = (a / "CREDITS.txt").read_text(encoding="utf-8")
credits = credits.replace("Font licenses are included in fonts/.", "This iOS edition uses installed system fonts.")
credits = credits.replace("in sources.tsv", "in the index below")
credits = credits.replace("The dictionary column is a reference link for each lemma. ", "")
credits += """
Example index
T  Tatoeba contributor and sentence ID
https://tatoeba.org/en/sentences/show/{ID}
P  Europarl v7 line
S  Swedish Wiktionary page
E  English Wiktionary page
F  Folkets lexikon
O  Ord
"""


def dump(value):
    return (json.dumps(value, ensure_ascii=False, separators=(",", ":"))
            .replace("\u2028", "\\u2028").replace("\u2029", "\\u2029"))


data = "\n".join(encoded)
engine = (p / "engine.js").read_text(encoding="utf-8")
html = (p / "reader.html").read_text(encoding="utf-8").replace("__ENGINE__", engine)
script = (p / "native.js").read_text(encoding="utf-8")
escaped = data.replace("\\", "\\\\").replace("\x60", "\\\x60").replace("$", "\\$")
parts = {
    "ENGINE": engine,
    "HTML": dump(html),
    "TOPICS": dump(topics),
    "DATA": "\x60" + escaped + "\x60",
    "ATTR": dump("\n".join(attributions)),
    "CREDITS": dump(credits),
}
for key, value in parts.items():
    script = script.replace(f"__{key}__", value)

package = {
    "name": "Ord",
    "script": script,
    "icon": {"glyph": "book-open", "color": "brown"},
    "always_run_in_app": False,
    "share_sheet_inputs": [],
}
out.write_text(dump(package), encoding="utf-8", newline="\n")
print(f"Built {out} with {len(deck):,} entries")
