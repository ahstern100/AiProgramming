package org.aiProgramming;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Scanner;

public class GroqClient {


    public static final String API_KEY = System.getenv("GROQ_API_KEY");
    public static final VibeLibrary vibeLib = new VibeLibrary();
    public static final HttpClient client = HttpClient.newHttpClient();

    public static void main(String[] args) throws InterruptedException, IOException {
        String content = "ספר לי באריכות על כל תולדות מלחמות מדינת ישראל. על כל מלחמה תספר לי באורך של 50 שורות. אני רוצה פשוט לכתוב בקשה כל כך ארוכה שיירדו לי כל הטוקנס כי אני בודק שהתוכנה שעשיתי באמת מסתדרת עם מצב של סיום כל הטוקנים. הבנת? אז אני כותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב וכותב";
        String jsonPayload = makeProperPayload(content);

        executeVibeRequest(jsonPayload, content, new StringBuilder());
    }

    public static String makeProperPayload(String content) {
        return makeProperPayload(content, null);
    }
    public static String makeProperPayload(String content, String assistantContent) {
        JSONObject payload = new JSONObject();
        payload.put("model", Constants.MODEL_NAME);
        JSONArray messages = new JSONArray();
        JSONObject userContent = new JSONObject();
        userContent.put("role", "user");
        userContent.put("content", content);
        messages.put(userContent);
        if (assistantContent != null) {
            JSONObject assistantMessage = new JSONObject();
            assistantMessage.put("role", "assistant");
            assistantMessage.put("content", assistantContent);
            messages.put(assistantMessage);
        }
        payload.put("messages", messages);
        payload.put("max_tokens", 4096);
        payload.put("max_completion_tokens", 4096);
        payload.put("stream", true);
        String jsonPayload = payload.toString();
        return jsonPayload;
    }

    public static void executeVibeRequest(String json, String originalText, StringBuilder fullResponse) throws InterruptedException, IOException {
        int estimatedTokens = vibeLib.estimateTokens(originalText) + 50;

        vibeLib.getBucket().waitForTokens(estimatedTokens);

        long waitTime = 2000;

        for (int i = 0; i < Constants.MAX_RETRIES; i++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(Constants.GROQ_API_URL))
                    .header("Authorization", "Bearer " + API_KEY)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

            vibeLib.updateLimitsFromHeaders(response);

            if (response.statusCode() == 200) {
                String finishReason = processStream(response, fullResponse);
                if (finishReason.equalsIgnoreCase("length")) {
                    System.out.println("\n[Vibe] Response truncated. Trigerring continuation...");

                    String continuationPayload = makeProperPayload(originalText, fullResponse.toString());
                    executeVibeRequest(continuationPayload, originalText, fullResponse);
                }
                return;
            }
            else if (response.statusCode() == 429) {
                long jitter = (long) (Math.random() * 1000);
                System.out.println("Got 429. Retrying in " + (waitTime + jitter) + "ms...");
                Thread.sleep(waitTime + jitter);
                waitTime *= 2;
            }
            else {
                String errorBody = new String(response.body().readAllBytes());
                System.out.println("Error: " + response.statusCode() + " - " + errorBody);
                break;
            }
        }
        System.out.println("Failed after max retries");
    }

    private static String processStream(HttpResponse<InputStream> response, StringBuilder fullResponse) {
        try (Scanner scanner = new Scanner(response.body())) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();
                if (line.startsWith("data: ") && !line.contains("[DONE]")) {
                    if (line.contains("\"finish_reason\":\"")) {
                        String reason = line.split("\"finish_reason\":\"")[1];
                        reason = reason.split("\"")[0];
                        System.out.println("\"finish_reason\":\"" + reason + "\"");
                        return reason;
                    }
                    else {
                        String content = line.split("\"content\":\"")[1].split("\"")[0];
                        content = content.replace("\\n", "\n");
                        fullResponse.append(content);
                        System.out.print(content);
                    }
                }
            }
            System.out.println("\n--- End of Stream ---");
        }
        catch (Exception e) {
            System.out.println("Exception caught: " + e.getMessage());
        }
        return "";
    }
}
