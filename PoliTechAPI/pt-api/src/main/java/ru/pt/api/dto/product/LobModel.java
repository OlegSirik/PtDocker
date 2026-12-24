package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

/**
 * Линия бизнеса - общие параметры для какого-то типа продуктов
 */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class LobModel {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("mpCode")
    private String mpCode;

    @JsonProperty("mpName")
    private String mpName;

    /** Короткое операционное описание группы для агента и каталога. */
    @JsonProperty("mpDescription")
    private String mpDescription;

    /** Синонимы, примеры и отрицательные примеры для выбора LOB. */
    @JsonProperty("mpSemantic")
    private LobSemantic mpSemantic;

    @JsonProperty("mpVars")
    private List<LobVar> mpVars;

    @JsonProperty("mpCovers")
    private List<LobCover> mpCovers;

    @JsonProperty("mpPhType")
    private String mpPhType;

    @JsonProperty("mpInsObjectType")
    private String mpInsObjectType;

    @JsonProperty("mpFiles")
    private List<LobFile> mpFiles;

    @JsonProperty("mpCoefficients")
    private List<LobCoefficientDef> mpCoefficients;

    /** Optimistic lock ({@code pt_lobs.lock_version}). */
    @JsonProperty("lockVersion")
    private Long lockVersion;

}
