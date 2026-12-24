package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Семантическое описание LOB для маршрутизации агента и MCP.
 */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class LobSemantic {

    @JsonProperty("synonyms")
    private List<String> synonyms = new ArrayList<>();

    @JsonProperty("examples")
    private List<String> examples = new ArrayList<>();

    @JsonProperty("negativeExamples")
    private List<String> negativeExamples = new ArrayList<>();
}
