package com.cityissues.mcp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/** REST clients for the two services. Short timeouts, so a hung service never eats the MCP request timeout. */
@Configuration
class ServiceClients {

    @Bean
    RestClient reportClient(@Value("${app.report-url}") String url) {
        return build(url);
    }

    @Bean
    RestClient dashboardClient(@Value("${app.dashboard-url}") String url) {
        return build(url);
    }

    private static RestClient build(String baseUrl) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
