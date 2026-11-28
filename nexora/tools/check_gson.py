"""Fails if the core calls Gson APIs added after 2.2.4, the version Minecraft 1.8.9 ships."""
import pathlib, re, subprocess, sys

# Newer additions that compile against a modern Gson but crash on 1.8.9.
TOO_NEW = [
    r"JsonParser\.parseString", r"JsonParser\.parseReader", r"JsonObject\.keySet", r"JsonObject\.size",
    r"JsonObject\.isEmpty", r"JsonArray\.isEmpty", r"JsonArray\.add:\(Ljava/lang/(String|Number|Boolean|Character);",
    r"\.deepCopy", r"GsonBuilder\.setLenient", r"GsonBuilder\.newBuilder",
]
classes = [str(p) for p in pathlib.Path(sys.argv[1]).rglob("*.class")]
if not classes:
    sys.exit("no classes found")
dump = subprocess.run(["javap", "-c", "-p", *classes], capture_output=True, text=True, check=True).stdout
refs = sorted(set(re.findall(r"com/google/gson/\S+", dump)))
bad = [r for r in refs if any(re.search(p, r) for p in TOO_NEW)]
print(f"Gson references: {len(refs)}, known-too-new for 2.2.4: {len(bad)}")
for r in bad:
    print("  " + r)
sys.exit(1 if bad else 0)
