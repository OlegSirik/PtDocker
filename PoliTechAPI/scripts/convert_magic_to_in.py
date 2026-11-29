import json
from pathlib import Path

ROOT = Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources\bootstrap")

PATH_MAP = {
    "pl_TermDays": "termDays",
    "pl_TermMonths": "termMonths",
    "pl_TermYears": "termYears",
    "ph_age_issue": "policyHolder.person.ageAtIssueDate",
    "ph_age_start": "policyHolder.person.ageAtStartDate",
    "ph_age_end": "policyHolder.person.ageAtEndDate",
    "io_age_issue": "insuredObjects[0].person.ageAtIssueDate",
    "io_age_start": "insuredObjects[0].person.ageAtStartDate",
    "io_age_end": "insuredObjects[0].person.ageAtEndDate",
    "gross_up_factor": "grossUpFactor",
    "gross-up_factor": "grossUpFactor",
    "io_travelRoutes": "insuredObjects[0].travelRoutes",
    "io_travelTimetable": "insuredObjects[0].travelTimetable",
    "ph_isMale": "policyHolder.person.isMale",
    "ph_isFemale": "policyHolder.person.isFemale",
}

changed_files = 0
changed_vars = 0
unknown = {}


def convert(obj):
    global changed_vars
    if isinstance(obj, dict):
        if obj.get("varType") == "MAGIC" and "varCode" in obj:
            code = obj.get("varCode")
            if code == "gross-up_factor":
                obj["varCode"] = "gross_up_factor"
                code = "gross_up_factor"
            obj["varType"] = "IN"
            path = PATH_MAP.get(code)
            if path:
                obj["varPath"] = path
            else:
                unknown[code] = unknown.get(code, 0) + 1
                if not obj.get("varPath") or obj.get("varPath") in (None, "", "null", "*"):
                    obj["varPath"] = ""
            changed_vars += 1
        for v in obj.values():
            convert(v)
    elif isinstance(obj, list):
        for i in obj:
            convert(i)


for path in ROOT.rglob("*.json"):
    text = path.read_text(encoding="utf-8")
    if "MAGIC" not in text:
        continue
    try:
        data = json.loads(text)
    except Exception as e:
        print("SKIP", path, e)
        continue
    before = changed_vars
    convert(data)
    if changed_vars > before:
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        changed_files += 1

print("files", changed_files, "vars", changed_vars)
print("unknown", unknown)
