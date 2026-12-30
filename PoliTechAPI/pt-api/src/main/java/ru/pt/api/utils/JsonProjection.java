package ru.pt.api.utils;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import ru.pt.api.dto.policyv3.InsuredObject;
import ru.pt.api.dto.product.PvVar;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import ru.pt.api.dto.product.VarDataType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ru.pt.api.utils.DateTimeUtils.formatter;

// TODO null -> Optional
public class JsonProjection {

    protected final DocumentContext documentContext;

    public JsonProjection(String json) {
        this.documentContext = JsonPath.parse(json);
    }

    /**
     * Получить код продукта
     */


    public String getProductCode() {
        try {
            return documentContext.read("$.productCode", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public Integer getPackageCode() {
        try {
            return documentContext.read("$.insuredObject.packageCode", Integer.class);
        } catch (Exception e) {
            return 0;
        }
    }

    public String getEmail() {
        try {
            return documentContext.read("$.policyHolder.email", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String getPhone() {
        try {
            return documentContext.read("$.policyHolder.phone.phoneNumber", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public LocalDate getBirthDate() {
        try {
            return documentContext.read("$.policyHolder.person.birthDate", LocalDate.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String getFirstName() {
        try {
            return documentContext.read("$.policyHolder.person.firstName", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String getLastName() {
        try {
            return documentContext.read("$.policyHolder.person.lastName", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String getMiddleName() {
        try {
            return documentContext.read("$.policyHolder.person.middleName", String.class);
        } catch (Exception e) {
            return null;
        }
    }


    public InsuredObject getInsuredObject() {
        try {
            return documentContext.read("$.insuredObject", InsuredObject.class);
        } catch (Exception e) {
            return null;
        }
    }

    public ZonedDateTime getIssueDate() {
        try {
            return ZonedDateTime.parse(documentContext.read("$.issueDate", String.class), formatter);
        } catch (Exception e) {
            return null;
        }
    }

    public ZonedDateTime getStartDate() {
        try {
            return ZonedDateTime.parse(documentContext.read("$.startDate", String.class), formatter);
        } catch (Exception e) {
            return null;
        }
    }

    public ZonedDateTime getEndDate() {
        try {
            return ZonedDateTime.parse(documentContext.read("$.endDate", String.class), formatter);
        } catch (Exception e) {
            return null;
        }
    }

    public String getPolicyTerm() {
        try {
            return documentContext.read("$.policyTerm", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String getWaitingPeriod() {
        try {
            return documentContext.read("$.waitingPeriod", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    // код переменной -> значение переменной
    public Map<String, Object> getProductMapFromRequest(List<PvVar> vars) {
        var result = new HashMap<String, Object>();
        vars.forEach(v -> {
            if (v == null || v.getVarCode() == null || v.getVarPath() == null) {
                return;
            }
            VarDataType dt = v.getVarDataType() != null ? v.getVarDataType() : VarDataType.STRING;
            switch (dt) {
                case NUMBER -> result.put(v.getVarCode(), documentContext.read(v.getVarPath(), BigDecimal.class));
                case OBJECT -> { /* группировка, не leaf-значение */ }
                case STRING -> result.put(v.getVarCode(), documentContext.read(v.getVarPath(), String.class));
                case ARRAY_STRING -> result.put(v.getVarCode(), documentContext.read(v.getVarPath(), List.class));
            }
        });
        return result;
    }

    public Map<String, Object> getProductMap(List<PvVar> vars) {
        Map<String, Object> mapVars = new HashMap<>();
        for (PvVar pvVar : vars) {
            mapVars.put(pvVar.getVarCode(), pvVar.getVarValue());
        }
        return mapVars;
    }

    public UUID getPolicyId() {
        try {
            return UUID.fromString(documentContext.read("$.draftId", String.class));
        } catch (Exception ignored) {
            return UUID.randomUUID();
        }
    }

    public String getPolicyNumber() {
        try {
            return documentContext.read("$.policyNumber", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String evaluateJsonPath(String path) {
        return documentContext.read(path, String.class);
    }
}
