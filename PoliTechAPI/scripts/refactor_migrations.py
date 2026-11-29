"""Greenfield migration squash + master schema JSON from former V3 attribute seeds."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(r"c:\projects\PtDocker\PoliTechAPI\pt-launcher\src\main\resources")
MIG = ROOT / "db" / "migration"
META = ROOT / "bootstrap" / "Metadata"


def write_json(path: Path, payload: dict) -> None:
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def node(
    *,
    var_code: str,
    var_name: str,
    var_path: str,
    var_type: str,
    var_data_type: str,
    var_nr: str,
    children: list | None = None,
    var_value: str | None = None,
    var_list: str | None = None,
    is_system: bool = False,
    default_state: str = "ENABLED",
    master_document_id: str | None = None,
) -> dict:
    n = {
        "varDataType": var_data_type,
        "varCode": var_code,
        "varName": var_name,
        "varPath": var_path,
        "varType": var_type,
        "varNr": var_nr,
        "isSystem": is_system,
        "defaultState": default_state,
    }
    if var_value is not None:
        n["varValue"] = var_value
    if var_list is not None:
        n["varList"] = var_list
    if master_document_id is not None:
        n["masterDocumentId"] = master_document_id
    if children is not None:
        n["children"] = children
    return n


def build_address() -> dict:
    children = [
        node(var_code="addr_typeCode", var_name="Тип адреса", var_path="typeCode", var_type="IN", var_data_type="STRING", var_nr="1", var_value="REGISTRATION", var_list="addressType"),
        node(var_code="addr_countryCode", var_name="Код страны", var_path="countryCode", var_type="IN", var_data_type="STRING", var_nr="2", var_value="RU", var_list="country2"),
        node(var_code="addr_region", var_name="Регион", var_path="region", var_type="IN", var_data_type="STRING", var_nr="3"),
        node(var_code="addr_city", var_name="Город", var_path="city", var_type="IN", var_data_type="STRING", var_nr="4"),
        node(var_code="addr_street", var_name="Улица", var_path="street", var_type="IN", var_data_type="STRING", var_nr="5"),
        node(var_code="addr_house", var_name="Дом", var_path="house", var_type="IN", var_data_type="STRING", var_nr="6"),
        node(var_code="addr_building", var_name="Строение", var_path="building", var_type="IN", var_data_type="STRING", var_nr="7"),
        node(var_code="addr_flat", var_name="Квартира", var_path="flat", var_type="IN", var_data_type="STRING", var_nr="8"),
        node(var_code="addr_room", var_name="Комната", var_path="room", var_type="IN", var_data_type="STRING", var_nr="9"),
        node(var_code="addr_zipCode", var_name="Индекс", var_path="zipCode", var_type="IN", var_data_type="STRING", var_nr="10"),
        node(var_code="addr_kladrId", var_name="Код КЛАДР", var_path="kladrId", var_type="IN", var_data_type="STRING", var_nr="11"),
        node(var_code="addr_fiasId", var_name="Код ФИАС", var_path="fiasId", var_type="IN", var_data_type="STRING", var_nr="12"),
        node(var_code="addr_addressStr", var_name="Адресная строка", var_path="addressStr", var_type="IN", var_data_type="STRING", var_nr="13"),
        node(var_code="addr_addressStrEn", var_name="Адресная строка (EN)", var_path="addressStrEn", var_type="IN", var_data_type="STRING", var_nr="14"),
        node(var_code="addr_ext_id", var_name="Внешний id", var_path="ext_id", var_type="IN", var_data_type="STRING", var_nr="15"),
    ]
    return {
        "code": "ADDRESS",
        "name": "Адрес",
        "attributes": [
            node(
                var_code="address",
                var_name="Адрес",
                var_path="*",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="1",
                children=children,
            )
        ],
    }


def build_document() -> dict:
    children = [
        node(var_code="doc_typeCode", var_name="Тип документа", var_path="typeCode", var_type="IN", var_data_type="STRING", var_nr="1", var_list="identifierType"),
        node(var_code="doc_serial", var_name="Серия", var_path="serial", var_type="IN", var_data_type="STRING", var_nr="2"),
        node(var_code="doc_number", var_name="Номер", var_path="number", var_type="IN", var_data_type="STRING", var_nr="3"),
        node(var_code="doc_dateIssue", var_name="Дата выдачи", var_path="dateIssue", var_type="IN", var_data_type="STRING", var_nr="4"),
        node(var_code="doc_validUntil", var_name="Действительно до", var_path="validUntil", var_type="IN", var_data_type="STRING", var_nr="5"),
        node(var_code="doc_whom", var_name="Кем выдан", var_path="whom", var_type="IN", var_data_type="STRING", var_nr="6"),
        node(var_code="doc_divisionCode", var_name="Код подразделения", var_path="divisionCode", var_type="IN", var_data_type="STRING", var_nr="7"),
        node(var_code="doc_countryCode", var_name="Страна выдачи", var_path="countryCode", var_type="IN", var_data_type="STRING", var_nr="8", var_value="RU", var_list="country2"),
        node(var_code="doc_ext_id", var_name="Внешний id", var_path="ext_id", var_type="IN", var_data_type="STRING", var_nr="9"),
    ]
    return {
        "code": "DOCUMENT",
        "name": "Документ",
        "attributes": [
            node(
                var_code="document",
                var_name="Документ",
                var_path="*",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="1",
                children=children,
            )
        ],
    }


def build_party() -> dict:
    person = node(
        var_code="person",
        var_name="Физ.лицо",
        var_path="person",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="10",
        children=[
            node(var_code="person_lastName", var_name="Фамилия", var_path="person.lastName", var_type="IN", var_data_type="STRING", var_nr="1"),
            node(var_code="person_firstName", var_name="Имя", var_path="person.firstName", var_type="IN", var_data_type="STRING", var_nr="2"),
            node(var_code="person_middleName", var_name="Отчество", var_path="person.middleName", var_type="IN", var_data_type="STRING", var_nr="3"),
            node(var_code="person_fullName", var_name="Полное ФИО", var_path="person.fullName", var_type="IN", var_data_type="STRING", var_nr="4"),
            node(var_code="person_fullNameEn", var_name="Полное ФИО (EN)", var_path="person.fullNameEn", var_type="IN", var_data_type="STRING", var_nr="5"),
            node(var_code="person_birthDate", var_name="Дата рождения", var_path="person.birthDate", var_type="IN", var_data_type="STRING", var_nr="6"),
            node(var_code="person_birthPlace", var_name="Место рождения", var_path="person.birthPlace", var_type="IN", var_data_type="STRING", var_nr="7"),
            node(var_code="person_citizenship", var_name="Гражданство", var_path="person.citizenship", var_type="IN", var_data_type="STRING", var_nr="8", var_value="RU", var_list="country2"),
            node(var_code="person_gender", var_name="Пол", var_path="person.gender", var_type="IN", var_data_type="STRING", var_nr="9", var_list="gender"),
            node(var_code="person_familyState", var_name="Семейное положение", var_path="person.familyState", var_type="IN", var_data_type="STRING", var_nr="10", var_value="SINGLE", var_list="familyState"),
            node(var_code="person_isResident", var_name="Резидент РФ", var_path="person.isResident", var_type="IN", var_data_type="STRING", var_nr="11", var_value="true", var_list="yesNo"),
            node(var_code="person_isPublicOfficial", var_name="Признак ПДЛ", var_path="person.isPublicOfficial", var_type="IN", var_data_type="STRING", var_nr="12", var_list="yesNo"),
            node(var_code="person_ext_id", var_name="Внешний id", var_path="person.ext_id", var_type="IN", var_data_type="STRING", var_nr="13"),
        ],
    )
    organization = node(
        var_code="organization",
        var_name="Юр.лицо",
        var_path="organization",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="12",
        children=[
            node(var_code="org_country", var_name="Код страны регистрации", var_path="organization.country", var_type="IN", var_data_type="STRING", var_nr="1", var_list="country2"),
            node(var_code="org_inn", var_name="ИНН", var_path="organization.inn", var_type="IN", var_data_type="STRING", var_nr="2"),
            node(var_code="org_fullName", var_name="Полное наименование", var_path="organization.fullName", var_type="IN", var_data_type="STRING", var_nr="3"),
            node(var_code="org_fullNameEn", var_name="Полное наименование (EN)", var_path="organization.fullNameEn", var_type="IN", var_data_type="STRING", var_nr="4"),
            node(var_code="org_shortName", var_name="Краткое наименование", var_path="organization.shortName", var_type="IN", var_data_type="STRING", var_nr="5"),
            node(var_code="org_ogrn", var_name="ОГРН", var_path="organization.ogrn", var_type="IN", var_data_type="STRING", var_nr="6"),
            node(var_code="org_kpp", var_name="КПП", var_path="organization.kpp", var_type="IN", var_data_type="STRING", var_nr="7"),
            node(var_code="org_okved", var_name="ОКВЭД", var_path="organization.okved", var_type="IN", var_data_type="STRING", var_nr="8"),
            node(var_code="org_okpo", var_name="ОКПО", var_path="organization.okpo", var_type="IN", var_data_type="STRING", var_nr="9"),
            node(var_code="org_legalForm", var_name="ОПФ", var_path="organization.legalForm", var_type="IN", var_data_type="STRING", var_nr="10"),
            node(var_code="org_isResident", var_name="Резидент РФ", var_path="organization.isResident", var_type="IN", var_data_type="STRING", var_nr="11", var_value="true", var_list="yesNo"),
            node(var_code="org_group", var_name="Группа", var_path="organization.group", var_type="IN", var_data_type="STRING", var_nr="12"),
            node(var_code="org_ext_id", var_name="Внешний id", var_path="organization.ext_id", var_type="IN", var_data_type="STRING", var_nr="13"),
            node(var_code="org_nciCode", var_name="НСИ код", var_path="organization.nciCode", var_type="IN", var_data_type="STRING", var_nr="14"),
        ],
    )
    contacts = node(
        var_code="contacts",
        var_name="Контакты",
        var_path="contacts",
        var_type="OBJECT",
        var_data_type="OBJECT",
        var_nr="11",
        children=[
            node(var_code="contacts_phone", var_name="Телефон", var_path="contacts.phone", var_type="IN", var_data_type="STRING", var_nr="1"),
            node(var_code="contacts_email", var_name="Email", var_path="contacts.email", var_type="IN", var_data_type="STRING", var_nr="2"),
        ],
    )
    return {
        "code": "PARTY",
        "name": "Участник договора",
        "attributes": [
            node(
                var_code="party",
                var_name="Участник договора",
                var_path="*",
                var_type="OBJECT",
                var_data_type="OBJECT",
                var_nr="1",
                children=[
                    person,
                    organization,
                    contacts,
                    node(
                        var_code="addresses",
                        var_name="Адрес",
                        var_path="addresses[?(@.isPrimary)]",
                        var_type="OBJECT",
                        var_data_type="OBJECT",
                        var_nr="14",
                        master_document_id="ADDRESS",
                    ),
                    node(
                        var_code="identifiers",
                        var_name="Документ",
                        var_path="identifiers[?(@.isPrimary)]",
                        var_type="OBJECT",
                        var_data_type="OBJECT",
                        var_nr="13",
                        master_document_id="DOCUMENT",
                    ),
                ],
            )
        ],
    }


def patch_insurance_contract() -> None:
    path = META / "Insurance_contract.json"
    data = json.loads(path.read_text(encoding="utf-8"))

    def walk(nodes: list) -> None:
        for n in nodes:
            if not isinstance(n, dict):
                continue
            if n.get("varCode") == "pl_attr":
                n["varName"] = "Дополнительные параметры договора"
                n["varPath"] = "attributes"
                n["varNr"] = "450"
                n["isSystem"] = True
                n["system"] = True
            if n.get("varCode") == "insuredObject":
                children = n.setdefault("children", [])
                if not any(c.get("varCode") == "io_attr" for c in children if isinstance(c, dict)):
                    children.append(
                        {
                            "system": False,
                            "varDataType": "OBJECT",
                            "varCode": "io_attr",
                            "varName": "Дополнительные параметры объекта",
                            "varPath": "insuredObjects[0].attributes",
                            "varType": "OBJECT",
                            "varNr": "20",
                            "isSystem": False,
                            "defaultState": "ENABLED",
                        }
                    )
            walk(n.get("children") or [])

    walk(data.get("attributes") or [])
    write_json(path, data)


def read(name: str) -> str:
    return (MIG / name).read_text(encoding="utf-8").rstrip() + "\n\n"


def squash_migrations() -> None:
    schema = []
    schema.append("-- Squashed greenfield schema (former V1 + DDL from V4..V8, V15, V22).\n")
    schema.append("-- mt_attribute_def rows are NOT seeded here; loaded from bootstrap/Metadata/*.json\n\n")
    schema.append(read("V1__Full_database_schema.sql"))
    schema.append("-- === former V4__calculator_templates.sql ===\n")
    schema.append(read("V4__calculator_templates.sql"))
    schema.append("-- === former V5__currency_rates.sql ===\n")
    schema.append(read("V5__currency_rates.sql"))
    schema.append("-- === former V6__payments.sql ===\n")
    schema.append(read("V6__payments.sql"))
    schema.append("-- === former V7__rules.sql + V22 PACKAGE scope ===\n")
    schema.append(
        """create table if not exists pt_rules (
    id                  bigint primary key default nextval('pt_seq'),
    tid                 bigint not null,
    code                varchar(64) not null,
    name                varchar(300) not null,
    scope_type          varchar(16) not null,
    scope_code          varchar(128) not null,
    rule_type           varchar(32) not null,
    priority            int not null default 100,
    record_status       varchar(16) not null default 'ACTIVE',
    expression_language varchar(16) not null default 'CEL',
    expression          text not null,
    message             varchar(500) not null,
    llm_text            text,
    created_at          timestamptz not null default now(),
    updated_at          timestamptz not null default now(),
    constraint chk_pt_rules_scope check (scope_type in ('PRODUCT','PACKAGE','LOB','TENANT','CLIENT')),
    constraint chk_pt_rules_status check (record_status in ('ACTIVE','INACTIVE','DELETED'))
);

create unique index if not exists ux_pt_rules_tid_code_active
    on pt_rules (tid, code)
    where record_status = 'ACTIVE';

create index if not exists idx_pt_rules_lookup
    on pt_rules (tid, rule_type, scope_type, scope_code, record_status, priority);

"""
    )
    schema.append("-- === former V8__llm_exchange.sql ===\n")
    schema.append(read("V8__llm_exchange.sql"))
    schema.append("-- === former V15__policy_forms.sql ===\n")
    # drop INSERT from policy forms seed? keep seed of forms catalog - not attribute_def
    schema.append(read("V15__policy_forms.sql"))

    (MIG / "V1__Full_database_schema.sql").write_text("".join(schema), encoding="utf-8")

    v3 = """-- Metadata seed without mt_attribute_def (schema JSON via InitialDataBootstrapRunner).
INSERT INTO mt_contract_model (tid, code, name) VALUES (1, 'PARTY', 'Участник договора');
INSERT INTO mt_contract_model (tid, code, name) VALUES (1, 'DOCUMENT', 'Документ');
INSERT INTO mt_contract_model (tid, code, name) VALUES (1, 'ADDRESS', 'Адрес');

INSERT INTO pt_insurance_company VALUES (112, 1, 'sk', 'SK', 'active', '{}', 'ACTIVE', '2026-04-06 14:59:36.107812', '2026-04-06 14:59:36.107812');
"""
    (MIG / "V3__metadata.sql").write_text(v3, encoding="utf-8")

    # V4 = former V9 ref data
    ref = read("V9__ref_data.sql")
    (MIG / "V4__ref_data.sql").write_text(ref, encoding="utf-8")

    v5 = """-- Copy ref catalogs sys (tid=1) → DEMO (tid=10).
-- Contract schema attrs are loaded from bootstrap JSON (not copied here).

INSERT INTO mt_contract_model (tid, code, name)
SELECT 10, s.code, s.name
FROM mt_contract_model s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM mt_contract_model x
      WHERE x.tid = 10
        AND x.code = s.code
  );

INSERT INTO pt_refdicts (tid, code, name)
SELECT 10, s.code, s.name
FROM pt_refdicts s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM pt_refdicts x
      WHERE x.tid = 10
        AND x.code = s.code
  );

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name)
SELECT 10, s.ref_code, s.md_code, s.md_name
FROM pt_refdata s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM pt_refdata x
      WHERE x.tid = 10
        AND x.ref_code = s.ref_code
        AND x.md_code = s.md_code
  );
"""
    (MIG / "V5__demo_tenant_catalog_copy.sql").write_text(v5, encoding="utf-8")

    remove = [
        "V4__calculator_templates.sql",
        "V5__currency_rates.sql",
        "V6__payments.sql",
        "V7__rules.sql",
        "V8__llm_exchange.sql",
        "V9__ref_data.sql",
        "V15__policy_forms.sql",
        "V19__demo_tenant_catalog_copy.sql",
        "V20__extension_attr_containers.sql",
        "V22__rules_scope_package.sql",
    ]
    for name in remove:
        p = MIG / name
        if p.exists():
            p.unlink()
            print("removed", name)


def main() -> None:
    META.mkdir(parents=True, exist_ok=True)
    write_json(META / "Address.json", build_address())
    write_json(META / "Document.json", build_document())
    write_json(META / "Party.json", build_party())
    patch_insurance_contract()
    squash_migrations()
    print("done")
    print("migrations:", sorted(p.name for p in MIG.glob("*.sql")))


if __name__ == "__main__":
    main()
