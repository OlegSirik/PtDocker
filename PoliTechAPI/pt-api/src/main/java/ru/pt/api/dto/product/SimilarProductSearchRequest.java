package ru.pt.api.dto.product;

public class SimilarProductSearchRequest {
    private String lob;
    private String query;
    private Integer limit;

    public String getLob() { return lob; }
    public void setLob(String lob) { this.lob = lob; }

    public String getQuery() { return query; }
    public void setQuery(String query) { this.query = query; }

    public Integer getLimit() { return limit; }
    public void setLimit(Integer limit) { this.limit = limit; }
}
