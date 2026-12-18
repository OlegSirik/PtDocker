package ru.pt.api.service.file;

import java.io.InputStream;

import ru.pt.api.dto.file.FileDownload;
import ru.pt.api.dto.file.FileModel;

import java.util.List;
import java.util.Map;

import ru.pt.domain.model.VariableContext;

/**
 * Работа с моделями файлов приложения
 * Задействовано файловое хранилище
 */
public interface FileService {

    /**
     * Загрузить содержимое файла
     * @param tid идентификатор тенанта
     * @param file массив байт с содержимым
     */
    Long uploadFile(String tenantCode, InputStream file, String filename, String contentType, Long size);

    /**
     * Загрузить файл с фиксированным {@code id} (для bootstrap: 1, 2, 3…).
     * Если {@code id == null} — как {@link #uploadFile(String, InputStream, String, String, Long)}.
     * Если запись с таким id уже есть — обновляет метаданные и тело.
     */
    Long uploadFile(String tenantCode, InputStream file, String filename, String contentType, Long size, Long id);

    /**
     * Скачать файл
     *
     * @param id идентификатор файла
     * @return содержимое, имя файла и content-type
     */
    FileDownload downloadFile(Long id);

    /**
     * Мягко удалить файл
     *
     * @param id идентификатор файла
     */
    void delete(Long id);

    /**
     * Обработать файл с параметрами
     *
     * @param id        идентификатор файла
     * @param keyValues параметры обработки
     * @return результат обработки
     */
    byte[] process(Long id, VariableContext keyValues);

    /**
     * Получить файл по типу и параметрам
     *
     * @param fileId  идентификатор файла
     * @param keyValues параметры поиска
     * @return файл в виде массива байт
     */
    byte[] getFile(Integer fileId, VariableContext keyValues);

    /**
     * Сырые байты файла без AcroForm / шаблонизации (для static-частей ПФ).
     */
    byte[] getRawFile(Integer fileId);

    /**
     * Объединить несколько PDF в один (порядок частей сохраняется).
     */
    byte[] mergePdfs(java.util.List<byte[]> pdfParts);

    /**
     * Универсальный подвал печатной формы: сквозной номер страницы по центру,
     * номер договора справа внизу. Вызывать перед отдачей любого PDF ПФ.
     */
    byte[] stampPrintFooters(byte[] pdfBytes, String policyNumber);

    /**
     * Накладывает изображение печати на страницы PDF.
     * {@code page}: FIRST, LAST или ALL. Ширина в пунктах PDF, высота сохраняет пропорции.
     * Координаты — левый нижний угол изображения.
     */
    byte[] placeStamp(byte[] pdfBytes, byte[] imageBytes, int width, int x, int y, String page);

}
