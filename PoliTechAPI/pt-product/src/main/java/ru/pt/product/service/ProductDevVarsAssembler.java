package ru.pt.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.exception.InternalServerErrorException;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.product.entity.LobEntity;
import ru.pt.product.repository.LobRepository;

/**
 * DEV: {@code vars = lob.mpVars} плюс продуктовые отличия. TEXT всегда с LOB.
 * PROD: модель не меняется, LOB не читается.
 */
@Component
@RequiredArgsConstructor
public class ProductDevVarsAssembler {

    private final Logger log = LoggerFactory.getLogger(ProductDevVarsAssembler.class);

    private final LobRepository lobRepository;
    private final ObjectMapper objectMapper;

    public void applyIfDev(Long tenantId, ProductVersionModel model) {
        if (model == null || !isDev(model)) {
            return;
        }
        String lobCode = model.getLob();
        if (lobCode == null || lobCode.isBlank()) {
            log.warn("DEV product {} has no lob; keep stored vars", model.getCode());
            return;
        }
        LobEntity entity = lobRepository.findByCode(tenantId, lobCode).orElse(null);
        if (entity == null || entity.getLob() == null || entity.getLob().isBlank()) {
            log.warn("DEV product {} lob {} not found; keep stored vars", model.getCode(), lobCode);
            return;
        }
        LobModel lob;
        try {
            lob = objectMapper.readValue(entity.getLob(), LobModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading LOB JSON for code " + lobCode, e);
        }
        if (lob == null || lob.getMpVars() == null) {
            log.warn("DEV product {} lob {} has empty mpVars; keep stored vars", model.getCode(), lobCode);
            return;
        }
        model.setVars(ProductServiceImpl.mergeLobVarsWithProductOverlay(lob.getMpVars(), model.getVars()));
    }

    static boolean isDev(ProductVersionModel model) {
        return model != null && "DEV".equalsIgnoreCase(model.getVersionStatus());
    }
}
