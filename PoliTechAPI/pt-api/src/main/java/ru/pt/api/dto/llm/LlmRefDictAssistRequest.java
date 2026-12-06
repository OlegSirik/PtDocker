package ru.pt.api.dto.llm;

public class LlmRefDictAssistRequest {

    private LlmTaskType taskType = LlmTaskType.REFDICT;
    private String userMessage;
    /** Optional: currently selected dictionary on the page (hint for adding values). */
    private String selectedDictCode;
    private String providerCode;
    private String model;

    public LlmTaskType getTaskType() {
        return taskType;
    }

    public void setTaskType(LlmTaskType taskType) {
        this.taskType = taskType;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    public String getSelectedDictCode() {
        return selectedDictCode;
    }

    public void setSelectedDictCode(String selectedDictCode) {
        this.selectedDictCode = selectedDictCode;
    }

    public String getProviderCode() {
        return providerCode;
    }

    public void setProviderCode(String providerCode) {
        this.providerCode = providerCode;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }
}
