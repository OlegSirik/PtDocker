package ru.pt.api.dto.policyv3;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Участник договора кроме страхователя ({@code subjects[]}).
 * OpenAPI: PolicyParty + roles. Party/person/contacts/... — в map.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Subject {

    @JsonProperty("roles")
    private List<SubjectRole> roles;

    private Map<String, Object> additionalAttributes;

    public Subject() {
    }

    public List<SubjectRole> getRoles() {
        if (roles == null) {
            roles = new ArrayList<>();
        }
        return roles;
    }

    public void setRoles(List<SubjectRole> roles) {
        this.roles = roles;
    }

    @JsonIgnore
    public Map<String, Object> getAdditionalAttributes() {
        return additionalAttributes;
    }

    public void setAdditionalAttributes(Map<String, Object> additionalAttributes) {
        this.additionalAttributes = additionalAttributes;
    }

    @JsonAnySetter
    public void setAdditionalAttribute(String key, Object value) {
        if (additionalAttributes == null) {
            additionalAttributes = new HashMap<>();
        }
        additionalAttributes.put(key, value);
    }

    @JsonAnyGetter
    public Map<String, Object> getAdditionalAttributesForJson() {
        return additionalAttributes != null && !additionalAttributes.isEmpty() ? additionalAttributes : null;
    }
}
