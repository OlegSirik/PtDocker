package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PvFile {

    public static final String RENDER_FORM = "FORM";
    public static final String RENDER_STATIC = "STATIC";
    public static final String RENDER_IOLIST1 = "IOLIST1";
    public static final String RENDER_IOLIST2 = "IOLIST2";

    @JsonProperty("fileCode")
    private String fileCode;

    @JsonProperty("fileName")
    private String fileName;

    @JsonProperty("fileId")
    private Integer fileId;

    /** Порядковый номер части ПФ (для многостраничного merge). Legacy без поля → 1. */
    @JsonProperty("fileNr")
    private Integer fileNr;

    /**
     * Способ рендера: {@code FORM}, {@code STATIC}, {@code IOLIST1}, {@code IOLIST2}.
     * Legacy без поля / неизвестное → {@code FORM}.
     */
    @JsonProperty("fileRenderType")
    private String fileRenderType;

    public PvFile() {
    }

    public PvFile(String fileCode, String fileName, Integer fileId) {
        this.fileCode = fileCode;
        this.fileName = fileName;
        this.fileId = fileId;
        this.fileNr = 1;
        this.fileRenderType = RENDER_FORM;
    }

    public String getFileCode() {
        return fileCode;
    }

    public void setFileCode(String fileCode) {
        this.fileCode = fileCode;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public Integer getFileId() {
        return fileId;
    }

    public void setFileId(Integer fileId) {
        this.fileId = fileId;
    }

    public Integer getFileNr() {
        return fileNr;
    }

    public void setFileNr(Integer fileNr) {
        this.fileNr = fileNr;
    }

    /** Эффективный номер части: null → 1. */
    public int effectiveFileNr() {
        return fileNr != null && fileNr > 0 ? fileNr : 1;
    }

    public String getFileRenderType() {
        return fileRenderType;
    }

    public void setFileRenderType(String fileRenderType) {
        this.fileRenderType = fileRenderType;
    }

    /** Нормализованный тип рендера; пустое/legacy → FORM. */
    public String effectiveFileRenderType() {
        if (fileRenderType == null || fileRenderType.isBlank()) {
            return RENDER_FORM;
        }
        String code = fileRenderType.trim().toUpperCase();
        return switch (code) {
            case RENDER_FORM, RENDER_STATIC, RENDER_IOLIST1, RENDER_IOLIST2 -> code;
            default -> RENDER_FORM;
        };
    }

    public boolean isStaticRender() {
        return RENDER_STATIC.equals(effectiveFileRenderType());
    }
}
