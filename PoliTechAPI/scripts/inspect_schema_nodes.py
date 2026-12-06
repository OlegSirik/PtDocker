import json
from pathlib import Path

d = json.loads(
    Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources\bootstrap\Metadata\Insurance_contract.json")
    .read_text(encoding="utf-8")
)


def show(nodes, depth=0, max_depth=2):
    for n in nodes or []:
        print(
            "  " * depth
            + f"{n.get('varCode')} | {n.get('varType')} | {n.get('varPath')} | kids={len(n.get('children') or [])}"
        )
        if depth < max_depth:
            show(n.get("children") or [], depth + 1, max_depth)


policy = next(n for n in d["attributes"] if n.get("varCode") == "policy")
print("POLICY children:")
for c in policy.get("children") or []:
    print("-", c.get("varCode"), c.get("varPath"), c.get("varType"), "kids", len(c.get("children") or []))

print("\nDeep around holder/io:")
for c in policy.get("children") or []:
    if c.get("varCode") in {"insuredObject", "policyHolder", "ph", "grp_ph"} or "policyHolder" in (
        c.get("varPath") or ""
    ):
        show([c], 0, 2)
