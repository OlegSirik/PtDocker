import json
from pathlib import Path

schema = json.loads(
    Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources\bootstrap\Metadata\Insurance_contract.json")
    .read_text(encoding="utf-8")
)
paths = set()


def walk(nodes):
    for n in nodes or []:
        p = n.get("varPath") or ""
        if p and p not in ("*", "null"):
            paths.add(p)
        walk(n.get("children"))


walk(schema.get("attributes"))


def has(*cands):
    for c in cands:
        for p in paths:
            if c == p or c in p or p.endswith(c):
                return p
    return None


checks = [
    ("draftId", ["draftId"]),
    ("previousPolicyNumber", ["previousPolicyNumber"]),
    ("productCode", ["productCode"]),
    ("waitingPeriod", ["waitingPeriod"]),
    ("policyTerm", ["policyTerm"]),
    ("startDate/endDate/issueDate", ["startDate", "endDate", "issueDate"]),
    ("installmentType", ["installmentType"]),
    ("currencyCode@policy", ["currencyCode"]),
    ("insurer.code/name", ["insurer.code", "insurer.name"]),
    ("insurer.contractName", ["insurer.contractName", "insurer.contractText"]),
    ("insurer.contractResponsible", ["insurer.contractResponsible", "insurer.contractRepresentative"]),
    ("ph.party.partyId", ["policyHolder.party.partyId"]),
    ("ph.party.masterPartyId", ["policyHolder.party.masterPartyId"]),
    ("ph.person.isPrimary", ["policyHolder.person.isPrimary"]),
    ("ph.person.externalId", ["policyHolder.person.externalId", "policyHolder.person.ext_id"]),
    ("ph.contacts.phone/email", ["policyHolder.contacts.phone", "policyHolder.contacts.email"]),
    ("ph.contacts.others", ["policyHolder.contacts.others"]),
    ("ph.identifiers core", ["policyHolder.identifiers"]),
    ("ph.identifiers.isPrimary", ["identifiers[?(@.isPrimary)].isPrimary"]),
    ("ph.identifiers.externalId", ["identifiers[?(@.isPrimary)].externalId", "identifiers[?(@.isPrimary)].ext_id"]),
    ("ph.addresses core", ["policyHolder.addresses"]),
    ("ph.addresses.isPrimary", ["addresses[?(@.isPrimary)].isPrimary"]),
    ("ph.addresses.externalId", ["addresses[?(@.isPrimary)].externalId", "addresses[?(@.isPrimary)].ext_id"]),
    ("ph.org core", ["policyHolder.organization"]),
    ("ph.org.externalId", ["organization.externalId", "organization.ext_id"]),
    ("ph.org.bic", ["organization.bic"]),
    ("io.currencyCode", ["insuredObjects[0].currencyCode"]),
    ("io.sumInsured", ["insuredObjects[0].sumInsured"]),
    ("io.premium", ["insuredObjects[0].premium"]),
    ("io.premiumInProductCurrency", ["premiumInProductCurrency"]),
    ("io.packageCode", ["packageCode"]),
    ("io.objectId", ["objectId"]),
    ("io.coverages.*", ["coverages"]),
    ("io.party.*", ["insuredObjects[0].party"]),
    ("io.person/contacts", ["insuredObjects[0].person", "insuredObjects[0].contacts"]),
    ("io.identifiers/addresses", ["insuredObjects[0].identifiers", "insuredObjects[0].addresses"]),
    ("io.device", ["insuredObjects[0].device"]),
    ("io.property", ["insuredObjects[0].property"]),
    ("io.property.propertyType scalar", ["property.propertyType"]),
    ("io.pet", ["insuredObjects[0].pet", ".pet."]),
    ("io.cargo", ["insuredObjects[0].cargo"]),
    ("io.cargoDelivery.transports", ["cargoDelivery.transports"]),
    ("io.travelSegments", ["travelSegments"]),
    ("io.attributes", ["insuredObjects[0].attributes"]),
    ("io.subjects", ["subjects"]),
    ("options", ["options"]),
]

print("FIELD\tSTATUS\tMATCH")
for name, cands in checks:
    m = None
    for c in cands:
        m = has(c)
        if m:
            break
    print(f"{name}\t{'OK' if m else 'MISSING'}\t{m or ''}")

print("\nABSENT GROUPS")
for g in [
    "draftId",
    "previousPolicyNumber",
    "options",
    "subjects",
    "pet",
    "coverages",
    "objectId",
    "premiumInProductCurrency",
    "contacts.others",
    "party.partyId",
    "party.masterPartyId",
    "isPrimary",
    "contractName",
    "contractResponsible",
]:
    hits = [p for p in sorted(paths) if g in p]
    print(f"{g} => {hits[:8] if hits else 'NONE'}")
