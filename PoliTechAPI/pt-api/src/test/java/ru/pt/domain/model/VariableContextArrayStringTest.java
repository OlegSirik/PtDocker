package ru.pt.domain.model;

import org.junit.jupiter.api.Test;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.VarDataType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VariableContextArrayStringTest {

    @Test
    void storesArrayAndPrintsCommaSeparated() {
        VariableContextImpl ctx = VariableContextImpl.builder()
                .json("{\"sports\":[\"SKI\",\"DIVE\"]}")
                .pvVars(List.of(var("sports", "$.sports")))
                .build();

        assertEquals(List.of("SKI", "DIVE"), ctx.get("sports"));
        assertEquals("SKI, DIVE", ctx.getString("sports"));
    }

    @Test
    void rejectsPlainString() {
        VariableContextImpl ctx = VariableContextImpl.builder()
                .json("{\"sports\":\"SKI, DIVE\"}")
                .pvVars(List.of(var("sports", "$.sports")))
                .build();

        assertNull(ctx.get("sports"));
    }

    private static PvVar var(String code, String path) {
        PvVar pvVar = new PvVar();
        pvVar.setVarCode(code);
        pvVar.setVarPath(path);
        pvVar.setVarType("IN");
        pvVar.setVarDataType(VarDataType.ARRAY_STRING);
        return pvVar;
    }
}
