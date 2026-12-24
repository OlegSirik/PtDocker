package ru.pt.product.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Entity for contract model (mt_contract_model)
 */
@Entity
@Table(name = "mt_contract_model")
public class ContractModelEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "mt_seq")
    @SequenceGenerator(name = "mt_seq", sequenceName = "mt_seq", allocationSize = 1)
    private Long id;

    @Column(name = "tid")
    private Long tid;

    @Column(name = "code", length = 50)
    private String code;

    @Column(name = "name", length = 300)
    private String name;

    /** Плоский список атрибутов схемы без числовых id; {@code id}/{@code parent_id} появляются при загрузке. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "schema_json", columnDefinition = "jsonb")
    private String schemaJson;

    public ContractModelEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTid() {
        return tid;
    }

    public void setTid(Long tid) {
        this.tid = tid;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSchemaJson() {
        return schemaJson;
    }

    public void setSchemaJson(String schemaJson) {
        this.schemaJson = schemaJson;
    }
}
