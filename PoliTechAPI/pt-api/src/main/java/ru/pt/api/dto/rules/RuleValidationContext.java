package ru.pt.api.dto.rules;

import java.util.Map;

public class RuleValidationContext {
    private Long tid;
    private String tenantCode;
    private String productCode;
    private String packageCode;
    private String lobCode;
    private String clientId;
    private Map<String, Object> variables;

    public RuleValidationContext() {
    }

    public RuleValidationContext(
            Long tid,
            String tenantCode,
            String productCode,
            String lobCode,
            String clientId,
            Map<String, Object> variables) {
        this(tid, tenantCode, productCode, null, lobCode, clientId, variables);
    }

    public RuleValidationContext(
            Long tid,
            String tenantCode,
            String productCode,
            String packageCode,
            String lobCode,
            String clientId,
            Map<String, Object> variables) {
        this.tid = tid;
        this.tenantCode = tenantCode;
        this.productCode = productCode;
        this.packageCode = packageCode;
        this.lobCode = lobCode;
        this.clientId = clientId;
        this.variables = variables;
    }

    public Long getTid() {
        return tid;
    }

    public void setTid(Long tid) {
        this.tid = tid;
    }

    public String getTenantCode() {
        return tenantCode;
    }

    public void setTenantCode(String tenantCode) {
        this.tenantCode = tenantCode;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getPackageCode() {
        return packageCode;
    }

    public void setPackageCode(String packageCode) {
        this.packageCode = packageCode;
    }

    public String getLobCode() {
        return lobCode;
    }

    public void setLobCode(String lobCode) {
        this.lobCode = lobCode;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public Map<String, Object> getVariables() {
        return variables;
    }

    public void setVariables(Map<String, Object> variables) {
        this.variables = variables;
    }

    /** scopeCode для слоя PACKAGE: productCode/packageCode */
    public String packageScopeCode() {
        if (productCode == null || productCode.isBlank()
                || packageCode == null || packageCode.isBlank()) {
            return null;
        }
        return productCode + "/" + packageCode;
    }
}
