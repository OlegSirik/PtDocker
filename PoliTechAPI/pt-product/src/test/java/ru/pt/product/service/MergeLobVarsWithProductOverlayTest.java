package ru.pt.product.service;

import org.junit.jupiter.api.Test;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.VarDataType;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MergeLobVarsWithProductOverlayTest {

    @Test
    void preservesOverlayFieldsAndAddsNewLobCodes() {
        LobVar existing = lob("A", "NameA", false, "lobA");
        LobVar added = lob("B", "NameB", true, "");
        LobVar renamedKeep = lob("C", "NameC", false, "lobC");

        PvVar overlayA = pv("A", true, "productA", true);
        overlayA.setIsOptional(false);
        overlayA.setVarList("1,2");
        PvVar orphanOnlyInProduct = pv("ORPHAN", false, "x", false);

        List<PvVar> merged = ProductServiceImpl.mergeLobVarsWithProductOverlay(
                List.of(existing, added, renamedKeep),
                List.of(overlayA, orphanOnlyInProduct));

        Map<String, PvVar> byCode = merged.stream()
                .collect(Collectors.toMap(PvVar::getVarCode, Function.identity()));

        assertEquals(3, merged.size());
        assertFalse(byCode.containsKey("ORPHAN"));

        PvVar a = byCode.get("A");
        assertTrue(a.getIsDeleted());
        assertEquals("productA", a.getVarValue());
        assertTrue(a.getIsTarifFactor());
        assertFalse(a.getIsOptional());
        assertEquals("1,2", a.getVarList());
        assertEquals("NameA", a.getVarName());

        PvVar b = byCode.get("B");
        assertTrue(b.getIsDeleted());
        assertEquals("", b.getVarValue());
        assertFalse(b.getIsTarifFactor());

        PvVar c = byCode.get("C");
        assertFalse(c.getIsDeleted());
        assertEquals("lobC", c.getVarValue());
        assertFalse(c.getIsTarifFactor());
    }

    @Test
    void emptyOverlayUsesLobDefaults() {
        LobVar live = lob("X", "Live", false, "v");
        LobVar deleted = lob("Y", "Del", true, null);

        List<PvVar> merged = ProductServiceImpl.mergeLobVarsWithProductOverlay(
                List.of(live, deleted),
                null);

        assertEquals(2, merged.size());
        assertFalse(merged.get(0).getIsDeleted());
        assertEquals("v", merged.get(0).getVarValue());
        assertTrue(merged.get(1).getIsDeleted());
        assertEquals("", merged.get(1).getVarValue());
        assertFalse(merged.get(0).getIsTarifFactor());
        assertFalse(merged.get(1).getIsTarifFactor());
    }

    @Test
    void textVarValueAlwaysFromLob() {
        LobVar text = lob("T", "Text", false, "new");
        text.setVarType("TEXT");

        PvVar overlay = pv("T", true, "old", true);
        overlay.setIsOptional(false);

        List<PvVar> merged = ProductServiceImpl.mergeLobVarsWithProductOverlay(
                List.of(text),
                List.of(overlay));

        assertEquals(1, merged.size());
        PvVar t = merged.get(0);
        assertEquals("new", t.getVarValue());
        assertTrue(t.getIsDeleted());
        assertTrue(t.getIsTarifFactor());
        assertFalse(t.getIsOptional());
    }

    private static LobVar lob(String code, String name, boolean deleted, String value) {
        LobVar v = new LobVar(code, name, "path." + code, "ATTRIBUTE", VarDataType.STRING);
        v.setIsDeleted(deleted);
        v.setVarValue(value);
        return v;
    }

    private static PvVar pv(String code, boolean deleted, String value, boolean tarif) {
        PvVar v = new PvVar(code, code, "path." + code, "ATTRIBUTE", VarDataType.STRING);
        v.setIsDeleted(deleted);
        v.setVarValue(value);
        v.setIsTarifFactor(tarif);
        return v;
    }
}
