"""Writes docs/FEATURES.md from the in-app list (app/src/main/assets/help/features.txt)."""
from pathlib import Path

root = Path(__file__).resolve().parents[2]
src = (root / "app/src/main/assets/help/features.txt").read_text(encoding="utf-8")
out = ["# StackUp features", "", "Every feature in one line: what it is and how to use it.",
       "The same list is in the app: Settings → Help → All features & how to use them.", ""]
for line in src.splitlines():
    line = line.strip()
    if not line:
        continue
    if line.startswith("# "):
        out += ["", "## " + line[2:], "", "| Feature | How to use it |", "|---|---|"]
    else:
        name, how = (p.strip() for p in line.split("|", 1))
        out.append(f"| {name} | {how} |")
(root / "docs/FEATURES.md").write_text("\n".join(out).replace("\n\n\n", "\n\n") + "\n", encoding="utf-8")
print("wrote docs/FEATURES.md")
