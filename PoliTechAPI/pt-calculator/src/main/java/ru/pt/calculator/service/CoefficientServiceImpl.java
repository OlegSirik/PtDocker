package ru.pt.calculator.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.calculator.CoefficientColumn;
import ru.pt.api.dto.calculator.CoefficientDataRow;
import ru.pt.api.dto.calculator.TariffArrayStringRules;
import ru.pt.api.service.calculator.CoefficientService;
import ru.pt.calculator.entity.CoefficientDataEntity;
import ru.pt.calculator.repository.CoefficientDataRepository;
import ru.pt.domain.model.VariableContext;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.api.dto.exception.BadRequestException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class CoefficientServiceImpl implements CoefficientService {

    private static final Logger logger = LoggerFactory.getLogger(CoefficientServiceImpl.class);

    private final CoefficientDataRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final SecurityContextHelper securityContextHelper;

    public CoefficientServiceImpl(CoefficientDataRepository repository, JdbcTemplate jdbcTemplate, SecurityContextHelper securityContextHelper) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
        this.securityContextHelper = securityContextHelper;
        }

    protected AuthenticatedUser getCurrentUser() {
        return securityContextHelper.getAuthenticatedUser()
                .orElseThrow(() -> new BadRequestException("Unable to get current user from context"));
    }

    protected Long getCurrentTenantId() {
        return getCurrentUser().getTenantId();
    }

    @Transactional
    public CoefficientDataEntity insert(Long calculatorId, String code, CoefficientDataRow row) {
        logger.debug("Inserting coefficient data: calculatorId={}, code={}", calculatorId, code);
        CoefficientDataEntity entity = new CoefficientDataEntity();
        entity.setCalculatorId(calculatorId);
        entity.setCoefficientCode(code);
        entity.setTId(getCurrentTenantId());
        mapFromRow(entity, row);
        CoefficientDataEntity saved = repository.save(entity);
        logger.info("Coefficient data inserted: id={}", saved.getId());
        return saved;
    }

    @Transactional
    public CoefficientDataEntity update(Long id, CoefficientDataRow row) {
        logger.debug("Updating coefficient data: id={}", id);
        CoefficientDataEntity entity = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Coefficient row not found: " + id));
        mapFromRow(entity, row);
        CoefficientDataEntity updated = repository.save(entity);
        logger.info("Coefficient data updated: id={}", id);
        return updated;
    }

    @Transactional
    public void delete(Long id) {
        logger.info("Deleting coefficient data: id={}", id);
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    @Override
    public List<CoefficientDataRow> getTable(Long calculatorId, String code) {
        logger.debug("Getting coefficient table: calculatorId={}, code={}", calculatorId, code);
        List<CoefficientDataEntity> rows = repository.findAllByCalcAndCode(getCurrentTenantId(), calculatorId, code);
        List<CoefficientDataRow> data = new ArrayList<>();
        for (CoefficientDataEntity e : rows) {
            data.add(mapToRow(e));
        }
        logger.trace("Retrieved {} coefficient rows", rows.size());
        return data;
    }

    @Transactional
    @Override
    public List<CoefficientDataRow> replaceTable(Long calculatorId, String code, List<CoefficientDataRow> tableJson) {
        logger.info("Replacing coefficient table: calculatorId={}, code={}, rows={}", calculatorId, code, tableJson.size());
        repository.deleteAllByCalcAndCode(getCurrentTenantId(), calculatorId, code);
        logger.debug("Deleted existing coefficient data");
        
        for (CoefficientDataRow row : tableJson) {
            insert(calculatorId, code, row);
        }
        logger.info("Inserted {} new coefficient rows", tableJson.size());
        return getTable(calculatorId, code);
    }

    /**
     * Generates SQL query string for coefficient lookup using variable names instead of values.
     * This method creates a template SQL that shows which variables are used in the conditions.
     *
     * @param calculatorId Calculator ID
     * @param coefficientCode Coefficient code
     * @param columns List of coefficient columns defining conditions
     * @return SQL query string with variable names, or null if parameters are invalid
     */
    public String getSQL(Long calculatorId,
                         String coefficientCode,
                         List<CoefficientColumn> columns,
                         String resultAggregate) {
        logger.debug("Generating SQL: calculatorId={}, coefficientCode={}", calculatorId, coefficientCode);
        
        if (calculatorId == null || coefficientCode == null || columns == null) {
            logger.warn("Invalid parameters: calculatorId={}, coefficientCode={}, columns={}", 
                    calculatorId, coefficientCode, columns != null ? "present" : "null");
            return null;
        }

        String sqlS = buildLookupSql(calculatorId, coefficientCode, columns, null, true, resultAggregate);
        if (sqlS == null) {
            return null;
        }

        logger.trace("Generated SQL query: {}", sqlS);
        return sqlS;
    }

    @Transactional(readOnly = true)
    @Override
    public String getCoefficientValue(Long calculatorId,
                                      String coefficientCode,
                                      VariableContext values,
                                      List<CoefficientColumn> columns,
                                      String resultAggregate) {
        logger.debug("Getting coefficient value: calculatorId={}, coefficientCode={}", calculatorId, coefficientCode);
        
        if (calculatorId == null || coefficientCode == null || columns == null) {
            logger.warn("Invalid parameters: calculatorId={}, coefficientCode={}, columns={}", 
                    calculatorId, coefficientCode, columns != null ? "present" : "null");
            return null;
        }

        String sqlS = buildLookupSql(calculatorId, coefficientCode, columns, values, false, resultAggregate);
        if (sqlS == null) {
            return null;
        }

        logger.trace("Executing coefficient query: {}", sqlS);

        try {
            Double result = jdbcTemplate.query(sqlS, rs -> {
                if (!rs.next()) {
                    return null;
                }
                double value = rs.getDouble(1);
                return rs.wasNull() ? null : value;
            });
            logger.debug("Coefficient value retrieved: {}={}", coefficientCode, result);
            return result == null ? null : String.valueOf(result);
        } catch (Exception e) {
            logger.error("Failed to query coefficient: {}", e.getMessage(), e);
            return null;
        }
    }

    @Transactional
    @Override
    public int copyCoefficient(Long calculatorIdFrom, Long calculatorIdTo, String coefficientCode) {
        logger.info("Copying coefficient: from={}, to={}, code={}", calculatorIdFrom, calculatorIdTo, coefficientCode);

        if (calculatorIdFrom == null || calculatorIdTo == null || coefficientCode == null) {
            throw new IllegalArgumentException("calculatorIdFrom, calculatorIdTo and coefficientCode are required");
        }

        Long tid = getCurrentTenantId();
        String sql = """
            insert into coefficient_data
                (tid, calculator_id, coefficient_code,
                 col0, col1, col2, col3, col4, col5, col6, col7, col8, col9, col10,
                 result_value)
            select
                ?, ?, ?,
                col0, col1, col2, col3, col4, col5, col6, col7, col8, col9, col10,
                result_value
            from coefficient_data
            where tid = ? and calculator_id = ? and coefficient_code = ?
            """;

        int inserted = jdbcTemplate.update(
            sql,
            tid,
            calculatorIdTo,
            coefficientCode,
            tid,
            calculatorIdFrom,
            coefficientCode
        );

        logger.info("Copied {} coefficient rows for code {}", inserted, coefficientCode);
        return inserted;
    }

    /**
     * Собирает SQL поиска коэффициента.
     * Номера колонок должны быть уникальны, условия соединяются через {@code AND}.
     * Без колонки {@code ARRAY_STRING} поиск берёт одну строку {@code limit 1}.
     * Колонка {@code ARRAY_STRING} сравнивается через {@code IN}, результат сворачивается {@code resultAggregate}.
     *
     * @param template {@code true} — вместо значений подставляются имена переменных {@code :varCode}
     */
    private String buildLookupSql(Long calculatorId,
                                  String coefficientCode,
                                  List<CoefficientColumn> columns,
                                  VariableContext values,
                                  boolean template,
                                  String resultAggregate) {
        boolean arrayColumn = columns.stream()
                .anyMatch(col -> col != null && TariffArrayStringRules.isArrayString(col.getVarDataType()));
        String arrayAggregate = null;
        if (arrayColumn) {
            arrayAggregate = TariffArrayStringRules.normalizeAggregate(resultAggregate);
            if (arrayAggregate == null) {
                logger.warn("ARRAY_STRING coefficient {} requires SUM, MAX, MIN or AVG", coefficientCode);
                return null;
            }
        }
        StringBuilder sql = new StringBuilder(arrayColumn
                ? "select " + arrayAggregate + "(result_value) from coefficient_data where calculator_id = "
                : "select result_value from coefficient_data where calculator_id = ");
        sql.append(calculatorId.toString());
        sql.append(" and coefficient_code = ");
        sql.append("'").append(coefficientCode).append("'");

        Map<Integer, ColumnCondition> byColumn = new LinkedHashMap<>();
        for (CoefficientColumn col : columns) {
            if (col == null) {
                continue;
            }
            ColumnCondition condition = toCondition(col, coefficientCode, values, template);
            if (condition == null) {
                return null;
            }
            if (byColumn.putIfAbsent(col.getNr(), condition) != null) {
                logger.warn("Duplicate column nr {} for coefficient {}", col.getNr(), coefficientCode);
                return null;
            }
        }

        StringBuilder orderBy = new StringBuilder();
        for (ColumnCondition condition : byColumn.values()) {
            sql.append(" AND ").append(condition.predicate);

            if (!arrayColumn && condition.sortOrder != null) {
                if (orderBy.length() == 0) {
                    orderBy.append(" order by ");
                } else {
                    orderBy.append(", ");
                }
                orderBy.append(condition.orderExpression).append(" ").append(condition.sortOrder);
            }
        }

        if (arrayColumn) {
            return sql.toString();
        }
        if (orderBy.length() > 0) {
            sql.append(orderBy);
        }
        sql.append(" limit 1");
        return sql.toString();
    }

    private ColumnCondition toCondition(CoefficientColumn col,
                                        String coefficientCode,
                                        VariableContext values,
                                        boolean template) {
        String varCode = col.getVarCode();
        if (col.getNr() == null) {
            return null;
        }
        String nr = (col.getNr() - 1) + "";
        String op = col.getConditionOperator();
        String varDataType = col.getVarDataType();

        if (varCode == null || op == null) {
            return null;
        }
        if (!nr.matches("1?0|[0-9]")) {
            return null;
        }

        if (TariffArrayStringRules.isArrayString(varDataType)) {
            return toArrayStringCondition(nr, varCode, op, coefficientCode, values, template, col.getSortOrder());
        }

        String operator = normalizeOperator(op);
        if (operator == null) {
            return null;
        }

        boolean number = varDataType != null && varDataType.equals("NUMBER");
        String orderExpression = number
                ? "to_number(col" + nr + ",'9999999999.99')"
                : "col" + nr;

        String rightSide;
        if (template) {
            rightSide = number ? ":" + varCode : " :" + varCode;
        } else {
            Object rawValue = values != null ? values.get(varCode) : null;
            if (rawValue == null) {
                logger.warn("Variable {} not set in context for coefficient {}", varCode, coefficientCode);
                return null;
            }
            String varValue = rawValue.toString();
            if (varValue.isBlank()) {
                return null;
            }
            rightSide = number ? varValue : "'" + varValue + "'";
        }

        String predicate = number
                ? orderExpression + " " + operator + rightSide
                : "col" + nr + " " + operator + rightSide;

        return new ColumnCondition(predicate, orderExpression, normalizeOrder(col.getSortOrder()), isStringOrNumber(varDataType));
    }

    private ColumnCondition toArrayStringCondition(String nr,
                                                   String varCode,
                                                   String op,
                                                   String coefficientCode,
                                                   VariableContext values,
                                                   boolean template,
                                                   String sortOrder) {
        if (op == null || !"IN".equals(op.trim().toUpperCase())) {
            logger.warn("ARRAY_STRING column {} accepts only IN", varCode);
            return null;
        }
        String orderExpression = "col" + nr;
        if (template) {
            return new ColumnCondition("col" + nr + " IN :" + varCode, orderExpression, normalizeOrder(sortOrder), false);
        }
        Object rawValue = values != null ? values.get(varCode) : null;
        if (!(rawValue instanceof List<?> list) || list.isEmpty()) {
            logger.warn("ARRAY_STRING variable {} is empty or not an array for coefficient {}", varCode, coefficientCode);
            return null;
        }
        StringBuilder inList = new StringBuilder();
        for (Object item : list) {
            if (!(item instanceof String text) || text.isBlank()) {
                logger.warn("ARRAY_STRING variable {} contains a non-string value for coefficient {}", varCode, coefficientCode);
                return null;
            }
            if (inList.length() > 0) {
                inList.append(", ");
            }
            inList.append("'").append(text.replace("'", "''")).append("'");
        }
        return new ColumnCondition(
                "col" + nr + " IN (" + inList + ")",
                orderExpression,
                normalizeOrder(sortOrder),
                false);
    }

    private static boolean isStringOrNumber(String varDataType) {
        if (varDataType == null || varDataType.isBlank()) {
            return true;
        }
        String type = varDataType.trim().toUpperCase();
        return "STRING".equals(type) || "NUMBER".equals(type);
    }

    private static final class ColumnCondition {
        private final String predicate;
        private final String orderExpression;
        private final String sortOrder;
        private final boolean stringOrNumber;

        private ColumnCondition(String predicate, String orderExpression, String sortOrder, boolean stringOrNumber) {
            this.predicate = predicate;
            this.orderExpression = orderExpression;
            this.sortOrder = sortOrder;
            this.stringOrNumber = stringOrNumber;
        }

        private boolean stringOrNumber() {
            return stringOrNumber;
        }
    }

    private String normalizeOperator(String op) {
        if (op == null) return null;
        String s = op.trim().toUpperCase();
        return switch (s) {
            case "=", ">", "<", ">=", "<=", "<>" -> s;
            case "LIKE" -> "LIKE";
            default -> null;
        };
    }

    private String normalizeOrder(String order) {
        if (order == null) return null;
        String s = order.trim().toUpperCase();
        return switch (s) {
            case "ASC", "DESC" -> s;
            default -> null;
        };
    }

    private void mapFromRow(CoefficientDataEntity entity, CoefficientDataRow row) {
        List<String> condition = row.getConditionValue() != null ? row.getConditionValue() : List.of();
        entity.setCol0(getConditionValue(condition, 0));
        entity.setCol1(getConditionValue(condition, 1));
        entity.setCol2(getConditionValue(condition, 2));
        entity.setCol3(getConditionValue(condition, 3));
        entity.setCol4(getConditionValue(condition, 4));
        entity.setCol5(getConditionValue(condition, 5));
        entity.setCol6(getConditionValue(condition, 6));
        entity.setCol7(getConditionValue(condition, 7));
        entity.setCol8(getConditionValue(condition, 8));
        entity.setCol9(getConditionValue(condition, 9));
        entity.setCol10(getConditionValue(condition, 10));
        entity.setResultValue(row.getResultValue() == null ? null : row.getResultValue());
    }

    private CoefficientDataRow mapToRow(CoefficientDataEntity entity) {
        CoefficientDataRow row = new CoefficientDataRow();
        row.setId(entity.getId());
        List<String> cond = new ArrayList<>(11);
        cond.add(entity.getCol0());
        cond.add(entity.getCol1());
        cond.add(entity.getCol2());
        cond.add(entity.getCol3());
        cond.add(entity.getCol4());
        cond.add(entity.getCol5());
        cond.add(entity.getCol6());
        cond.add(entity.getCol7());
        cond.add(entity.getCol8());
        cond.add(entity.getCol9());
        cond.add(entity.getCol10());
        row.setConditionValue(cond);
        row.setResultValue(entity.getResultValue() == null ? null : entity.getResultValue());
        return row;
    }

    private String getConditionValue(List<String> condition, int index) {
        if (condition == null || index < 0 || index >= condition.size()) {
            return null;
        }
        return condition.get(index);
    }

}
