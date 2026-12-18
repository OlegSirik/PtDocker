package ru.pt.process.service;

import org.springframework.stereotype.Component;

import ru.pt.api.dto.policy.Cover;
import ru.pt.api.dto.policy.InsuredObject;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvCover;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.product.PvVar;
import ru.pt.domain.model.VariableContext;

import java.math.BigDecimal;
import java.util.function.Function;

@Component
public class PostProcessService {

    public void setCovers(InsuredObject insuredObject, VariableContext ctx, ProductVersionModel product) {
        if (insuredObject == null || insuredObject.getCoverages() == null) {
            return;
        }
        for (Cover cover : insuredObject.getCoverages()) {
            if (cover == null || cover.getCoverageCode() == null) {
                continue;
            }
            String coverCode = cover.getCoverageCode();
            PvCover pvCover = findPackageCover(product, insuredObject.getPackageCode(), coverCode);

            if (copiesAmount(coverCode, pvCover == null ? null : pvCover.getSumInsuredMode())) {
                cover.setSumInsured(coverDecimal(ctx, coverCode, PvVar::varSumInsured));
            } else {
                cover.setSumInsured(null);
            }

            if (copiesAmount(coverCode, pvCover == null ? null : pvCover.getPremiumMode())) {
                cover.setPremium(coverDecimal(ctx, coverCode, PvVar::varPremium));
            } else {
                cover.setPremium(null);
            }

            if (keepsDeductible(pvCover == null ? null : pvCover.getDeductibleMode())) {
                cover.setDeductibleId(coverDeductibleNr(ctx, coverCode));
            } else {
                cover.setDeductibleId(null);
                cover.setDeductibleText(null);
            }
        }
    }

    static PvCover findPackageCover(ProductVersionModel product, String packageCode, String coverCode) {
        if (product == null || product.getPackages() == null || packageCode == null || coverCode == null) {
            return null;
        }
        for (PvPackage pvPackage : product.getPackages()) {
            if (pvPackage == null || !packageCode.equals(pvPackage.getCode()) || pvPackage.getCovers() == null) {
                continue;
            }
            for (PvCover pvCover : pvPackage.getCovers()) {
                if (pvCover != null && coverCode.equals(pvCover.getCode())) {
                    return pvCover;
                }
            }
        }
        return null;
    }

    static boolean isCalculated(String mode) {
        return "CALCULATED".equals(normalizeMode(mode));
    }

    /** RATING_COVER получает сумму и премию при любом режиме. */
    static boolean copiesAmount(String coverCode, String mode) {
        return Cover.RATING_COVER.equals(coverCode) || isCalculated(mode);
    }

    static boolean keepsDeductible(String mode) {
        String normalized = normalizeMode(mode);
        return "OPTIONAL".equals(normalized) || "MANDATORY".equals(normalized);
    }

    static String normalizeMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return "NONE";
        }
        return mode.trim().toUpperCase();
    }

    private static BigDecimal coverDecimal(
            VariableContext ctx,
            String coverCode,
            Function<String, PvVar> varFactory) {
        if (coverCode == null) {
            return null;
        }
        return ctx.getDecimal(varFactory.apply(coverCode).getVarCode());
    }

    private static Long coverDeductibleNr(VariableContext ctx, String coverCode) {
        if (coverCode == null) {
            return null;
        }
        String deductibleNr = ctx.getString(PvVar.varDeductibleNr(coverCode).getVarCode());
        if (deductibleNr == null || deductibleNr.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(deductibleNr.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
