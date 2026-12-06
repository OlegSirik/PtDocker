"""Add P0+P1 missing attributes into Insurance_contract.json and Party.json."""
from __future__ import annotations

import json
from pathlib import Path

META = Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources\bootstrap\Metadata")


def leaf(
    var_code: str,
    var_name: str,
    var_path: str,
    *,
    var_type: str = "IN",
    var_data_type: str = "STRING",
    var_nr: str = "1",
    is_system: bool = False,
    default_state: str = "ENABLED",
    var_list: str | None = None,
    var_value: str | None = None,
    master_document_id: str | None = None,
    children: list | None = None,
) -> dict:
    n = {
        "system": is_system,
        "varDataType": var_data_type,
        "varCode": var_code,
        "varName": var_name,
        "varPath": var_path,
        "varType": var_type,
        "varNr": str(var_nr),
        "isSystem": is_system,
        "defaultState": default_state,
    }
    if var_list is not None:
        n["varList"] = var_list
    if var_value is not None:
        n["varValue"] = var_value
    if master_document_id is not None:
        n["masterDocumentId"] = master_document_id
    if children is not None:
        n["children"] = children
    return n


def find_by_code(nodes: list, code: str):
    for n in nodes or []:
        if n.get("varCode") == code:
            return n
        hit = find_by_code(n.get("children") or [], code)
        if hit is not None:
            return hit
    return None


def ensure_child(parent: dict, node: dict) -> dict:
    children = parent.setdefault("children", [])
    code = node["varCode"]
    existing = next((c for c in children if c.get("varCode") == code), None)
    if existing is None:
        children.append(node)
        return node
    # update path/name if provided
    for k in ("varPath", "varName", "varType", "varDataType", "defaultState"):
        if k in node and node[k] is not None:
            existing[k] = node[k]
    if node.get("children"):
        for ch in node["children"]:
            ensure_child(existing, ch)
    return existing


def rename_ext_id_paths(node: dict) -> None:
    p = node.get("varPath")
    if isinstance(p, str) and p.endswith(".ext_id"):
        node["varPath"] = p[: -len(".ext_id")] + ".externalId"
    if node.get("varCode", "").endswith("_ext_id") or node.get("varCode") in {
        "ph_ext_id",
        "io_ext_id",
        "ph_addr_ext_id",
        "io_addr_ext_id",
        "ph_doc_ext_id",
        "io_doc_ext_id",
        "org_ext_id",
        "person_ext_id",
        "addr_ext_id",
        "doc_ext_id",
    }:
        # keep code, only path matters for materialize
        pass
    for ch in node.get("children") or []:
        rename_ext_id_paths(ch)


def patch_party_json() -> None:
    path = META / "Party.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    root = data["attributes"][0]

    ensure_child(
        root,
        leaf(
            "party_ids",
            "Идентификаторы участника",
            "party",
            var_type="OBJECT",
            var_data_type="OBJECT",
            var_nr="5",
            children=[
                leaf("party_partyId", "partyId", "party.partyId", var_nr="1"),
                leaf("party_masterPartyId", "masterPartyId", "party.masterPartyId", var_nr="2"),
            ],
        ),
    )

    person = find_by_code([root], "person")
    if person is not None:
        ensure_child(person, leaf("person_isPrimary", "Признак основного", "person.isPrimary", var_nr="0"))
        # rename ext_id path
        for ch in person.get("children") or []:
            if ch.get("varCode") == "person_ext_id":
                ch["varPath"] = "person.externalId"
                ch["varName"] = "Внешний id"

    contacts = find_by_code([root], "contacts")
    if contacts is not None:
        ensure_child(
            contacts,
            leaf(
                "contacts_others",
                "Прочие контакты",
                "contacts.others",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="10",
                children=[
                    leaf("contacts_others_channelCode", "Канал", "contacts.others[*].channelCode", var_nr="1"),
                    leaf("contacts_others_contactType", "Тип", "contacts.others[*].contactType", var_nr="2"),
                    leaf("contacts_others_value", "Значение", "contacts.others[*].value", var_nr="3"),
                ],
            ),
        )

    # identifiers / addresses isPrimary + externalId on master docs are relative paths in ADDRESS/DOCUMENT;
    # for PARTY embeddings keep stubs, add isPrimary on identifiers/addresses objects if present.
    for code in ("identifiers", "addresses"):
        node = find_by_code([root], code)
        if node is None:
            continue
        ensure_child(
            node,
            leaf(f"{code}_isPrimary", "Признак основного", f"{code}[*].isPrimary", var_nr="0"),
        )

    org = find_by_code([root], "organization")
    if org is not None:
        for ch in org.get("children") or []:
            if ch.get("varCode") == "org_ext_id":
                ch["varPath"] = "organization.externalId"

    rename_ext_id_paths(root)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("patched", path.name)


def contacts_others_block(prefix: str, base_path: str, nr: str) -> dict:
    return leaf(
        f"{prefix}_contacts_others",
        "Прочие контакты",
        f"{base_path}.others",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr=nr,
        children=[
            leaf(f"{prefix}_contacts_others_channelCode", "Канал", f"{base_path}.others[*].channelCode", var_nr="1"),
            leaf(f"{prefix}_contacts_others_contactType", "Тип", f"{base_path}.others[*].contactType", var_nr="2"),
            leaf(f"{prefix}_contacts_others_value", "Значение", f"{base_path}.others[*].value", var_nr="3"),
        ],
    )


def party_ids_block(prefix: str, base_path: str, nr: str) -> dict:
    return leaf(
        f"{prefix}_party",
        "Party ids",
        base_path,
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr=nr,
        children=[
            leaf(f"{prefix}_partyId", "partyId", f"{base_path}.partyId", var_nr="1"),
            leaf(f"{prefix}_masterPartyId", "masterPartyId", f"{base_path}.masterPartyId", var_nr="2"),
        ],
    )


def coverages_block() -> dict:
    base = "insuredObjects[0].coverages[*]"
    return leaf(
        "io_coverages",
        "Покрытия",
        "insuredObjects[0].coverages",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="15",
        children=[
            leaf("co_coverageCode", "Код покрытия", f"{base}.coverageCode", var_nr="1"),
            leaf("co_coverageName", "Название покрытия", f"{base}.coverageName", var_nr="2"),
            leaf("co_risks", "Риски", f"{base}.risks", var_nr="3"),
            leaf("co_startDate", "Начало покрытия", f"{base}.startDate", var_nr="4"),
            leaf("co_endDate", "Окончание покрытия", f"{base}.endDate", var_nr="5"),
            leaf("co_sumInsured", "СС покрытия", f"{base}.sumInsured", var_data_type="NUMBER", var_nr="6"),
            leaf("co_premium", "Премия покрытия", f"{base}.premium", var_data_type="NUMBER", var_nr="7"),
            leaf("co_deductibleId", "Id франшизы", f"{base}.deductibleId", var_data_type="NUMBER", var_nr="8"),
            leaf("co_deductibleText", "Текст франшизы", f"{base}.deductibleText", var_nr="9"),
        ],
    )


def pet_block() -> dict:
    base = "insuredObjects[0].pet"
    return leaf(
        "io_pet",
        "Питомец",
        base,
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="160",
        children=[
            leaf("io_pet_species", "Вид", f"{base}.species", var_nr="1"),
            leaf("io_pet_breed", "Порода", f"{base}.breed", var_nr="2"),
            leaf("io_pet_name", "Кличка", f"{base}.name", var_nr="3"),
            leaf("io_pet_gender", "Пол", f"{base}.gender", var_nr="4"),
            leaf("io_pet_age", "Возраст", f"{base}.age", var_nr="5"),
            leaf("io_pet_distinguishingMark", "Особые приметы", f"{base}.distinguishingMark", var_nr="6"),
        ],
    )


def options_block() -> dict:
    base = "options[*]"
    return leaf(
        "options",
        "Опции / кроссы",
        "options",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="5000",
        is_system=True,
        children=[
            leaf("opt_code", "Код опции", f"{base}.code", var_nr="1"),
            leaf("opt_name", "Название опции", f"{base}.name", var_nr="2"),
            leaf("opt_category", "Категория", f"{base}.category", var_nr="3"),
            leaf("opt_premium", "Премия опции", f"{base}.premium", var_data_type="NUMBER", var_nr="4"),
            leaf("opt_contractNr", "Номер договора опции", f"{base}.contractNr", var_nr="5"),
            leaf("opt_isSelected", "Выбрана", f"{base}.isSelected", var_nr="6"),
        ],
    )


def rates_block() -> dict:
    base = "rates[*]"
    return leaf(
        "rates",
        "Курсы валют",
        "rates",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="120",
        is_system=True,
        children=[
            leaf("rate_sourceCurrency", "Исходная валюта", f"{base}.sourceCurrency", var_nr="1"),
            leaf("rate_targetCurrency", "Целевая валюта", f"{base}.targetCurrency", var_nr="2"),
            leaf("rate_value", "Курс", f"{base}.rate", var_data_type="NUMBER", var_nr="3"),
            leaf("rate_date", "Дата курса", f"{base}.rateDate", var_nr="4"),
        ],
    )


def subjects_block(code: str, name: str, base_path: str, nr: str) -> dict:
    # subjects[*].party is a full party object in wire (nested party.party / person...)
    party_base = f"{base_path}[*].party"
    return leaf(
        code,
        name,
        base_path,
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr=nr,
        children=[
            leaf(
                f"{code}_party",
                "Участник",
                party_base,
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="1",
                master_document_id="PARTY",
                children=[
                    leaf(f"{code}_partyId", "partyId", f"{party_base}.party.partyId", var_nr="1"),
                    leaf(f"{code}_masterPartyId", "masterPartyId", f"{party_base}.party.masterPartyId", var_nr="2"),
                ],
            ),
            leaf(
                f"{code}_roles",
                "Роли",
                f"{base_path}[*].roles",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="2",
                children=[
                    leaf(f"{code}_role", "Роль", f"{base_path}[*].roles[*].role", var_nr="1"),
                    leaf(
                        f"{code}_role_attributes",
                        "Атрибуты роли",
                        f"{base_path}[*].roles[*].attributes",
                        var_type="OBJECT",
                        var_data_type="OBJECT",
                        var_nr="2",
                    ),
                ],
            ),
        ],
    )


def patch_insurance_contract() -> None:
    path = META / "Insurance_contract.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    roots = data.setdefault("attributes", [])
    policy = find_by_code(roots, "policy")
    if policy is None:
        raise RuntimeError("policy root not found")

    # --- P0 header fields under policy ---
    for f in [
        leaf("pl_draftId", "Draft Id", "draftId", var_nr="3", is_system=True),
        leaf("pl_publicId", "Public Id", "publicId", var_nr="4", is_system=True),
        leaf("pl_productVersion", "Версия продукта", "productVersion", var_nr="6", is_system=True),
        leaf("pl_statusCode", "Статус договора", "statusCode", var_nr="7", is_system=True),
    ]:
        ensure_child(policy, f)

    grp_dates = find_by_code([policy], "grp_dates")
    if grp_dates is not None:
        ensure_child(grp_dates, leaf("pl_createDate", "Дата создания", "createDate", var_nr="15", is_system=True))
        ensure_child(
            grp_dates,
            leaf("pl_cancellationDate", "Дата аннулирования", "cancellationDate", var_nr="16", is_system=True),
        )

    grp_premium = find_by_code([policy], "grp_premium")
    if grp_premium is not None:
        cur = find_by_code([grp_premium], "pl_currencyCode")
        if cur is not None:
            cur["varPath"] = "productCurrencyCode"
            cur["varName"] = "Валюта продукта"
            cur["varCode"] = "pl_productCurrencyCode"
        else:
            ensure_child(
                grp_premium,
                leaf("pl_productCurrencyCode", "Валюта продукта", "productCurrencyCode", var_nr="21", is_system=True),
            )
        ensure_child(
            grp_premium,
            leaf("pl_paymentAmount", "Сумма платежа", "paymentAmount", var_data_type="NUMBER", var_nr="22", is_system=True),
        )
        ensure_child(
            grp_premium,
            leaf(
                "pl_paymentCurrencyCode",
                "Валюта платежа",
                "paymentCurrencyCode",
                var_nr="23",
                is_system=True,
            ),
        )

    grp_payments = find_by_code([policy], "grp_payments")
    if grp_payments is not None:
        prem = find_by_code([grp_payments], "pl_premium")
        if prem is not None:
            prem["varType"] = "IN"
            prem["varPath"] = "premium"
            prem["varDataType"] = "NUMBER"
        else:
            ensure_child(
                grp_payments,
                leaf("pl_premium", "Премия договора", "premium", var_data_type="NUMBER", var_nr="20", is_system=True),
            )

    ensure_child(policy, rates_block())

    # leftover MAGIC in this file → IN (value via enricher/jsonPath)
    def demagic(n: dict) -> None:
        if (n.get("varType") or "").upper() == "MAGIC":
            n["varType"] = "IN"
            if not n.get("varPath") or n.get("varPath") in ("*", "null", None):
                # keep empty path only if unknown; travel print fields get concrete paths below
                pass
        for ch in n.get("children") or []:
            demagic(ch)

    demagic(policy)
    for code, path_val in (
        ("io_travelRoutes", "insuredObjects[0].travelRoutes"),
        ("io_travelTimetable", "insuredObjects[0].travelTimetable"),
        ("ph_age_issue", "policyHolder.person.ageAtIssueDate"),
        ("ph_age_end", "policyHolder.person.ageAtEndDate"),
        ("io_age_issue", "insuredObjects[0].person.ageAtIssueDate"),
        ("io_age_end", "insuredObjects[0].person.ageAtEndDate"),
    ):
        node = find_by_code([policy], code)
        if node is not None:
            node["varType"] = "IN"
            node["varPath"] = path_val

    # policy attributes container
    pl_attr = find_by_code([policy], "pl_attr")
    if pl_attr is not None:
        pl_attr["varPath"] = "attributes"
        pl_attr["varName"] = "Дополнительные параметры договора"
        pl_attr["isSystem"] = True
        pl_attr["system"] = True
    else:
        ensure_child(
            policy,
            leaf(
                "pl_attr",
                "Дополнительные параметры договора",
                "attributes",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="450",
                is_system=True,
            ),
        )

    # --- policyHolder party ids / isPrimary / contacts.others ---
    ph = find_by_code([policy], "policyHolder") or find_by_code(roots, "policyHolder")
    # may be nested under policy children with different code
    if ph is None:
        # search by path-ish
        for n in policy.get("children") or []:
            if "policyHolder" in (n.get("varPath") or "") or n.get("varCode") in {"ph", "policyHolder", "grp_policyHolder"}:
                ph = n
                break
    # Insurance schema uses object under policy with masterDocument PARTY; find ph_person parent
    ph_person = find_by_code([policy], "ph_person") or find_by_code(roots, "io_person")
    # Better: find node with varPath policyHolder
    def find_path(nodes, needle):
        for n in nodes or []:
            if (n.get("varPath") or "") == needle or (n.get("varPath") or "").startswith(needle + ".") and n.get("varType") == "OBJECT" and needle.count(".") == (n.get("varPath") or "").count("."):
                if (n.get("varPath") or "") == needle:
                    return n
            hit = find_path(n.get("children") or [], needle)
            if hit is not None:
                return hit
        return None

    ph_obj = find_path([policy], "policyHolder")
    if ph_obj is None:
        # often policyHolder is OBJECT with path policyHolder
        ph_obj = find_by_code([policy], "ph") 
    if ph_obj is not None:
        ensure_child(ph_obj, party_ids_block("ph", "policyHolder.party", "5"))
        ph_person_node = find_by_code([ph_obj], "ph_person") or find_path([ph_obj], "policyHolder.person")
        # children may use codes like ph_firstName under person object
        person_obj = None
        for c in ph_obj.get("children") or []:
            if c.get("varCode") in {"ph_person", "person"} or (c.get("varPath") or "") == "policyHolder.person":
                person_obj = c
                break
        if person_obj is not None:
            ensure_child(person_obj, leaf("ph_isPrimary", "Признак основного", "policyHolder.person.isPrimary", var_nr="0"))
            for ch in person_obj.get("children") or []:
                if "ext_id" in (ch.get("varPath") or "") or ch.get("varCode") in {"ph_ext_id", "person_ext_id"}:
                    ch["varPath"] = "policyHolder.person.externalId"
        contacts_obj = None
        for c in ph_obj.get("children") or []:
            if c.get("varCode") in {"ph_contacts", "contacts"} or (c.get("varPath") or "") == "policyHolder.contacts":
                contacts_obj = c
                break
        if contacts_obj is not None:
            ensure_child(contacts_obj, contacts_others_block("ph", "policyHolder.contacts", "10"))
        for code, path_base in (
            ("ph_identifiers", "policyHolder.identifiers"),
            ("ph_addresses", "policyHolder.addresses"),
            ("identifiers", "policyHolder.identifiers"),
            ("addresses", "policyHolder.addresses"),
        ):
            node = find_by_code([ph_obj], code)
            if node is None:
                continue
            ensure_child(node, leaf(f"{code}_isPrimary", "Признак основного", f"{path_base}[*].isPrimary", var_nr="0"))
            for ch in node.get("children") or []:
                vp = ch.get("varPath") or ""
                if vp.endswith(".ext_id"):
                    ch["varPath"] = vp.replace(".ext_id", ".externalId")

        org_obj = None
        for c in ph_obj.get("children") or []:
            if "organization" in (c.get("varPath") or "") or c.get("varCode") in {"ph_organization", "organization"}:
                org_obj = c
                break
        if org_obj is not None:
            for ch in org_obj.get("children") or []:
                vp = ch.get("varPath") or ""
                if vp.endswith(".ext_id"):
                    ch["varPath"] = vp.replace(".ext_id", ".externalId")

    # --- insured object ---
    io = None
    for c in policy.get("children") or []:
        if c.get("varCode") == "insuredObject" or (c.get("varPath") or "") == "insuredObjects[0]":
            io = c
            break
    if io is None:
        raise RuntimeError("insuredObject not found")

    for f in [
        leaf("io_objectId", "Id объекта", "insuredObjects[0].objectId", var_nr="2", is_system=True),
        leaf("io_currencyCode", "Валюта объекта", "insuredObjects[0].currencyCode", var_nr="3"),
        leaf("io_premium", "Премия объекта", "insuredObjects[0].premium", var_data_type="NUMBER", var_nr="4"),
        leaf(
            "io_premiumInProductCurrency",
            "Премия объекта в валюте продукта",
            "insuredObjects[0].premiumInProductCurrency",
            var_data_type="NUMBER",
            var_nr="5",
        ),
    ]:
        ensure_child(io, f)

    ensure_child(io, party_ids_block("io", "insuredObjects[0].party", "6"))
    ensure_child(io, coverages_block())
    ensure_child(io, pet_block())

    # arrivalDate in travel segments
    travel = find_by_code([io], "io_travelSegments")
    if travel is not None:
        ensure_child(
            travel,
            leaf(
                "io_arrivalDate",
                "Дата прилета",
                "insuredObjects[0].travelSegments[*].arrivalDate",
                var_nr="108",
            ),
        )

    # contacts.others on IO
    io_contacts = None
    for c in io.get("children") or []:
        if c.get("varCode") in {"io_contacts", "contacts"} or (c.get("varPath") or "") == "insuredObjects[0].contacts":
            io_contacts = c
            break
    if io_contacts is not None:
        ensure_child(io_contacts, contacts_others_block("io", "insuredObjects[0].contacts", "10"))

    # person isPrimary + externalId on IO
    io_person = None
    for c in io.get("children") or []:
        if c.get("varCode") in {"io_person", "person"} or (c.get("varPath") or "") == "insuredObjects[0].person":
            io_person = c
            break
    if io_person is not None:
        ensure_child(io_person, leaf("io_isPrimary", "Признак основного", "insuredObjects[0].person.isPrimary", var_nr="0"))
        for ch in io_person.get("children") or []:
            vp = ch.get("varPath") or ""
            if vp.endswith(".ext_id"):
                ch["varPath"] = vp.replace(".ext_id", ".externalId")

    for code, path_base in (
        ("io_identifier", "insuredObjects[0].identifiers"),
        ("io_address", "insuredObjects[0].addresses"),
        ("io_identifiers", "insuredObjects[0].identifiers"),
        ("io_addresses", "insuredObjects[0].addresses"),
    ):
        node = find_by_code([io], code)
        if node is None:
            continue
        ensure_child(node, leaf(f"{code}_isPrimary", "Признак основного", f"{path_base}[*].isPrimary", var_nr="0"))
        for ch in node.get("children") or []:
            vp = ch.get("varPath") or ""
            if vp.endswith(".ext_id"):
                ch["varPath"] = vp.replace(".ext_id", ".externalId")

    # propertyTypeCode alignment
    prop = find_by_code([io], "io_property")
    if prop is not None:
        ptc = find_by_code([prop], "io_propertyTypeCode")
        if ptc is not None:
            ptc["varPath"] = "insuredObjects[0].property.propertyTypeCode"
        else:
            # maybe named differently
            for ch in prop.get("children") or []:
                if "propertyType" in (ch.get("varPath") or "") or "propertyType" in (ch.get("varCode") or ""):
                    ch["varPath"] = "insuredObjects[0].property.propertyTypeCode"
                    ch["varCode"] = "io_propertyTypeCode"
                    ch["varName"] = "Тип имущества"

    ensure_child(io, subjects_block("io_subjects", "Subjects объекта", "insuredObjects[0].subjects", "180"))

    # top-level subjects + options under roots (siblings of policy)
    # keep under policy as well for discoverability; also add as root-level objects
    ensure_child(policy, subjects_block("pl_subjects", "Subjects договора", "subjects", "480"))
    ensure_child(policy, options_block())

    # global rename remaining ext_id in this document
    rename_ext_id_paths(policy)

    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("patched", path.name)


def main():
    patch_party_json()
    patch_insurance_contract()
    # quick verification
    ic = json.loads((META / "Insurance_contract.json").read_text(encoding="utf-8"))
    paths = set()

    def w(nodes):
        for n in nodes or []:
            if n.get("varPath"):
                paths.add(n["varPath"])
            w(n.get("children"))

    w(ic.get("attributes"))
    need = [
        "draftId",
        "publicId",
        "productVersion",
        "statusCode",
        "createDate",
        "cancellationDate",
        "paymentAmount",
        "paymentCurrencyCode",
        "productCurrencyCode",
        "premium",
        "rates",
        "options",
        "subjects",
        "policyHolder.party.partyId",
        "policyHolder.person.isPrimary",
        "policyHolder.contacts.others",
        "insuredObjects[0].objectId",
        "insuredObjects[0].currencyCode",
        "insuredObjects[0].premium",
        "insuredObjects[0].premiumInProductCurrency",
        "insuredObjects[0].coverages",
        "insuredObjects[0].party.partyId",
        "insuredObjects[0].pet",
        "insuredObjects[0].subjects",
        "insuredObjects[0].travelSegments[*].arrivalDate",
        "insuredObjects[0].property.propertyTypeCode",
        "policyHolder.person.externalId",
    ]
    print("VERIFY")
    for n in need:
        ok = any(n == p or n in p for p in paths)
        print(("OK" if ok else "MISS"), n)


if __name__ == "__main__":
    main()
