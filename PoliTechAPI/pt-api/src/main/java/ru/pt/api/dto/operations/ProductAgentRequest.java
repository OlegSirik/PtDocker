package ru.pt.api.dto.operations;

import java.util.ArrayList;
import java.util.List;

public class ProductAgentRequest {

    private List<ProductAgentMessage> messages = new ArrayList<>();
    private String text;
    private Long productId;
    private Long versionNo;

    public List<ProductAgentMessage> getMessages() {
        return messages;
    }

    public void setMessages(List<ProductAgentMessage> messages) {
        this.messages = messages != null ? messages : new ArrayList<>();
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Long getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Long versionNo) {
        this.versionNo = versionNo;
    }
}
