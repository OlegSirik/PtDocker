package ru.pt.product.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.pt.api.dto.exception.ConflictException;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AccountService;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.numbers.NumberGeneratorService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.PolicyFormService;
import ru.pt.api.service.product.ProductServiceCRUD;
import ru.pt.api.service.rules.RuleManagementService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.auth.service.AccountDataService;
import ru.pt.product.entity.ProductEntity;
import ru.pt.product.entity.ProductVersionEntity;
import ru.pt.product.repository.AttributeDefRepository;
import ru.pt.product.repository.InsuranceCompanyRepository;
import ru.pt.product.repository.ProductRepository;
import ru.pt.product.repository.ProductVersionRepository;
import ru.pt.product.utils.ProductMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductRematerializeAndLockTest {

    @Mock ProductRepository productRepository;
    @Mock ProductMapper productMapper;
    @Mock LobService lobService;
    @Mock ProductVersionRepository productVersionRepository;
    @Mock NumberGeneratorService numberGeneratorService;
    @Mock SecurityContextHelper securityContextHelper;
    @Mock AuthorizationService authService;
    @Mock CalculatorService calculatorService;
    @Mock ProductServiceCRUD productServiceCRUD;
    @Mock InsuranceCompanyRepository insuranceCompanyRepository;
    @Mock AttributeDefRepository attributeDefRepository;
    @Mock SchemaService schemaService;
    @Mock AccountDataService accountDataService;
    @Mock AccountService accountService;
    @Mock RuleManagementService ruleManagementService;
    @Mock ProductDocumentationGenerator productDocumentationGenerator;
    @Mock PolicyFormService policyFormService;
    @Mock ProductDevVarsAssembler productDevVarsAssembler;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() {
        productService = new ProductServiceImpl(
                productRepository,
                productMapper,
                lobService,
                objectMapper,
                productVersionRepository,
                numberGeneratorService,
                securityContextHelper,
                authService,
                calculatorService,
                productServiceCRUD,
                insuranceCompanyRepository,
                attributeDefRepository,
                schemaService,
                accountDataService,
                accountService,
                ruleManagementService,
                productDocumentationGenerator,
                policyFormService,
                productDevVarsAssembler);
    }

    @Test
    void rematerializePushesLobVarsToDevAndKeepsOverlay() throws Exception {
        Long tid = 1L;
        String lobCode = "TRAVEL";

        LobVar lobA = lob("A", false, "lobA");
        LobVar lobNew = lob("NEW", true, "");
        LobModel lob = new LobModel();
        lob.setMpCode(lobCode);
        lob.setMpVars(List.of(lobA, lobNew));
        when(lobService.getByCode(tid, lobCode)).thenReturn(lob);

        ProductEntity devProduct = new ProductEntity();
        devProduct.setId(10L);
        devProduct.setLob(lobCode);
        devProduct.setDevVersionNo(2L);
        when(productRepository.findActiveByTidAndLobWithDevVersion(tid, lobCode))
                .thenReturn(List.of(devProduct));

        ProductVersionModel current = new ProductVersionModel();
        current.setCode("P1");
        current.setLob(lobCode);
        current.setVersionNo(2L);
        current.setVersionStatus("DEV");
        PvVar overlay = new PvVar("A", "A", "p.A", "ATTRIBUTE", VarDataType.STRING);
        overlay.setIsDeleted(true);
        overlay.setVarValue("kept");
        overlay.setIsTarifFactor(true);
        current.setVars(List.of(overlay, pv("GONE", false, "x")));

        ProductVersionEntity pv = new ProductVersionEntity();
        pv.setId(100L);
        pv.setTid(tid);
        pv.setProductId(10L);
        pv.setVersionNo(2L);
        pv.setLockVersion(3L);
        pv.setProduct(objectMapper.writeValueAsString(current));
        when(productVersionRepository.findByProductIdAndVersionNo(tid, 10L, 2L))
                .thenReturn(Optional.of(pv));
        when(productVersionRepository.save(any(ProductVersionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        productService.rematerializeDevProductsForLob(tid, lobCode);

        ArgumentCaptor<ProductVersionEntity> captor = ArgumentCaptor.forClass(ProductVersionEntity.class);
        verify(productVersionRepository).save(captor.capture());
        ProductVersionModel saved = objectMapper.readValue(captor.getValue().getProduct(), ProductVersionModel.class);
        Map<String, PvVar> byCode = saved.getVars().stream()
                .collect(Collectors.toMap(PvVar::getVarCode, Function.identity()));

        assertEquals(2, saved.getVars().size());
        assertTrue(byCode.get("A").getIsDeleted());
        assertEquals("kept", byCode.get("A").getVarValue());
        assertTrue(byCode.get("A").getIsTarifFactor());
        assertTrue(byCode.get("NEW").getIsDeleted());
        assertFalse(byCode.get("NEW").getIsTarifFactor());
        assertFalse(byCode.containsKey("GONE"));
    }

    @Test
    void rematerializeDoesNotTouchProdOnlyProducts() {
        Long tid = 1L;
        String lobCode = "TRAVEL";
        LobModel lob = new LobModel();
        lob.setMpCode(lobCode);
        lob.setMpVars(List.of(lob("A", false, "")));
        when(lobService.getByCode(tid, lobCode)).thenReturn(lob);
        when(productRepository.findActiveByTidAndLobWithDevVersion(tid, lobCode)).thenReturn(List.of());

        productService.rematerializeDevProductsForLob(tid, lobCode);

        verify(productVersionRepository, never())
                .findByProductIdAndVersionNo(anyLong(), anyLong(), anyLong());
        verify(productVersionRepository, never()).save(any());
    }

    @Test
    void updateVersionThrowsConflictOnLockMismatch() {
        when(securityContextHelper.getAuthenticatedUser())
                .thenReturn(Optional.of(org.mockito.Mockito.mock(AuthenticatedUser.class)));

        Long tid = 1L;
        Long productId = 5L;
        Long versionNo = 1L;

        ProductEntity product = new ProductEntity();
        product.setId(productId);
        product.setDevVersionNo(versionNo);
        when(productRepository.findById(tid, productId)).thenReturn(Optional.of(product));

        ProductVersionEntity pv = new ProductVersionEntity();
        pv.setLockVersion(7L);
        when(productVersionRepository.findByProductIdAndVersionNo(tid, productId, versionNo))
                .thenReturn(Optional.of(pv));

        ProductVersionModel incoming = new ProductVersionModel();
        incoming.setLockVersion(6L);
        incoming.setCode("P");
        incoming.setName("P");

        assertThrows(ConflictException.class,
                () -> productService.updateVersion(tid, productId, versionNo, incoming));
    }

    private static LobVar lob(String code, boolean deleted, String value) {
        LobVar v = new LobVar(code, code, "path." + code, "ATTRIBUTE", VarDataType.STRING);
        v.setIsDeleted(deleted);
        v.setVarValue(value);
        return v;
    }

    private static PvVar pv(String code, boolean deleted, String value) {
        PvVar v = new PvVar(code, code, "path." + code, "ATTRIBUTE", VarDataType.STRING);
        v.setIsDeleted(deleted);
        v.setVarValue(value);
        return v;
    }
}
