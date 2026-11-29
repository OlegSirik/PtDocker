package ru.pt.fronttest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ptfronttest")
public class PtFrontTestProperties {

    /**
     * Base URL of PoliTechAPI, e.g. http://host.docker.internal:8080
     */
    private String politechApiUrl = "http://host.docker.internal:8080";

    public String getPolitechApiUrl() {
        return politechApiUrl;
    }

    public void setPolitechApiUrl(String politechApiUrl) {
        this.politechApiUrl = politechApiUrl;
    }
}
