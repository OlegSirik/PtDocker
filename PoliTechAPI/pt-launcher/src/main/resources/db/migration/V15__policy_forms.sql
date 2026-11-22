-- Глобальный каталог LK policy-entry pages (tid=1).
-- Итог бывших V15 + V16 + V17: без pt_lob_policy_forms, формы только у системного tenant.

CREATE TABLE pt_policy_forms (
    id            BIGINT PRIMARY KEY DEFAULT nextval('pt_seq'),
    tid           BIGINT       NOT NULL REFERENCES acc_tenants (id),
    page_id       VARCHAR(80)  NOT NULL,
    title         VARCHAR(250) NOT NULL,
    io_type       VARCHAR(30),
    record_status VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE' REFERENCES ref_record_statuses (code),
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP             DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX pt_policy_forms_tid_page_uk
    ON pt_policy_forms (tid, page_id)
    WHERE record_status = 'ACTIVE';

INSERT INTO pt_policy_forms (tid, page_id, title, io_type, record_status)
VALUES
    (1, 'ns-policy', 'Несчастный случай', 'PERSON', 'ACTIVE'),
    (1, 'policy_gad001', 'Страхование техники', 'DEVICE', 'ACTIVE');
