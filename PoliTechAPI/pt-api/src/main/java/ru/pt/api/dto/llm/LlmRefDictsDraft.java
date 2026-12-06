package ru.pt.api.dto.llm;

import java.util.ArrayList;
import java.util.List;

/** Draft payload for REFDICT assist: create/update tenant reference dictionaries. */
public class LlmRefDictsDraft {

    private List<LlmSchemaRefDictDraft> refdicts = new ArrayList<>();

    public List<LlmSchemaRefDictDraft> getRefdicts() {
        return refdicts;
    }

    public void setRefdicts(List<LlmSchemaRefDictDraft> refdicts) {
        this.refdicts = refdicts != null ? refdicts : new ArrayList<>();
    }
}
