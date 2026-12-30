package ru.pt.api.dto.product;

public class SimilarProductSearchResult {
    private Long productId;
    private Long versionNo;
    private String code;
    private String name;
    private String lob;
    private double similarity;
    private ProductSemanticDescription semanticDescription;

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getVersionNo() { return versionNo; }
    public void setVersionNo(Long versionNo) { this.versionNo = versionNo; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLob() { return lob; }
    public void setLob(String lob) { this.lob = lob; }

    public double getSimilarity() { return similarity; }
    public void setSimilarity(double similarity) { this.similarity = similarity; }

    public ProductSemanticDescription getSemanticDescription() { return semanticDescription; }
    public void setSemanticDescription(ProductSemanticDescription semanticDescription) { this.semanticDescription = semanticDescription; }
}
