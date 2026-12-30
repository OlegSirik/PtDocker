package ru.pt.process.utils;

import org.junit.jupiter.api.Test;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ValidatorRule;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.domain.model.VariableContextImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidatorArrayStringTest {

    @Test
    void acceptsArrayWhoseItemsAreInList() {
        assertTrue(ValidatorImpl.validate(context("[\"SKI\",\"DIVE\"]"), rule("IN_LIST", "SKI, DIVE, RUN")));
    }

    @Test
    void rejectsUnknownCode() {
        assertFalse(ValidatorImpl.validate(context("[\"SKI\",\"SURF\"]"), rule("IN_LIST", "SKI, DIVE")));
    }

    @Test
    void rejectsPlainString() {
        assertFalse(ValidatorImpl.validate(context("\"SKI\""), rule("IN_LIST", "SKI, DIVE")));
    }

    @Test
    void emptyArrayPassesInListAndFailsNotNull() {
        assertTrue(ValidatorImpl.validate(context("[]"), rule("IN_LIST", "SKI, DIVE")));
        assertFalse(ValidatorImpl.validate(context("[]"), rule("NOT_NULL", null)));
    }

    private static VariableContextImpl context(String sportsJson) {
        PvVar var = new PvVar();
        var.setVarCode("sports");
        var.setVarPath("$.sports");
        var.setVarType("IN");
        var.setVarDataType(VarDataType.ARRAY_STRING);
        return VariableContextImpl.builder()
                .json("{\"sports\":" + sportsJson + "}")
                .pvVars(List.of(var))
                .build();
    }

    private static ValidatorRule rule(String type, String allowed) {
        ValidatorRule rule = new ValidatorRule();
        rule.setKeyLeft("sports");
        rule.setRuleType(type);
        rule.setKeyRightCustomValue(true);
        rule.setValueRight(allowed);
        return rule;
    }
}
