import json
from pathlib import Path

schema = json.loads(
    Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources\bootstrap\Metadata\Insurance_contract.json")
    .read_text(encoding="utf-8")
)
paths = set()
code_to_path = {}


def walk(nodes):
    for n in nodes or []:
        p = n.get("varPath") or ""
        c = n.get("varCode")
        if p and p not in ("*", "null"):
            paths.add(p)
            if c:
                code_to_path[c] = p
        walk(n.get("children"))


walk(schema.get("attributes"))


def find(*needles):
    for n in needles:
        for p in paths:
            if n == p or p.endswith(n) or n in p:
                return p
    return None


checks = [
    # policy header
    ("draftId", ["draftId"]),
    ("publicId", ["publicId"]),
    ("policyNumber", ["policyNumber"]),
    ("productCode", ["productCode"]),
    ("productVersion", ["productVersion"]),
    ("statusCode", ["statusCode"]),
    ("waitingPeriod", ["waitingPeriod"]),
    ("policyTerm", ["policyTerm"]),
    ("startDate", ["startDate"]),
    ("endDate", ["endDate"]),
    ("issueDate", ["issueDate"]),
    ("createDate", ["createDate"]),
    ("paymentDate", ["paymentDate"]),
    ("cancellationDate", ["cancellationDate"]),
    ("premium", ["premium"]),
    ("productCurrencyCode", ["productCurrencyCode", "currencyCode"]),
    ("paymentAmount", ["paymentAmount"]),
    ("paymentCurrencyCode", ["paymentCurrencyCode"]),
    ("rates[]", ["rates"]),
    ("installmentType", ["installmentType"]),
    ("attributes (policy)", ["attributes"]),
    # insurer
    ("insurer.code", ["insurer.code"]),
    ("insurer.name", ["insurer.name"]),
    ("insurer.contractText", ["insurer.contractText"]),
    ("insurer.contractRepresentative", ["insurer.contractRepresentative"]),
    # policyHolder
    ("ph.party.partyId", ["policyHolder.party.partyId"]),
    ("ph.party.masterPartyId", ["policyHolder.party.masterPartyId"]),
    ("ph.person.* core", ["policyHolder.person.firstName", "policyHolder.person.birthDate"]),
    ("ph.person.isPrimary", ["policyHolder.person.isPrimary"]),
    ("ph.person.externalId", ["policyHolder.person.externalId", "policyHolder.person.ext_id"]),
    ("ph.contacts.phone/email", ["policyHolder.contacts.phone", "policyHolder.contacts.email"]),
    ("ph.contacts.others", ["policyHolder.contacts.others"]),
    ("ph.identifiers", ["policyHolder.identifiers"]),
    ("ph.identifiers.isPrimary", ["identifiers[?(@.isPrimary)].isPrimary", "identifiers[*].isPrimary"]),
    ("ph.identifiers.externalId", ["identifiers[?(@.isPrimary)].externalId", "identifiers[?(@.isPrimary)].ext_id"]),
    ("ph.addresses", ["policyHolder.addresses"]),
    ("ph.addresses.isPrimary", ["addresses[?(@.isPrimary)].isPrimary"]),
    ("ph.addresses.externalId", ["addresses[?(@.isPrimary)].externalId", "addresses[?(@.isPrimary)].ext_id"]),
    ("ph.organization", ["policyHolder.organization"]),
    ("ph.org.externalId", ["organization.externalId", "organization.ext_id"]),
    ("ph.org.bic", ["organization.bic"]),
    # top-level subjects
    ("subjects[]", ["subjects"]),
    # insuredObjects
    ("io.currencyCode", ["insuredObjects[0].currencyCode"]),
    ("io.sumInsured", ["insuredObjects[0].sumInsured"]),
    ("io.premium", ["insuredObjects[0].premium"]),
    ("io.premiumInProductCurrency", ["premiumInProductCurrency"]),
    ("io.packageCode", ["packageCode"]),
    ("io.objectId", ["objectId"]),
    ("io.coverages[]", ["coverages"]),
    ("io.party", ["insuredObjects[0].party"]),
    ("io.person", ["insuredObjects[0].person"]),
    ("io.contacts", ["insuredObjects[0].contacts"]),
    ("io.contacts.others", ["insuredObjects[0].contacts.others"]),
    ("io.identifiers", ["insuredObjects[0].identifiers"]),
    ("io.addresses", ["insuredObjects[0].addresses"]),
    ("io.device", ["insuredObjects[0].device"]),
    ("io.property", ["insuredObjects[0].property"]),
    ("io.property.propertyTypeCode", ["property.propertyTypeCode", "property.propertyType"]),
    ("io.pet", ["insuredObjects[0].pet", ".pet."]),
    ("io.cargo", ["insuredObjects[0].cargo."]),
    ("io.cargoDelivery", ["cargoDelivery"]),
    ("io.travelSegments", ["travelSegments"]),
    ("io.travelSegments.arrivalDate", ["travelSegments[*].arrivalDate"]),
    ("io.attributes", ["insuredObjects[0].attributes"]),
    ("io.subjects", ["insuredObjects[0].subjects", "subjects"]),
    # options
    ("options[]", ["options"]),
]

print("FIELD\tSTATUS\tMATCH")
missing = []
ok = []
for name, needles in checks:
    m = find(*needles)
    status = "OK" if m else "MISSING"
    print(f"{name}\t{status}\t{m or ''}")
    (ok if m else missing).append(name)

print("\nSUMMARY")
print("OK", len(ok))
print("MISSING", len(missing))
for m in missing:
    print("-", m)

# naming mismatches of interest
print("\nNAMING / SHAPE NOTES")
for label, needles in [
    ("ext_id vs externalId (person)", ["policyHolder.person.ext_id", "policyHolder.person.externalId"]),
    ("propertyType.code vs propertyTypeCode", ["property.propertyType.code", "property.propertyTypeCode"]),
    ("pl_currencyCode path", ["currencyCode", "productCurrencyCode"]),
    ("policy attributes container", ["attributes", "pl_attr"]),
]:
    hits = [p for p in sorted(paths) if any(n in p for n in needles)]
    print(label, "=>", hits[:6] if hits else "NONE")
