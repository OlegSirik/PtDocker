package ru.pt.api.dto.schema;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SchemaTreeDto(
    Long id,
    Long parent_id,
    Integer order_nr,
    String code,
    String name,
    String varType,
    String varDataType,
    String varList,
    @JsonProperty("isSystem") boolean isSystem,
    String varPath,
    String varValue,
    /** ENABLED / DISABLED */
    String defaultState
) {}
