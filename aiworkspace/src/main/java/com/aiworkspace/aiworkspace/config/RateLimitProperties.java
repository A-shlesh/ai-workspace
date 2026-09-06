package com.aiworkspace.aiworkspace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    private final Bucket auth = new Bucket(5, 60);
    private final Bucket query = new Bucket(20, 60);

    public Bucket getAuth() { return auth; }
    public Bucket getQuery() { return query; }

    public static class Bucket {
        private int limit;
        private long windowSeconds;

        public Bucket() {}
        public Bucket(int limit, long windowSeconds) {
            this.limit = limit;
            this.windowSeconds = windowSeconds;
        }
        public int getLimit() { return limit; }
        public void setLimit(int limit) { this.limit = limit; }
        public long getWindowSeconds() { return windowSeconds; }
        public void setWindowSeconds(long windowSeconds) { this.windowSeconds = windowSeconds; }
    }
}