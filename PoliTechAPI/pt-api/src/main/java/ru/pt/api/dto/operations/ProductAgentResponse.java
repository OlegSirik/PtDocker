package ru.pt.api.dto.operations;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductAgentResponse {

    private String reply;
    private Long productId;
    private Long versionNo;
    private String versionStatus;
    private List<ProductAgentMessage> messages = new ArrayList<>();

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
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

    public String getVersionStatus() {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus) {
        this.versionStatus = versionStatus;
    }

    public List<ProductAgentMessage> getMessages() {
        return messages;
    }

    public void setMessages(List<ProductAgentMessage> messages) {
        this.messages = messages != null ? messages : new ArrayList<>();
    }
}
