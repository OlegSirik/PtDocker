package ru.pt.product.llm.processor;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.llm.LlmRefDictsDraft;
import ru.pt.api.dto.llm.LlmSchemaRefDictDraft;
import ru.pt.api.dto.llm.LlmSchemaRefDictItemDraft;
import ru.pt.api.dto.llm.LlmTaskType;
import ru.pt.api.dto.product.PvVar;
import ru.pt.product.llm.util.JsonExtractor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class RefDictResponseProcessor implements LlmResponseProcessor {

    private static final Pattern REFDICT_CODE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,49}$");

    private final ObjectMapper objectMapper;

    public RefDictResponseProcessor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmTaskType getTaskType() {
        return LlmTaskType.REFDICT;
    }

    @Override
    public LlmProcessedResult process(String rawContent, Set<String> knownVarCodes, List<PvVar> productVars) {
        try {
            JsonNode root = JsonExtractor.parseObject(rawContent, objectMapper);
            if (root.path("error").asBoolean(false)) {
                String message = text(root, "message");
                return LlmProcessedResult.fail(List.of(
                        message.isBlank() ? "LLM refused to generate refdicts" : message));
            }

            JsonNode refdictsNode = root.path("refdicts");
            if (!refdictsNode.isArray()) {
                return LlmProcessedResult.fail(List.of("Missing 'refdicts' array in response"));
            }

            List<LlmSchemaRefDictDraft> refdicts = objectMapper.convertValue(
                    refdictsNode,
                    new TypeReference<List<LlmSchemaRefDictDraft>>() {});
            if (refdicts == null || refdicts.isEmpty()) {
                return LlmProcessedResult.fail(List.of("refdicts array is empty"));
            }

            Set<String> draftRefdictCodes = new HashSet<>();
            List<String> warnings = new ArrayList<>();
            List<String> errors = new ArrayList<>();

            for (int i = 0; i < refdicts.size(); i++) {
                LlmSchemaRefDictDraft dict = refdicts.get(i);
                String prefix = "refdicts[" + i + "]";
                if (dict == null) {
                    errors.add(prefix + " is null");
                    continue;
                }
                String code = trim(dict.getCode());
                String name = trim(dict.getName());
                if (code.isBlank()) {
                    errors.add(prefix + ".code is required");
                } else if (!REFDICT_CODE.matcher(code).matches()) {
                    errors.add(prefix + ".code invalid: " + code);
                } else if (!draftRefdictCodes.add(code)) {
                    errors.add(prefix + ".code duplicated in draft: " + code);
                }
                if (name.isBlank()) {
                    name = code;
                }
                dict.setCode(code);
                dict.setName(name);

                List<LlmSchemaRefDictItemDraft> items = dict.getItems();
                if (items == null) {
                    items = new ArrayList<>();
                    dict.setItems(items);
                }
                if (items.isEmpty()) {
                    warnings.add(prefix + " has no items");
                }
                Set<String> itemCodes = new HashSet<>();
                for (int j = 0; j < items.size(); j++) {
                    LlmSchemaRefDictItemDraft item = items.get(j);
                    String ip = prefix + ".items[" + j + "]";
                    if (item == null) {
                        errors.add(ip + " is null");
                        continue;
                    }
                    String ic = trim(item.getCode());
                    String in = trim(item.getName());
                    if (ic.isBlank()) {
                        errors.add(ip + ".code is required");
                    } else if (!REFDICT_CODE.matcher(ic).matches()) {
                        errors.add(ip + ".code invalid: " + ic);
                    } else if (!itemCodes.add(ic)) {
                        errors.add(ip + ".code duplicated: " + ic);
                    }
                    if (in.isBlank()) {
                        in = ic;
                    }
                    item.setCode(ic);
                    item.setName(in);
                }
            }

            if (!errors.isEmpty()) {
                return LlmProcessedResult.fail(errors);
            }

            LlmRefDictsDraft draft = new LlmRefDictsDraft();
            draft.setRefdicts(refdicts);
            return LlmProcessedResult.ok(draft, warnings);
        } catch (Exception ex) {
            return LlmProcessedResult.fail(List.of("Parse error: " + ex.getMessage()));
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : value.asText("").trim();
    }

    private static String trim(String value) {
        return value != null ? value.trim() : "";
    }
}
