"""Checks every tale and hunt in jjkfruits_tales/*.json: places, roles, types and lengths."""
import glob, json, os, re
OUT = os.path.join(os.path.dirname(__file__), "../../src/main/resources/jjkfruits_tales")
SPOTS = {"campus": ["ring"], "shibuya": ["crossing", "hall"], "school": ["yard", "gym", "cellar", "bridge"],
         "shrine": ["court", "forest", "tomb"], "shinjuku": ["avenue", "roof", "park", "theatre"]}

roles = re.findall(r"^\s{4}([A-Z_]+)\(0x", open(os.path.join(OUT, "../../java/com/jjkfruits/boss/Role.java")).read(), re.M)
foes = [r.lower() for r in roles[roles.index("HUSK"):]]
roles = [r.lower() for r in roles]
bad = []
for f in sorted(glob.glob(OUT + "/*.json")):
    t = json.load(open(f)); name = os.path.basename(f)[:-5]
    if name == "errands":
        continue
    def check(ok, what):
        if not ok:
            bad.append(name + ": " + what)
    check(t["id"] == name, "id")
    for k, n in (("title", 30), ("text", 260), ("after", 300)):
        check(0 < len(t[k]) <= n, "%s has %d" % (k, len(t[k])))
    for i, s in enumerate(t["scenes"], 1):
        check(s["spot"] in SPOTS.get(s["site"], []), "%d place" % i)
        check(s["type"] in ("talk", "fight", "boss", "survive", "rescue"), "%d type" % i)
        check(len(s["goal"]) <= 40 and len(s["hint"]) <= 110, "%d goal or hint too long" % i)
        for k in ("cast", "allies", "foes"):
            check(all(r in roles for r in s.get(k, [])), "%d %s" % (i, k))
        check((s["type"] == "boss") == bool(s.get("foes")) and all(r in foes for r in s.get("foes", [])), "%d foes" % i)
        check(s["type"] != "fight" or s.get("waves") and all(g in "4321" for w in s["waves"] for g in w), "%d waves" % i)
        check(s["type"] != "survive" or 60 <= s["seconds"] <= 120, "%d seconds" % i)
        check(s["type"] != "rescue" or 3 <= s["count"] <= 5, "%d count" % i)
        for who, words in s["open"] + s.get("during", []) + s["close"]:
            check(who == "" or who[0] == "@" or who in roles, "%d speaker %s" % (i, who))
            check(len(words) <= 125, "%d has a line of %d: %s" % (i, len(words), words))
# every key written out in the sources has a text
SRC = os.path.join(OUT, "../../..")
lang = {k for f in glob.glob(SRC + "/main/lang/*.json") + glob.glob(SRC + "/main/resources/assets/jjkfruits/lang/en_us.json") for k in json.load(open(f))}
for f in glob.glob(SRC + "/main/java/**/*.java", recursive=True):
    for key in re.findall(r'translatable\("([\w.]+)"[,)]', open(f).read()):
        if "jjkfruits" in key and key not in lang:
            bad.append("no text for " + key)
print("\n".join(bad) or "all tales fine")
