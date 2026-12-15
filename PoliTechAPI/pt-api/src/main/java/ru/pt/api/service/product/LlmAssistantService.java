package ru.pt.api.service.product;

import ru.pt.api.dto.llm.LlmAssistRequest;
import ru.pt.api.dto.llm.LlmAssistResponse;
import ru.pt.api.dto.llm.LlmCalculatorAssistRequest;
import ru.pt.api.dto.llm.LlmCalculatorAssistResponse;
import ru.pt.api.dto.llm.LlmLobAssistRequest;
import ru.pt.api.dto.llm.LlmRefDictAssistRequest;
import ru.pt.api.dto.llm.LlmSchemaAssistRequest;
import ru.pt.api.security.AuthenticatedUser;

public interface LlmAssistantService {

    LlmAssistResponse assist(LlmAssistRequest request, AuthenticatedUser user);

    LlmAssistResponse assistLob(LlmLobAssistRequest request, AuthenticatedUser user);

    LlmAssistResponse assistSchema(LlmSchemaAssistRequest request, AuthenticatedUser user);

    LlmAssistResponse assistRefdict(LlmRefDictAssistRequest request, AuthenticatedUser user);

    LlmCalculatorAssistResponse assistCalculator(LlmCalculatorAssistRequest request, AuthenticatedUser user);

    /**
     * Проверка продукта перед продом. Если LLM не настроен или выключен, бросает {@code LlmUnavailableException}.
     * Ошибки ревью и сбой вызова — {@code UnprocessableEntityException}, публикацию нужно остановить.
     */
    void reviewProductForProd(Long tenantId, Long productId, Long versionNo, AuthenticatedUser user);
}
