package ru.pt.api.service.product;

import ru.pt.api.dto.product.LobExtensionAttributeRequest;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;

import java.util.List;

/**
 * Сервис линий бизнеса (LOB): шаблон продукта, покрытия, переменные, схема договора.
 * <p>
 * Данные хранятся в {@code pt_lobs} (JSON-модель в колонке {@code lob}) с привязкой к тенанту ({@code tid}).
 * Параметр {@code tenantId} задаёт область данных; реализация должна согласовывать его с текущим
 * тенантом из контекста безопасности ({@link ru.pt.api.security.AuthenticatedUser#getTenantId()}),
 * иначе — отказ в доступе.
 * <p>
 * Авторизация: ресурс {@link ru.pt.api.service.auth.AuthZ.ResourceType#LOB}, действия
 * {@code LIST} / {@code VIEW} / {@code MANAGE} в зависимости от метода.
 */
public interface LobService {

    /**
     * Список активных (не удалённых) LOB тенанта — краткие сводки для списков и выбора.
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @return краткие описания LOB (код, наименование, идентификатор)
     */
    List<LobModel> listActiveSummaries(Long tenantId);

    /**
     * Найти LOB по коду в рамках тенанта.
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @param code     код линии бизнеса ({@code mpCode})
     * @return полная модель LOB или {@code null}, если не найдено
     */
    LobModel getByCode(Long tenantId, String code);

    /**
     * Найти LOB по идентификатору в рамках тенанта.
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @param id       первичный ключ LOB
     * @return полная модель LOB или {@code null}, если не найдено
     */
    LobModel getById(Long tenantId, Long id);

    /**
     * Создать новую линию бизнеса.
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @param payload  описание LOB; обязательны непустые {@code mpCode} и {@code mpName}; код уникален в тенанте
     * @return сохранённая модель с присвоенным {@code id}
     * @throws ru.pt.api.dto.exception.BadRequestException при дубле кода, пустых полях или дубликатах {@code varCode}/{@code coverCode}
     */
    LobModel create(Long tenantId, LobModel payload);

    /**
     * Мягко удалить LOB (отметка удаления), запись остаётся в БД.
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @param id       идентификатор LOB
     * @return {@code true}, если отметка удаления установлена
     * @throws ru.pt.api.dto.exception.NotFoundException если LOB не найден для данного тенанта
     */
    boolean softDeleteById(Long tenantId, Long id);

    /**
     * Обновить существующую LOB (по коду из {@code payload}).
     *
     * @param tenantId идентификатор тенанта ({@code tid})
     * @param payload  новое описание; должен соответствовать существующей записи
     * @return обновлённая модель
     * @throws ru.pt.api.dto.exception.BadRequestException при нарушении ограничений данных
     * @throws ru.pt.api.dto.exception.NotFoundException если LOB не найдена
     * @throws ru.pt.api.dto.exception.UnprocessableEntityException при некорректной структуре {@code mpVars} (например, covers)
     */
    LobModel update(Long tenantId, LobModel payload);

    /**
     * Добавить атрибут схемы во все активные LOB тенанта ({@code mpVars}) с {@code isDeleted = true},
     * и в DEV-версии продуктов этих LOB через {@link ProductService#addVar}
     * ({@code pt_products.dev_version_no}, {@code record_status = ACTIVE}).
     * Если {@code varCode} уже есть — пропуск. Без отдельной auth-проверки на LOB (вызывается
     * из {@link ru.pt.api.service.schema.SchemaService#addAttribute} после MANAGE на схеме;
     * {@code addVar} сам проверяет PRODUCT MANAGE / DEV).
     *
     * @param tenantId   идентификатор тенанта ({@code tid})
     * @param schemaVar  атрибут схемы с присвоенным {@code id}
     */
    void appendSchemaAttributeAsDeleted(Long tenantId, LobVar schemaVar);

    /**
     * Обновить атрибут во всех активных LOB и DEV-продуктах
     * (имя, path, type, value, list, parent_id, id схемы, varCode).
     * Поиск в LOB: по {@code id}, иначе по {@code previousVarCode} / текущему {@code varCode}.
     */
    void syncSchemaAttributeUpdate(Long tenantId, LobVar schemaVar);

    /** Как {@link #syncSchemaAttributeUpdate(Long, LobVar)}, с явным прежним {@code varCode} (rename). */
    void syncSchemaAttributeUpdate(Long tenantId, LobVar schemaVar, String previousVarCode);

    /**
     * Пометить атрибут {@code varCode} как {@code isDeleted} во всех активных LOB
     * и soft-delete в DEV-продуктах.
     */
    void syncSchemaAttributeDelete(Long tenantId, String varCode);

    /**
     * Список расширяемых атрибутов ({@code pl_attr_*} / {@code io_attr_*}) только из {@code mpVars} LOB.
     * В {@code mt_attribute_def} не пишется.
     */
    List<LobVar> listExtensionAttributes(Long tenantId, Long lobId);

    /**
     * Добавить расширяемый атрибут только в {@code mpVars} данного LOB (под {@code pl_attr}/{@code io_attr}).
     * В таблицу схемы ({@code mt_attribute_def}) не добавляется.
     */
    LobVar createExtensionAttribute(Long tenantId, Long lobId, LobExtensionAttributeRequest request);

    /**
     * Обновить {@code varName} / {@code varList} / {@code varDataType} атрибута в {@code mpVars} LOB.
     * {@code code} и {@code parent} не меняются.
     */
    LobVar updateExtensionAttribute(Long tenantId, Long lobId, Long attrId, LobExtensionAttributeRequest request);

    /**
     * Удалить расширяемый атрибут из {@code mpVars} данного LOB.
     */
    void deleteExtensionAttribute(Long tenantId, Long lobId, Long attrId);

    /**
     * Пересобрать {@code mpVars} LOB из схемы договора:
     * база — attrs схемы ({@code isDeleted=true}); из LOB переносятся поддеревья
     * {@code pl_attr}/{@code io_attr} и все {@code TEXT}; затем из старых lob-vars
     * накладываются {@code varList}, {@code varValue}, {@code isDeleted}.
     *
     * @return обновлённая модель LOB
     */
    LobModel reloadSchema(Long tenantId, Long lobId);
}
