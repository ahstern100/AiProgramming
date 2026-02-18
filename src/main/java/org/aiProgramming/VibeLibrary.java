package org.aiProgramming;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.ModelType;

import java.net.http.HttpResponse;
import java.util.OptionalLong;
public class VibeLibrary {
    private final Encoding encoding;
    private final TokenBucket bucket;

    public VibeLibrary() {
        EncodingRegistry registry = Encodings.newDefaultEncodingRegistry();
        this.encoding = registry.getEncodingForModel(ModelType.GPT_4);

        this.bucket = new TokenBucket(6000, 6000);
    }

    public TokenBucket getBucket() {
        return bucket;
    }

    public int estimateTokens(String text) {
        return encoding.countTokens(text);
    }

    public void updateLimitsFromHeaders(HttpResponse<?> response) {
        OptionalLong limit = response.headers().firstValueAsLong("x-ratelimit-limit-tokens");
        OptionalLong remaining = response.headers().firstValueAsLong("x-ratelimit-remaining-tokens");

        if ((limit.isPresent()) && (remaining.isPresent())) {
            System.out.println("[Vibe] syncing with server: remaining tokens: " + remaining.getAsLong());
            bucket.forceSync(remaining.getAsLong(), limit.getAsLong());
        }
    }

}
