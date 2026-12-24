package ru.pt.api.dto.operations;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class OperationCatalogResponse {

    private List<Map<String, Object>> operations = new ArrayList<>();

    public List<Map<String, Object>> getOperations() {
        return operations;
    }

    public void setOperations(List<Map<String, Object>> operations) {
        this.operations = operations != null ? operations : new ArrayList<>();
    }
}
