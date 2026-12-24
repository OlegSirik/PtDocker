package ru.pt.product.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.product.entity.LobEntity;
import ru.pt.product.repository.LobRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductDevVarsAssemblerTest {

    @Mock LobRepository lobRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ProductDevVarsAssembler assembler;

    @BeforeEach
    void setUp() {
        assembler = new ProductDevVarsAssembler(lobRepository, objectMapper);
    }

    @Test
    void devMergesLobWithProductOverlayAndKeepsTextFromLob() throws Exception {
        Long tid = 10L;
        LobVar attribute = lob("A", "ATTRIBUTE", "lobA");
        LobVar text = lob("T", "TEXT", "lobText");
        LobVar added = lob("NEW", "ATTRIBUTE", "");
        LobModel lob = new LobModel();
        lob.setMpCode("TRAVEL");
        lob.setMpVars(List.of(attribute, text, added));

        LobEntity entity = new LobEntity();
        entity.setCode("TRAVEL");
        entity.setLob(objectMapper.writeValueAsString(lob));
        when(lobRepository.findByCode(tid, "TRAVEL")).thenReturn(Optional.of(entity));

        PvVar overlayA = pv("A", true, "productA", true);
        PvVar overlayT = pv("T", false, "staleText", false);
        overlayT.setVarType("TEXT");
        PvVar orphan = pv("GONE", false, "x", false);

        ProductVersionModel model = new ProductVersionModel();
        model.setCode("P1");
        model.setLob("TRAVEL");
        model.setVersionStatus("DEV");
        model.setVars(List.of(overlayA, overlayT, orphan));

        assembler.applyIfDev(tid, model);

        Map<String, PvVar> byCode = model.getVars().stream()
                .collect(Collectors.toMap(PvVar::getVarCode, Function.identity()));
        assertEquals(3, model.getVars().size());
        assertTrue(byCode.get("A").getIsDeleted());
        assertEquals("productA", byCode.get("A").getVarValue());
        assertTrue(byCode.get("A").getIsTarifFactor());
        assertEquals("lobText", byCode.get("T").getVarValue());
        assertTrue(byCode.containsKey("NEW"));
        assertFalse(byCode.containsKey("GONE"));
    }

    @Test
    void prodReturnsStoredVarsAndDoesNotReadLob() {
        ProductVersionModel model = new ProductVersionModel();
        model.setCode("P1");
        model.setLob("TRAVEL");
        model.setVersionStatus("PROD");
        PvVar stored = pv("A", false, "prodValue", true);
        model.setVars(List.of(stored));

        assembler.applyIfDev(10L, model);

        verify(lobRepository, never()).findByCode(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertEquals(1, model.getVars().size());
        assertEquals("prodValue", model.getVars().get(0).getVarValue());
        assertTrue(model.getVars().get(0).getIsTarifFactor());
    }

    private static LobVar lob(String code, String type, String value) {
        LobVar v = new LobVar(code, code, "path." + code, type, VarDataType.STRING);
        v.setIsDeleted(false);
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
