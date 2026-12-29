"""Rebuilds app/src/main/assets/data from the game tables and the two community sheets.

    python tools/data-generator/build.py [output folder]

Tables and sheets are downloaded once into raw/ and sheets/ (git-ignored). Delete those folders to
fetch them again.
"""
import os
import pathlib
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
ASSETS = HERE.parents[1] / "app" / "src" / "main" / "assets" / "data"
CHECKLIST = "1_xhs1GqFVFXvw6nMIeCUPspbmXMJX3b_HPBUcYREQfs"
INFO = "1ONR0D5pas___Zuirz9MlATBstNc1tbkT1_f3kwEtOxc"
SHEETS = {
    "A_blades": (CHECKLIST, 984832194), "A_fav": (CHECKLIST, 102134147),
    "A_quests": (CHECKLIST, 1121343183), "A_deeds": (CHECKLIST, 1503978567),
    "A_uniques": (CHECKLIST, 1228161398), "A_h2h": (CHECKLIST, 1483060809),
    "A_merc": (CHECKLIST, 2138985401), "A_secret": (CHECKLIST, 1702415427),
    "A_pouch": (CHECKLIST, 614670127), "A_poppi": (CHECKLIST, 1990672711),
    "A_bsp": (CHECKLIST, 345473330), "A_foorara": (CHECKLIST, 1444114612),
    "A_doubloon": (CHECKLIST, 935725166),
    "B_deeds": (INFO, 1767159032), "B_merc": (INFO, 1211669723), "B_uniques": (INFO, 792655861),
}


def main():
    out = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else ASSETS
    for folder in ("raw", "sheets", "out"):
        (HERE / folder).mkdir(exist_ok=True)
    out.mkdir(parents=True, exist_ok=True)
    for name, (sheet, gid) in SHEETS.items():
        target = HERE / "sheets" / f"{name}.csv"
        if not target.exists():
            url = f"https://docs.google.com/spreadsheets/d/{sheet}/export?format=csv&gid={gid}"
            subprocess.run(["curl", "-sfL", "-m", "60", "--retry", "2", "-o", str(target), url], check=True)
    env = dict(os.environ, RAW=str(HERE / "raw"), PYTHONUTF8="1")
    # Each step reads what the ones before it wrote to out/, so the order matters.
    steps = [["bd1.py"], ["bd2.py"], ["bd3.py"], ["bd4.py"], ["bd5.py"], ["bd_sw2.py"], ["bd_extra.py"], ["bd6.py", str(out)], ["pull_odds.py", str(out)], ["links.py", str(out)], ["story_points.py", str(out)], ["step_times.py", str(out)], ["maps.py", str(out)], ["torna.py", str(out)], ["icons.py", str(out)], ["spoilers.py", str(out)], ["check_steps.py", str(out)]]
    for step in steps:
        print("==", step[0], flush=True)
        subprocess.run([sys.executable, *step], cwd=HERE, env=env, check=True)


if __name__ == "__main__":
    main()
