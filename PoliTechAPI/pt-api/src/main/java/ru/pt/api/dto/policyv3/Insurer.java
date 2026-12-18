package ru.pt.api.dto.policyv3;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class Insurer {
    
    @JsonProperty("contractText")
    private String contractText;

    @JsonProperty("contractRepresentative")
    private String contractRepresentative;

    @JsonProperty("code")
    private String code;

    @JsonProperty("name")
    private String name;

    /** id файла печати; пустая строка, если файла нет */
    @JsonProperty("stampId")
    private String stampId;
    
}
