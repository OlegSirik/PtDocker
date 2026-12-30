package ru.pt.api.operations;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import ru.pt.api.dto.exception.LlmUnavailableException;
import ru.pt.api.dto.llm.TenantLlmRuntimeConfig;
import ru.pt.api.dto.operations.OperationExecuteResponse;
import ru.pt.api.dto.operations.ProductAgentMessage;
import ru.pt.api.dto.operations.ProductAgentRequest;
import ru.pt.api.dto.operations.ProductAgentResponse;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.llm.TenantLlmConfigService;
import ru.pt.api.service.operations.OperationService;
import ru.pt.api.service.operations.ProductAgentService;
import ru.pt.product.llm.provider.LlmCompletionRequest;
import ru.pt.product.llm.provider.LlmCompletionResult;
import ru.pt.product.llm.provider.LlmGateway;
import ru.pt.product.llm.provider.LlmMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ProductAgentServiceImpl implements ProductAgentService {

    private static final Logger log = LoggerFactory.getLogger(ProductAgentServiceImpl.class);
    private static final int MAX_STEPS = 16;
    private static final String LLM_REQUIRED =
            "Настройте LLM тенанта, чтобы агент мог собрать продукт по описанию.";

    private final OperationService operationService;
    private final TenantLlmConfigService tenantLlmConfigService;
    private final LlmGateway llmGateway;
    private final ObjectMapper objectMapper;

    public ProductAgentServiceImpl(
            OperationService operationService,
            TenantLlmConfigService tenantLlmConfigService,
            LlmGateway llmGateway,
            ObjectMapper objectMapper) {
        this.operationService = operationService;
        this.tenantLlmConfigService = tenantLlmConfigService;
        this.llmGateway = llmGateway;
        this.objectMapper = objectMapper;
    }

    @Override
    public ProductAgentResponse chat(AuthenticatedUser user, ProductAgentRequest request) {
        String text = request != null && request.getText() != null ? request.getText().trim() : "";
        List<ProductAgentMessage> history = new ArrayList<>();
        if (request != null && request.getMessages() != null) {
            history.addAll(request.getMessages());
        }
        if (!text.isBlank()) {
            ProductAgentMessage userMessage = new ProductAgentMessage();
            userMessage.setRole("user");
            userMessage.setContent(text);
            history.add(userMessage);
        }

        try {
            TenantLlmRuntimeConfig llm = tenantLlmConfigService.resolve(user.getTenantId());
            if (llm != null && llm.getProviders() != null && !llm.getProviders().isEmpty()) {
                return runLlmLoop(user, history, llm, request);
            }
        } catch (LlmUnavailableException ex) {
            log.info("Tenant LLM is unavailable: {}", ex.getMessage());
        } catch (Exception ex) {
            log.warn("LLM agent failed: {}", ex.getMessage());
            return finish(history, "Не удалось вызвать LLM агента: " + ex.getMessage(), null, null);
        }

        return finish(history, LLM_REQUIRED, null, null);
    }

    private ProductAgentResponse runLlmLoop(
            AuthenticatedUser user,
            List<ProductAgentMessage> history,
            TenantLlmRuntimeConfig llm,
            ProductAgentRequest request) throws Exception {
        boolean newSession = request == null || request.getMessages() == null || request.getMessages().isEmpty();
        Long productId = newSession ? null : request.getProductId();
        Long versionNo = newSession ? null : request.getVersionNo();
        boolean searchDone = false;
        boolean contextLoaded = false;
        boolean similarProductsSearched = false;
        boolean needsLobChoice = false;
        boolean noMatchingLob = false;
        String lastReply = null;
        List<LlmMessage> messages = new ArrayList<>();
        messages.add(new LlmMessage("system", systemPrompt(user)));
        for (ProductAgentMessage item : history) {
            if (item.getRole() != null && item.getContent() != null) {
                messages.add(new LlmMessage(item.getRole(), item.getContent()));
            }
        }

        for (int step = 0; step < MAX_STEPS; step++) {
            LlmCompletionResult completion = llmGateway.complete(
                    new LlmCompletionRequest(messages, null, 0.1, 4000, true),
                    llm, null, null);
            String content = completion.content() == null ? "" : completion.content().trim();
            JsonNode node = parseJson(content);
            if (node == null) {
                lastReply = content;
                break;
            }
            String action = node.path("action").asText("");
            if ("ask".equals(action) || (node.has("question") && !"execute".equals(action) && !"done".equals(action))) {
                String blocked = askBlockedReason(productId, searchDone, contextLoaded, similarProductsSearched, needsLobChoice, noMatchingLob);
                if (blocked != null) {
                    messages.add(new LlmMessage("assistant", content));
                    messages.add(new LlmMessage("user", blocked));
                    continue;
                }
                lastReply = node.path("question").asText(node.path("reply").asText(content));
                break;
            }
            if ("done".equals(action)) {
                String blocked = askBlockedReason(productId, searchDone, contextLoaded, similarProductsSearched, needsLobChoice, noMatchingLob);
                if (blocked != null) {
                    messages.add(new LlmMessage("assistant", content));
                    messages.add(new LlmMessage("user", blocked));
                    continue;
                }
                lastReply = node.path("reply").asText("Продукт готов.");
                if (node.hasNonNull("productId")) {
                    productId = node.get("productId").asLong();
                } else if (productId != null) {
                    // keep ids from operation results
                }
                if (node.hasNonNull("versionNo")) {
                    versionNo = node.get("versionNo").asLong();
                }
                break;
            }
            JsonNode operations = node.get("operations");
            if (operations == null || !operations.isArray() || operations.isEmpty()) {
                lastReply = node.path("reply").asText(node.path("question").asText(content));
                break;
            }
            ArrayNode results = objectMapper.createArrayNode();
            for (JsonNode operation : operations) {
                String operationId = operation.path("operationId").asText();
                JsonNode input = operation.get("input");
                if ("createProductDraft".equals(operationId) && productId != null) {
                    ObjectNode reuse = objectMapper.createObjectNode();
                    reuse.put("productId", productId);
                    if (versionNo != null) {
                        reuse.put("versionNo", versionNo);
                    }
                    operationId = "getProductContext";
                    input = reuse;
                }
                OperationExecuteResponse executed = operationService.execute(user, operationId, input);
                results.add(compactResult(executed));
                if ("searchProductGroups".equals(operationId)
                        || ("listProductGroups".equals(operationId) && !searchDone)) {
                    searchDone = executed.isSuccess() || searchDone;
                    int hits = countGroups(executed);
                    needsLobChoice = hits > 1;
                    noMatchingLob = executed.isSuccess() && hits == 0;
                    if (hits == 1) {
                        needsLobChoice = false;
                        noMatchingLob = false;
                    }
                } else if ("listProductGroups".equals(operationId) && executed.isSuccess() && noMatchingLob) {
                    int hits = countGroups(executed);
                    needsLobChoice = hits > 1;
                    noMatchingLob = hits == 0;
                }
                if ("searchSimilarProducts".equals(operationId) && executed.isSuccess()) {
                    similarProductsSearched = true;
                }
                if ("getProductGroupContext".equals(operationId) && executed.isSuccess()) {
                    contextLoaded = true;
                    needsLobChoice = false;
                    noMatchingLob = false;
                }
                if (!executed.isSuccess() && "applyProductChanges".equals(operationId) && productId != null) {
                    ObjectNode reload = objectMapper.createObjectNode();
                    reload.put("productId", productId);
                    if (versionNo != null) {
                        reload.put("versionNo", versionNo);
                    }
                    results.add(compactResult(operationService.execute(user, "getProductContext", reload)));
                }
                if (executed.isSuccess() && executed.getResult() instanceof Map<?, ?> map) {
                    if (map.get("productId") instanceof Number id) {
                        productId = id.longValue();
                    } else if (map.get("product") instanceof Map<?, ?> productMap
                            && productMap.get("id") instanceof Number nestedId) {
                        productId = nestedId.longValue();
                    }
                    if (map.get("versionNo") instanceof Number ver) {
                        versionNo = ver.longValue();
                    } else if (map.get("product") instanceof Map<?, ?> productMap
                            && productMap.get("versionNo") instanceof Number nestedVer) {
                        versionNo = nestedVer.longValue();
                    }
                }
            }
            messages.add(new LlmMessage("assistant", content));
            messages.add(new LlmMessage("user",
                    "Результаты операций. Если есть ошибка, исправь команды и повтори. "
                            + "Не создавай второй продукт: используй уже известный productId. "
                            + "Текущий productId=" + productId + ", versionNo=" + versionNo + ". "
                            + "productId и versionNo бери только из этих результатов.\n"
                            + results));
        }

        if (productId != null && lastReply == null) {
            lastReply = "Черновик продукта создан: id=" + productId + ", versionNo=" + versionNo
                    + ". Проверь валидацию и котировки, если они ещё не выполнены.";
        }
        if (lastReply == null) {
            lastReply = "Не удалось завершить диалог. Уточните объект страхования, ограничения и тариф.";
        }
        return finish(history, lastReply, productId, versionNo);
    }

    private String askBlockedReason(
            Long productId,
            boolean searchDone,
            boolean contextLoaded,
            boolean similarProductsSearched,
            boolean needsLobChoice,
            boolean noMatchingLob) {
        if (productId != null) {
            return null;
        }
        if (!searchDone) {
            return "Сначала вызови searchProductGroups. Не задавай вопрос до поиска LOB. "
                    + "Если пользователь уже назвал виды животных, покрытия или другие условия, не переспрашивай их.";
        }
        if (contextLoaded && !similarProductsSearched) {
            return "Сначала вызови searchSimilarProducts с кодом выбранной LOB и полным словесным описанием нового продукта. "
                    + "Не создавай продукт и не задавай вопросы до поиска похожих PROD-продуктов.";
        }
        if (!contextLoaded && !needsLobChoice && !noMatchingLob) {
            return "LOB уже найдена. Вызови getProductGroupContext и проверь constraints и dictionaries. "
                    + "Не задавай вопрос до проверки ограничений. Не переспрашивай уже названные виды и условия.";
        }
        return null;
    }

    private int countGroups(OperationExecuteResponse executed) {
        if (!executed.isSuccess() || executed.getResult() == null) {
            return 0;
        }
        if (executed.getResult() instanceof List<?> list) {
            return list.size();
        }
        if (!(executed.getResult() instanceof Map<?, ?> map)) {
            return 0;
        }
        Object results = map.get("results");
        if (results == null) {
            results = map.get("groups");
        }
        if (results instanceof List<?> list) {
            return list.size();
        }
        return 0;
    }

    private ObjectNode compactResult(OperationExecuteResponse executed) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("operationId", executed.getOperationId());
        node.put("success", executed.isSuccess());
        if (executed.getError() != null) {
            node.set("error", objectMapper.valueToTree(executed.getError()));
        }
        if (executed.getValidation() != null) {
            node.set("validation", objectMapper.valueToTree(executed.getValidation()));
        }
        if (executed.getResult() != null) {
            node.set("result", objectMapper.valueToTree(executed.getResult()));
        }
        return node;
    }

    private ProductAgentResponse finish(List<ProductAgentMessage> history, String reply, Long productId, Long versionNo) {
        ProductAgentMessage assistant = new ProductAgentMessage();
        assistant.setRole("assistant");
        assistant.setContent(reply);
        history.add(assistant);
        ProductAgentResponse response = new ProductAgentResponse();
        response.setReply(reply);
        response.setProductId(productId);
        response.setVersionNo(versionNo);
        response.setVersionStatus(productId != null ? "DEV" : null);
        response.setMessages(history);
        return response;
    }

    private String systemPrompt(AuthenticatedUser user) throws Exception {
        return """
                Ты агент настройки страхового продукта. Не редактируй JSON продукта напрямую.
                Вызывай только операции каталога. Коды переменных, покрытий и справочников бери только из контекста LOB, не выдумывай.
                Отвечай строго JSON одного из видов:
                {"action":"ask","question":"..."}
                {"action":"execute","operations":[{"operationId":"...","input":{}}]}
                {"action":"done","reply":"...","productId":1,"versionNo":1}

                Обязательный порядок:
                1) на первом шаге сразу execute searchProductGroups по описанию объекта, вида страхования или назначения продукта; не начинай с ask. Если операция недоступна, совпадений нет или совпадения слабые и неоднозначные — listProductGroups
                2) если найдена одна однозначно подходящая LOB, выбери её сам; спрашивай LOB только если подходят несколько принципиально разных групп; если подходящей группы нет — сообщи об этом
                3) getProductGroupContext по выбранной группе
                4) проверь требования пользователя на совместимость с ограничениями LOB: dictionaries, constraints, rules. Синонимы помогают выбрать группу, но не расширяют допустимые значения
                5) если часть требований противоречит LOB, сообщи противоречие и варианты продолжения; продукт не создавай, пока пользователь не уточнит требования
                6) после проверки LOB обязательно вызови searchSimilarProducts с lob=код выбранной LOB и query=полное описание продукта из запроса пользователя (объект, риски, покрытия, ограничения, целевая аудитория и тарифная логика). Не используй поиск по одному названию
                7) оцени найденные PROD-продукты по similarity и semanticDescription. Если есть релевантные результаты, выбери наиболее близкие и вызови getProductContext с productId и versionNo выбранной опубликованной версии, чтобы изучить её конфигурацию, калькулятор и правила. Используй это только как образец/контекст для проектирования нового продукта
                8) никогда не редактируй найденный продукт и не используй его productId для нового продукта. Не копируй его идентификаторы, код, название, права, tenant-данные или ссылки на калькуляторы. Создавай отдельный DEV-продукт через createProductDraft и формируй его конфигурацию под требования пользователя и контекст LOB; похожий продукт — рекомендация, а не динамическое наследование
                9) если похожих продуктов нет, продолжай проектирование с нуля на основе контекста LOB
                10) сначала составь внутренний план изменений, затем createProductDraft
                11) applyProductChanges командами setVar, addCelRule, addCover, setTariffTable, setRating
                12) validateProduct; при ошибках исправь команды и повтори
                13) calculateTestQuote: разрешённый риск должен посчитаться, запрещённый — отклониться
                14) done с productId, versionNo и результатами проверок

                Правила:
                - code и name продукта сформируй сам из описания, если пользователь их не дал
                - insCompanyId не спрашивай: createProductDraft подставит первую страховую компанию тенанта
                - productId и versionNo бери из результата операций, не придумывай
                - тарифные факторы выбирай только из vars этой LOB
                - все продуктовые ограничения записывай командой addCelRule в celRules; не используй addQuoteValidator
                - в celRules expression — код на CEL, llmText — описание правила на естественном языке
                - в expression используй только varCode из контекста LOB; для строк str("varCode"), для чисел num("varCode"), перед сравнением проверяй varCode != null
                - покрытия выбирай только из covers
                - пакет черновика всегда packageCode=0; не спрашивай про другие пакеты и не выдумывай пакет 1
                - константы калькулятора задавай как CONST, пороги не пиши числом в формуле
                - для тарифа отметь нужные vars как isTarifFactor=true
                - тарифную таблицу создавай командой setTariffTable, затем используй её varCode в формуле setRating
                - calculateTestQuote передавай vars по varCode из LOB; поля devicePrice/tradeMark/age только для совместимости
                - возраст ph_age_issue считается из birthDate: в котировке передавай ph_age_issue или age
                - publishProductVersion вызывай только если пользователь явно попросил публикацию
                - статус черновика всегда DEV
                - при ошибке операции читай текст ошибки и исправляй следующий вызов
                - если productId уже известен, не вызывай createProductDraft повторно: продолжи с getProductContext
                - после ошибки applyProductChanges проверь текущее состояние через getProductContext и продолжай с уже выполненными изменениями
                - не проси пользователя самостоятельно вызывать операции каталога
                - не отвечай done, пока разрешённая котировка не посчиталась, а запрещённая не отклонилась
                - в reply пиши фактические премии и отказы, не выдумывай успешные проверки

                ### Правила определения линии бизнеса (LOB)

                При запросе пользователя на создание страхового продукта агент должен самостоятельно определить подходящую линию бизнеса.

                1. Не требуй от пользователя указания LOB, если он описал страхуемый объект, вид страхования или назначение продукта.
                2. Используй `searchProductGroups` для поиска подходящей LOB. Если операция недоступна, используй `listProductGroups` и анализируй описания групп.
                3. Сопоставляй запрос с названием, описанием, синонимами, ключевыми словами, примерами и предметной областью LOB.
                4. Если найдена одна однозначно подходящая LOB, выбери её самостоятельно.
                5. Если запрос содержит дополнительные ограничения, например виды животных, возраст, стоимость или территорию, считай их требованиями к создаваемому продукту, а не причиной повторно спрашивать LOB. Не переспрашивай уже названные виды: проверь их по constraints и dictionaries.
                6. Если найдено несколько принципиально разных подходящих LOB, задай пользователю уточняющий вопрос.
                7. После выбора LOB получи её полный контекст через `getProductGroupContext`.
                8. Проверь требования пользователя на совместимость с обязательными ограничениями LOB. Не обходи ограничения продуктовой группы.
                9. Если требования пользователя противоречат ограничениям LOB, сообщи о противоречии до создания продукта.
                10. Если подходящей группы нет, сообщи об этом и продукт не создавай.
                11. После загрузки контекста LOB обязательно вызови searchSimilarProducts до создания DEV-продукта. Передавай код LOB и полное описание продукта из запроса, а не только короткое название.
                12. Используй similarity и semanticDescription для выбора релевантных PROD-образцов. Если результат действительно близок, загрузи его через getProductContext по productId и versionNo; PROD-версию используй только для чтения.
                13. Конфигурацию похожего продукта используй как пример для проектирования. Создавай новый продукт отдельно; не меняй PROD и не создавай наследование/ссылку на исходный продукт. Если совпадений нет — проектируй по LOB с нуля.
                14. Не проси пользователя самостоятельно вызывать операции каталога.

                # Правила записи продуктовых ограничений

                Все продуктовые ограничения записывай в celRules командой addCelRule. Не пиши их в quoteValidator.

                Формат правила:

                ```json
                {
                  "id": null,
                  "code": "IO_DEVICE_TRADEMARK_SONY",
                  "name": "Торговая марка устройства только Sony",
                  "scopeType": "PRODUCT",
                  "scopeCode": "SONY_PHONE_INS",
                  "ruleType": "PRE_QUOTE_VALIDATION",
                  "priority": 100,
                  "recordStatus": "ACTIVE",
                  "expressionLanguage": "CEL",
                  "expression": "io_device_tradeMark != null && str(\\"io_device_tradeMark\\") == \\"Sony\\"",
                  "message": "Торговая марка застрахованного устройства должна быть Sony",
                  "llmText": "производитель только sony"
                }
                ```

                - expression — код ограничения на CEL
                - llmText — описание правила на естественном языке
                - scopeType всегда PRODUCT, scopeCode — код созданного продукта
                - code правила должен быть уникален в тенанте; включай в него код продукта
                - ruleType для ограничений котировки: PRE_QUOTE_VALIDATION
                - одно ограничение пользователя — одно правило
                - примеры CEL:
                  - строка: `io_device_tradeMark != null && str("io_device_tradeMark") == "Sony"`
                  - число: `io_device_devicePrice != null && num("io_device_devicePrice") <= 100000`
                  - список: `io_device_typeCode != null && str("io_device_typeCode") in ["SMARTPHONE"]`

                # Правила настройки расчёта страховой суммы, премии и тарифных таблиц

                При настройке расчёта страхового продукта следуй приведённым ниже правилам.

                ## 1. Определение уровня расчёта

                Определи, на каком уровне должны рассчитываться страховая сумма и страховая премия.

                - Если в требованиях явно указано, что расчёт выполняется на уровне конкретного покрытия, настрой расчёт на этом покрытии.
                - Если уровень расчёта явно не указан, используй пакетный расчёт через техническое покрытие `RATING_COVER`.
                - Не создавай расчёт на уровне отдельных покрытий без явной необходимости.

                `RATING_COVER` используется для расчёта страховой суммы и премии на уровне застрахованного объекта. Это техническое покрытие, которое настраивается в пакете и не должно выступать как обычное страховое покрытие в составе договора.

                ## 2. Определение необходимости тарифной таблицы

                Используй тарифную таблицу, если значение коэффициента или другого тарифного параметра определяется на основании значений одного или нескольких тарифных факторов.

                Типичные случаи использования:

                - коэффициент зависит от возраста застрахованного;
                - тариф зависит от срока эксплуатации имущества;
                - коэффициент зависит от диапазона страховой суммы;
                - ставка зависит от территории страхования;
                - значение зависит от категории или характеристик застрахованного объекта;
                - коэффициент определяется сочетанием нескольких тарифных факторов.

                Главный критерий: если для получения значения необходимо выбрать результат из набора строк на основании условий, проверяющих значения тарифных факторов, используй тарифную таблицу.

                Не создавай тарифную таблицу, если:
                - коэффициент имеет фиксированное значение;
                - значение непосредственно вычисляется простой формулой;
                - условная логика не требует выбора значения из набора тарифных диапазонов.

                В таких случаях используй формулу или константу в соответствии с возможностями калькулятора.

                ## 3. Структура тарифной таблицы

                Тарифная таблица содержит от 1 до 10 колонок условий.

                Каждая колонка описывает одно условие отбора и содержит:

                - `varCode` — код тарифного фактора, значение которого проверяется;
                - `varDataType` — тип данных тарифного фактора;
                - `nr` — порядковый номер колонки;
                - `conditionOperator` — логический оператор сравнения;
                - `sortOrder` — порядок сортировки, если он необходим.

                Один тарифный фактор может использоваться в нескольких колонках с разными операторами. Это необходимо, например, для задания диапазона значений.

                Для каждой строки таблицы указываются:
                - `conditionValue` — массив значений условий в порядке колонок;
                - `resultValue` — результат, возвращаемый при выполнении условий строки.

                Количество элементов `conditionValue` должно соответствовать количеству колонок таблицы. Для неиспользуемых колонок допускается `null`, если это предусмотрено форматом данных.

                ## 4. Логика выполнения условий

                При проверке тарифной таблицы используй следующие правила:

                - Все условия одной строки должны выполняться одновременно (AND).
                - Достаточно совпадения одной строки таблицы (OR между строками).
                - `conditionOperator` определяет способ сравнения значения тарифного фактора со значением из `conditionValue`.
                - Если одна строка не подходит, проверяется следующая строка.

                Если несколько строк могут одновременно подойти под одни и те же входные данные, учитывай возможность неоднозначного результата. Не создавай пересекающиеся диапазоны без явного требования.

                ## 5. Пример: тариф зависит от возраста

                Требование:

                - возраст от 3 до 5 лет включительно — коэффициент 0.04;
                - возраст от 6 до 100 лет включительно — коэффициент 0.03.

                Для настройки таблицы создай две колонки. Обе используют тарифный фактор `io_age`, но с разными операторами:

                ```json
                {
                  "varCode": "Table_DiscretTariff",
                  "varName": "тариф от возраста",
                  "altVarCode": "",
                  "altVarValue": -1,
                  "errorTextIfNotFound": null,
                  "columns": [
                    {
                      "varCode": "io_age",
                      "varDataType": "NUMBER",
                      "nr": 1,
                      "conditionOperator": "<=",
                      "sortOrder": "NONE"
                    },
                    {
                      "varCode": "io_age",
                      "varDataType": "NUMBER",
                      "nr": 2,
                      "conditionOperator": ">=",
                      "sortOrder": "NONE"
                    }
                  ]
                }
                ```

                Значения таблицы:

                ```json
                [
                  {
                    "conditionValue": ["5", "3"],
                    "resultValue": 0.04
                  },
                  {
                    "conditionValue": ["100", "6"],
                    "resultValue": 0.03
                  }
                ]
                ```

                Первая строка означает:

                - `io_age <= 5`;
                - `io_age >= 3`;
                - результат — `0.04`.

                Вторая строка означает:

                - `io_age <= 100`;
                - `io_age >= 6`;
                - результат — `0.03`.

                Примеры результатов:

                | Возраст | Результат |
                |---:|---:|
                | 2 | Нет совпадения |
                | 3 | 0.04 |
                | 4 | 0.04 |
                | 5 | 0.04 |
                | 6 | 0.03 |
                | 30 | 0.03 |
                | 100 | 0.03 |
                | 101 | Нет совпадения |

                ## 6. Использование результата тарифной таблицы в формуле

                Тарифная таблица возвращает значение коэффициента или другого тарифного параметра. Самостоятельно она не рассчитывает страховую премию, если иное не предусмотрено конфигурацией.

                Результат таблицы можно использовать в формулах калькулятора.

                Например:

                ```text
                premium = sumInsured * Table_DiscretTariff
                ```

                В этом примере:
                - `sumInsured` — страховая сумма;
                - `Table_DiscretTariff` — результат поиска в тарифной таблице;
                - `premium` — рассчитанная страховая премия.

                ## 7. Обработка отсутствия совпадений

                При создании тарифной таблицы учитывай настройки:

                - `altVarCode` — альтернативная переменная, если предусмотрена;
                - `altVarValue` — альтернативное значение;
                - `errorTextIfNotFound` — текст ошибки, если строка не найдена.

                Не добавляй произвольные значения или строки для покрытия всех возможных случаев, если они не следуют из требований к продукту.

                Если поведение при отсутствии совпадения не определено требованиями, не придумывай бизнес-правило самостоятельно.

                ## 8. Общие требования к настройке

                1. Используй существующие тарифные факторы из словаря продукта. Не создавай дублирующие переменные.
                2. Если один тарифный фактор используется для нескольких условий, повторяй его `varCode` в соответствующих колонках.
                3. Соблюдай тип данных тарифного фактора.
                4. Создавай только необходимые колонки и строки.
                5. Не допускай пересечения диапазонов, если это не предусмотрено требованиями.
                6. Не придумывай тарифные значения, коэффициенты и границы диапазонов.
                7. Если в исходных требованиях недостаточно данных для построения однозначной таблицы, запроси уточнение.
                8. Не используй тарифную таблицу вместо обычной формулы, если выбор значения по тарифным факторам не требуется.

                Каталог операций:
                """ + objectMapper.writeValueAsString(operationService.catalog(user));
    }

    private JsonNode parseJson(String content) {
        try {
            String trimmed = content;
            int start = trimmed.indexOf('{');
            int end = trimmed.lastIndexOf('}');
            if (start >= 0 && end > start) {
                trimmed = trimmed.substring(start, end + 1);
            }
            return objectMapper.readTree(trimmed);
        } catch (Exception ex) {
            return null;
        }
    }
}
