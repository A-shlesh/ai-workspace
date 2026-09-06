package com.aiworkspace.aiworkspace.service;

import com.aiworkspace.aiworkspace.dto.ai.AiQueryRequest;
import com.aiworkspace.aiworkspace.dto.ai.AiQueryResponse;
import com.aiworkspace.aiworkspace.dto.file.IngestRequest;
import com.aiworkspace.aiworkspace.dto.conversation.SummarizeConversationRequest;
import com.aiworkspace.aiworkspace.dto.conversation.SummarizeConversationResponse;
import com.aiworkspace.aiworkspace.exception.AiServiceException;
import com.aiworkspace.aiworkspace.security.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;

@Service
public class AiServiceClient {

    private final RestClient restClient;

    public AiServiceClient(@Value("${ai.service.url}") String baseUrl) {
        HttpClient jdkClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .build();

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new JdkClientHttpRequestFactory(jdkClient))
                .requestInterceptor((request, body, execution) -> {
                    String requestId = MDC.get(RequestIdFilter.MDC_KEY);
                    if (requestId != null) {
                        request.getHeaders().add(RequestIdFilter.REQUEST_ID_HEADER, requestId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public void ingest(IngestRequest request) {
        restClient.post()
                .uri("/internal/ingest")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    public AiQueryResponse query(AiQueryRequest request) {
        try {
            return restClient.post()
                    .uri("/internal/query")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiQueryResponse.class);
        } catch (RestClientException e) {
            throw new AiServiceException("ai-service query failed: " + e.getMessage());
        }
    }

    public SummarizeConversationResponse summarizeConversation(SummarizeConversationRequest request) {
        try {
            return restClient.post()
                    .uri("/internal/summarize-conversation")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(SummarizeConversationResponse.class);
        } catch (RestClientException e) {
            throw new AiServiceException("ai-service summarization failed: " + e.getMessage());
        }
    }
}