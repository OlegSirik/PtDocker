package ru.pt.api.service.product;

import ru.pt.api.dto.product.ProductBundle;
import ru.pt.api.dto.product.ProductVersionModel;

/**
 * Выгрузка и загрузка продукта одним пакетом: версия, калькуляторы пакетов,
 * строки тарифных таблиц и сохранённые примеры котировки и полиса.
 */
public interface ProductBundleService {

    ProductBundle export(Long tenantId, Long productId, Long versionNo);

    /**
     * Создать новый продукт и записать калькуляторы, таблицы и примеры из пакета.
     * {@code id} продукта, калькуляторов и строк таблиц из файла не используются.
     */
    ProductVersionModel importNew(Long tenantId, ProductBundle bundle);

    /**
     * Заменить DEV-версию открытого продукта. Код, имя, линия бизнеса и блокировка
     * остаются от текущей версии. Блок {@code examples} перезаписывает сохранённые примеры;
     * если блока нет, примеры не меняются.
     */
    ProductVersionModel replaceDev(Long tenantId, Long productId, Long versionNo, ProductBundle bundle);
}
