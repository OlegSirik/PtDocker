package ru.pt.process.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.errors.ValidationError;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ValidatorRule;
import ru.pt.api.format.VarFormatValidator;
import ru.pt.api.service.process.ValidatorService;
import ru.pt.domain.model.VariableContext;
import ru.pt.domain.process.document.ValidatorType;
import ru.pt.process.utils.ValidatorImpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// TODO разбить на классы
@Component
public class ValidatorServiceImpl implements ValidatorService {

    private static final Logger logger = LoggerFactory.getLogger(ValidatorServiceImpl.class);

    public ValidatorServiceImpl() {}

    @Override
    public List<ValidationError> validate(ValidatorType validatorType, ProductVersionModel productVersionModel, VariableContext varCtx) {
        logger.debug("Starting validation for type: {}", validatorType);
        
        var result = new ArrayList<ValidationError>();
        List<ValidatorRule> validatorRules = List.of();
        if (ValidatorType.QUOTE.equals(validatorType)) {
            validatorRules = productVersionModel.getQuoteValidator();
            if (validatorRules != null) {
                logger.debug("Using quote validators, count: {}", validatorRules.size());
            } else {
                logger.debug("Quote validators list is null");
            }
        } else if (ValidatorType.SAVE.equals(validatorType)) {
            validatorRules = productVersionModel.getSaveValidator();
            if (validatorRules != null) {
                logger.debug("Using save validators, count: {}", validatorRules.size());
            } else {
                logger.debug("Save validators list is null");
            }
        }
        
        if (validatorRules == null || validatorRules.isEmpty()) {
            logger.debug("No validation rules found for type: {}", validatorType);
            return result;
        }

        // sort validatorRules by lineNr
        validatorRules.sort(
                Comparator.comparingInt(v -> v.getLineNr() != null ? v.getLineNr() : 0)
        );

        logger.info("Processing {} validation rules for type: {}", validatorRules.size(), validatorType);
        
        boolean isValidAnd = true;
        int ruleIndex = 0;

        for (ValidatorRule validatorRule : validatorRules) {
            ruleIndex++;
            String ruleKey = String.format("%s[%d]", validatorRule.getKeyLeft(), ruleIndex);
            
            logger.debug("Validating rule {}: keyLeft={}, ruleType={}, keyRight={}, valueRight={}, lineNr={}", 
                    ruleIndex, 
                    validatorRule.getKeyLeft(),
                    validatorRule.getRuleType(),
                    validatorRule.getKeyRight(),"",
                    //validatorRule.getValueRight(),
                    validatorRule.getLineNr());

            boolean isValid = false;
            try {
                isValid = ValidatorImpl.validate(varCtx, validatorRule);
                logger.debug("Rule {} validation result: {}", ruleKey, isValid ? "PASSED" : "FAILED");
            } catch (Exception e) {
                logger.error("Error validating rule {}: {}", ruleKey, validatorRule.getKeyLeft(), e);
                isValid = false;
            }

            String errorText = validatorRule.getErrorText();
            if ("AND".equals(errorText)) {
                isValidAnd = isValidAnd && isValid;
                logger.debug("AND condition at rule {}: current AND result={}, rule result={}, combined={}", 
                        ruleIndex, isValidAnd, isValid, isValidAnd);
            } else {
                if (isValidAnd) {
                    if (!isValid) {
                        String field = validatorRule.getKeyLeft();
                        String message = resolveErrorMessage(validatorRule);
                        String errorMessage = String.format("%s %s %s",
                                field,
                                validatorRule.getKeyRight() != null ? validatorRule.getKeyRight() : "",
                                validatorRule.getRuleType());

                        ValidationError error = new ValidationError(
                                errorMessage,
                                message,
                                field
                        );
                        result.add(error);
                        
                        logger.warn("Validation failed for rule {}: {} - {}", 
                                ruleIndex, 
                                field,
                                message);
                    } else {
                        logger.debug("Validation passed for rule {}: {}", ruleIndex, validatorRule.getKeyLeft());
                    }
                } else {
                    logger.debug("Skipping rule {} due to failed AND condition", ruleIndex);
                }
                isValidAnd = true;
            }
        }

        if (result.isEmpty()) {
            logger.info("All {} validation rules passed for type: {}", validatorRules.size(), validatorType);
        } else {
            logger.warn("Validation completed with {} errors out of {} rules for type: {}", 
                    result.size(), validatorRules.size(), validatorType);
        }

        return result;
    }

    @Override
    public List<ValidationError> validateFormats(ProductVersionModel productVersionModel, VariableContext varCtx) {
        List<ValidationError> result = new ArrayList<>();
        if (productVersionModel == null || productVersionModel.getVars() == null || varCtx == null) {
            return result;
        }
        for (PvVar var : productVersionModel.getVars()) {
            if (var == null || var.getIsDeleted()) {
                continue;
            }
            String format = var.getFormat();
            if (format == null || format.isBlank()) {
                continue;
            }
            String code = var.getVarCode();
            if (code == null || code.isBlank()) {
                continue;
            }
            Object raw = varCtx.get(code);
            if (raw == null) {
                continue;
            }
            if (raw instanceof List<?> list) {
                boolean invalid = false;
                for (Object item : list) {
                    String value = item == null ? "" : item.toString();
                    if (VarFormatValidator.isEmpty(value)) {
                        continue;
                    }
                    if (!VarFormatValidator.isValid(format, value)) {
                        invalid = true;
                        break;
                    }
                }
                if (invalid) {
                    result.add(new ValidationError(
                            code + " FORMAT",
                            "Значение поля " + code + " не соответствует формату " + format.trim(),
                            code));
                    logger.warn("Format validation failed for {}: format={}", code, format);
                }
                continue;
            }
            String value = raw.toString();
            if (VarFormatValidator.isEmpty(value)) {
                continue;
            }
            if (!VarFormatValidator.isValid(format, value)) {
                result.add(new ValidationError(
                        code + " FORMAT",
                        "Значение поля " + code + " не соответствует формату " + format.trim(),
                        code));
                logger.warn("Format validation failed for {}: format={}", code, format);
            }
        }
        return result;
    }

    /**
     * Prefer stored errorText; if it was generated with a null display name
     * ("Поле null должно быть..."), fall back to keyLeft (attribute code).
     */
    private static String resolveErrorMessage(ValidatorRule rule) {
        String field = rule.getKeyLeft();
        String errorText = rule.getErrorText();
        if (errorText == null || errorText.isBlank() || errorText.contains(" null ")) {
            if ("NOT_NULL".equals(rule.getRuleType())) {
                return "Поле " + field + " должно быть заполнено";
            }
            if ("IN_LIST".equals(rule.getRuleType())) {
                return "Допустимые значения для поля " + field
                        + (rule.getValueRight() != null ? " - " + rule.getValueRight() : "");
            }
            return field != null ? field : "validation failed";
        }
        return errorText;
    }

}
