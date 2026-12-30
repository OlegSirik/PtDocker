package ru.pt.calculator.service;

import org.junit.jupiter.api.Test;
import ru.pt.api.dto.calculator.CoefficientColumn;
import ru.pt.domain.model.PvVarDefinition;
import ru.pt.domain.model.VariableContext;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CoefficientServiceImplSqlTest {

    private final CoefficientServiceImpl service = new CoefficientServiceImpl(null, null, null);

    @Test
    void singleConditionPerColumnKeepsAndAndLimit1() {
        String sql = service.getSQL(7L, "Ksport", List.of(
                column(1, "sport", "STRING", "=", "NONE"),
                column(2, "age", "NUMBER", ">=", "ASC")
        ), null);

        assertEquals(
                "select result_value from coefficient_data where calculator_id = 7 and coefficient_code = 'Ksport'"
                        + " AND col0 = :sport"
                        + " AND to_number(col1,'9999999999.99') >=:age"
                        + " order by to_number(col1,'9999999999.99') ASC"
                        + " limit 1",
                sql
        );
    }

    @Test
    void duplicateColumnNumberReturnsNull() {
        assertNull(service.getSQL(7L, "Ksport", List.of(
                column(1, "sport", "STRING", "=", "NONE"),
                column(1, "sport2", "STRING", "=", "NONE")
        ), null));
    }

    @Test
    void valueSqlUsesAndForUniqueColumns() throws Exception {
        Method method = CoefficientServiceImpl.class.getDeclaredMethod(
                "buildLookupSql",
                Long.class,
                String.class,
                List.class,
                VariableContext.class,
                boolean.class,
                String.class
        );
        method.setAccessible(true);

        String sql = (String) method.invoke(
                service,
                7L,
                "Ksport",
                List.of(
                        column(1, "sport", "STRING", "=", "NONE"),
                        column(2, "region", "STRING", "=", "NONE")
                ),
                new MapVariableContext(Map.of("sport", "SKI", "region", "MSK")),
                false,
                null
        );

        assertEquals(
                "select result_value from coefficient_data where calculator_id = 7 and coefficient_code = 'Ksport'"
                        + " AND col0 ='SKI'"
                        + " AND col1 ='MSK'"
                        + " limit 1",
                sql
        );
    }

    @Test
    void unsupportedOperatorReturnsNull() {
        assertNull(service.getSQL(7L, "Ksport", List.of(
                column(1, "sport", "STRING", "IN", "NONE")
        ), null));
    }

    @Test
    void arrayStringUsesInAndAggregate() {
        String sql = service.getSQL(7L, "Ksports", List.of(
                column(1, "sports", "ARRAY_STRING", "IN", "NONE")
        ), "SUM");

        assertEquals(
                "select sum(result_value) from coefficient_data where calculator_id = 7 and coefficient_code = 'Ksports'"
                        + " AND col0 IN :sports",
                sql
        );
    }

    @Test
    void arrayStringWithoutAggregateReturnsNull() {
        assertNull(service.getSQL(7L, "Ksports", List.of(
                column(1, "sports", "ARRAY_STRING", "IN", "NONE")
        ), null));
    }

    @Test
    void arrayStringRejectsOperatorOtherThanIn() {
        assertNull(service.getSQL(7L, "Ksports", List.of(
                column(1, "sports", "ARRAY_STRING", "=", "NONE")
        ), "MAX"));
    }

    @Test
    void arrayStringValueSqlBindsList() throws Exception {
        Method method = CoefficientServiceImpl.class.getDeclaredMethod(
                "buildLookupSql",
                Long.class,
                String.class,
                List.class,
                VariableContext.class,
                boolean.class,
                String.class
        );
        method.setAccessible(true);

        String sql = (String) method.invoke(
                service,
                7L,
                "Ksports",
                List.of(column(1, "sports", "ARRAY_STRING", "IN", "NONE")),
                new MapVariableContext(Map.of("sports", List.of("SKI", "O'NEIL"))),
                false,
                "avg"
        );

        assertEquals(
                "select avg(result_value) from coefficient_data where calculator_id = 7 and coefficient_code = 'Ksports'"
                        + " AND col0 IN ('SKI', 'O''NEIL')",
                sql
        );
    }

    private static CoefficientColumn column(int nr, String varCode, String type, String operator, String sortOrder) {
        CoefficientColumn column = new CoefficientColumn();
        column.setNr(nr);
        column.setVarCode(varCode);
        column.setVarDataType(type);
        column.setConditionOperator(operator);
        column.setSortOrder(sortOrder);
        return column;
    }

    private record MapVariableContext(Map<String, Object> values) implements VariableContext {
        @Override
        public Object get(Object key) {
            return values.get(key);
        }

        @Override
        public BigDecimal getDecimal(String code) {
            return null;
        }

        @Override
        public String getString(String code) {
            Object value = values.get(code);
            return value == null ? null : value.toString();
        }

        @Override
        public PvVarDefinition getDefinition(String code) {
            return null;
        }

        @Override
        public Map<String, Object> getValues() {
            return values;
        }

        @Override
        public void putDefinition(PvVarDefinition def) {
        }

        @Override
        public List<PvVarDefinition> getDefinitions() {
            return List.of();
        }
    }
}
