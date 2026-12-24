package ru.pt.api.dto.operations;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class OperationExecuteResponse {

    private boolean success;
    private String operationId;
    private Map<String, Object> validation;
    private Object result;
    private Map<String, Object> error;

    public static OperationExecuteResponse ok(String operationId, Object result) {
        OperationExecuteResponse response = new OperationExecuteResponse();
        response.success = true;
        response.operationId = operationId;
        response.result = result;
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("ok", true);
        validation.put("issues", List.of());
        response.validation = validation;
        return response;
    }

    public static OperationExecuteResponse fail(String operationId, String code, String message) {
        OperationExecuteResponse response = new OperationExecuteResponse();
        response.success = false;
        response.operationId = operationId;
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        response.error = error;
        return response;
    }

    public static OperationExecuteResponse invalid(String operationId, List<String> issues) {
        OperationExecuteResponse response = new OperationExecuteResponse();
        response.success = false;
        response.operationId = operationId;
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("ok", false);
        validation.put("issues", issues != null ? issues : new ArrayList<>());
        response.validation = validation;
        return response;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getOperationId() {
        return operationId;
    }

    public void setOperationId(String operationId) {
        this.operationId = operationId;
    }

    public Map<String, Object> getValidation() {
        return validation;
    }

    public void setValidation(Map<String, Object> validation) {
        this.validation = validation;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }

    public Map<String, Object> getError() {
        return error;
    }

    public void setError(Map<String, Object> error) {
        this.error = error;
    }
}
